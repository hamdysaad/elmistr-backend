package com.elmistr.backend.services

import com.elmistr.backend.entities.Role
import com.elmistr.backend.entities.Season
import com.elmistr.backend.entities.TeacherPlan
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.PlanCode
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.repositories.containsText
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.PersonOption
import com.elmistr.backend.responses.SubscriptionResponse
import com.elmistr.backend.responses.SubscriptionState
import com.elmistr.backend.responses.toResponse
import jakarta.persistence.criteria.CriteriaBuilder
import jakarta.persistence.criteria.Predicate
import jakarta.persistence.criteria.Root
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.util.UUID

/** The plans of all teachers in one list, for admins. [PlanService] changes them. */
@Service
@Transactional(readOnly = true)
class SubscriptionService(private val users: UserRepository, private val plans: PlanService) : BaseService() {

	fun list(search: String?, plan: PlanCode?, state: SubscriptionState?, page: Int, size: Int, sort: String?): PageResponse<SubscriptionResponse> {
		val today = Season.today()
		val teachers = Specification<User> { user, _, sql -> sql.equal(user.join<User, Role>("roles").get<RoleName>("name"), RoleName.TEACHER) }
		val current = having { p, sql -> listOf(sql.isNull(p.get<Instant>("stoppedAt")), sql.lessThanOrEqualTo(p.get("startDate"), today), sql.greaterThanOrEqualTo(p.get("endDate"), today)) }
		// A plan that replaced it would still be there, or have ended later.
		val ended = Specification.not(current).and(having { p, sql ->
			val stopped = p.get<Instant>("stoppedAt")
			val first = today.minusDays(PlanService.DAYS_TO_RENEW)
			listOf(sql.greaterThanOrEqualTo(p.get("endDate"), first), sql.or(sql.isNull(stopped), sql.greaterThanOrEqualTo(stopped, Season.startOf(first))))
		})
		val lastDays = having { p, sql ->
			listOf(sql.isNull(p.get<Instant>("stoppedAt")), sql.lessThanOrEqualTo(p.get("startDate"), today), sql.between(p.get("endDate"), today, today.plusDays(DAYS_ENDING)))
		}
		val wanted = listOfNotNull(
			teachers, containsText<User>(search, "firstName", "lastName"),
			plan?.let {
				if (it == PlanCode.FREE) Specification.not(current)
				else having { p, sql ->
					listOf(sql.equal(p.get<PlanCode>("plan"), it), sql.isNull(p.get<Instant>("stoppedAt")), sql.lessThanOrEqualTo(p.get("startDate"), today), sql.greaterThanOrEqualTo(p.get("endDate"), today))
				}
			},
			when (state) {
				null -> null
				SubscriptionState.ACTIVE -> current.and(Specification.not(lastDays))
				SubscriptionState.ENDING -> lastDays
				SubscriptionState.ENDED -> ended
				SubscriptionState.FREE -> Specification.not(current).and(Specification.not(ended))
			},
		).reduce { a, b -> a.and(b) }
		val sortable = mapOf("name" to listOf("firstName", "lastName"))
		return users.findAll(wanted, pageOf(page, size, sort, sortable, Sort.by("firstName", "lastName"))).map(::respond).toResponse()
	}

	private fun respond(teacher: User): SubscriptionResponse {
		val plan = plans.of(teacher.requireId())
		val state = when {
			plan.ended != null -> SubscriptionState.ENDED
			plan.endDate == null -> SubscriptionState.FREE
			plan.endDate <= Season.today().plusDays(DAYS_ENDING) -> SubscriptionState.ENDING
			else -> SubscriptionState.ACTIVE
		}
		return SubscriptionResponse(
			PersonOption(teacher.requireId(), teacher.fullName), plan.plan.code, state, plan.period, plan.startDate, plan.endDate, plan.price, plan.ended,
			plan.studentCount, plan.plan.maxStudents,
		)
	}

	/** Teachers with a plan for which all [conditions] are true. */
	private fun having(conditions: (Root<TeacherPlan>, CriteriaBuilder) -> List<Predicate>) =
		Specification<User> { user, query, sql ->
			val found = query!!.subquery(UUID::class.java)
			val plan = found.from(TeacherPlan::class.java)
			found.select(plan.get("id")).where(sql.equal(plan.get<UUID>("teacherId"), user.get<UUID>("id")), *conditions(plan, sql).toTypedArray())
			sql.exists(found)
		}

	private companion object {
		const val DAYS_ENDING = 7L
	}
}
