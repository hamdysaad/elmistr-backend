package com.elmistr.backend.services

import com.elmistr.backend.entities.Center
import com.elmistr.backend.entities.Child
import com.elmistr.backend.entities.Grade
import com.elmistr.backend.entities.KeptEntity
import com.elmistr.backend.entities.Subject
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.entities.Season
import com.elmistr.backend.enums.DeletedKind
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.repositories.CenterRepository
import com.elmistr.backend.repositories.GradeRepository
import com.elmistr.backend.repositories.SeasonRepository
import com.elmistr.backend.repositories.getId
import com.elmistr.backend.repositories.getIdOrNull
import com.elmistr.backend.responses.AuditPerson
import com.elmistr.backend.responses.DeletedRecordResponse
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.toResponse
import jakarta.persistence.EntityManager
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Sort
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import java.sql.ResultSet
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.reflect.KClass
import java.util.UUID

/** Lists and restores deleted records. It uses SQL, because entities never show them. See [KeptEntity]. */
@Service
class DeletedRecordService(
	private val jdbc: JdbcClient,
	private val entities: EntityManager,
	private val seasons: SeasonRepository,
	private val seasonService: SeasonService,
	private val slots: SlotService,
	private val centers: CenterRepository,
	private val grades: GradeRepository,
	transaction: TransactionTemplate,
) : TransactionalService(transaction) {

	fun list(kind: DeletedKind, search: String?, page: Int, size: Int, language: String): PageResponse<DeletedRecordResponse> = inTransaction {
		val pageable = pageOf(page, size, null, emptyMap(), Sort.unsorted())
		val matching = """
			from (${query(kind, if (language == "ar") "r.name_ar" else "r.name_en")}) d left join users b on b.id = d.updated_by
			where locate(:search, lower(concat(coalesce(d.name, ''), ' ', coalesce(d.owner, ''), ' ', d.code))) > 0
		"""
		val text = search.orEmpty().trim().lowercase()
		val total = jdbc.sql("select count(*) $matching").param("search", text).query(Long::class.java).single()
		val found = jdbc.sql("select d.*, ${fullName("b")} as deleted_by $matching order by d.deleted_at desc, d.id desc limit :size offset :offset")
			.param("search", text).param("size", size).param("offset", pageable.offset).query { row, _ ->
				DeletedRecordResponse(
					row.getId("id"), row.getString("name"), row.person("owner_id", "owner"),
					row.getObject("start_date", LocalDate::class.java), row.getObject("end_date", LocalDate::class.java),
					row.getObject("deleted_at", LocalDateTime::class.java).toInstant(ZoneOffset.UTC), row.person("updated_by", "deleted_by"),
				)
			}.list()
		PageImpl(found, pageable, total).toResponse()
	}

	fun restore(kind: DeletedKind, id: UUID) {
		when (kind) {
			DeletedKind.CHILD -> restoreChild(id)
			DeletedKind.SEASON -> restoreSeason(id)
			DeletedKind.GROUP -> restoreGroup(id)
			DeletedKind.CENTER -> inTransaction { bringBack("centers", Center::class, id, ErrorCode.CENTER_NOT_FOUND) }
			DeletedKind.GRADE -> inTransaction { bringBack("grades", Grade::class, id, ErrorCode.GRADE_NOT_FOUND) }
			DeletedKind.SUBJECT -> inTransaction { bringBack("subjects", Subject::class, id, ErrorCode.SUBJECT_NOT_FOUND) }
		}
	}

	private fun restoreChild(id: UUID) = inTransaction {
		val child = bringBack("children", Child::class, id, ErrorCode.CHILD_NOT_FOUND)
		// Loaded first, so the logs of these teachers and centers show that the child is back.
		child.teachers.size
		child.studyCenters.size
		requireGrade(child.grade)
	}

	private fun restoreSeason(id: UUID) {
		val owner = ownerOf(id)
		inTransaction {
			lock(owner, owner.teacherId)
			val season = bringBack("seasons", Season::class, id, ErrorCode.SEASON_NOT_FOUND)
			if (seasonService.others(season).any { it.startDate <= season.endDate && season.startDate <= it.endDate }) {
				throw ConflictException(ErrorCode.RESTORE_DATES_TAKEN)
			}
		}
	}

	private class SeasonOwner(val teacherId: UUID?, val centerId: UUID?)

	/** Read before the transaction, where locking them must come first. */
	private fun ownerOf(seasonId: UUID): SeasonOwner =
		SeasonOwner(idOf("teacher_id", "seasons", seasonId), idOf("center_id", "seasons", seasonId))
			.takeIf { it.teacherId != null || it.centerId != null }.orNotFound(ErrorCode.SEASON_NOT_FOUND)

	private fun lock(owner: SeasonOwner, teacherId: UUID?) {
		owner.centerId?.let(seasonService::lockCenter)
		teacherId?.let(seasonService::lock)
	}

	private fun restoreGroup(id: UUID) {
		val seasonId = idOf("season_id", "teaching_groups", id).orNotFound(ErrorCode.GROUP_NOT_FOUND)
		val teacherId = idOf("teacher_id", "teaching_groups", id).orNotFound(ErrorCode.GROUP_NOT_FOUND)
		val owner = ownerOf(seasonId)
		inTransaction {
			lock(owner, teacherId)
			if (!seasons.existsById(seasonId)) throw ConflictException(ErrorCode.RESTORE_SEASON_FIRST)
			// Before the group is loaded, because its center would be missing.
			idOf("center_id", "teaching_groups", id)?.let {
				if (centers.findSharedByIdIn(setOf(it)).isEmpty()) throw ConflictException(ErrorCode.RESTORE_CENTER_FIRST)
			}
			val group = bringBack("teaching_groups", TeachingGroup::class, id, ErrorCode.GROUP_NOT_FOUND)
			requireGrade(group.grade)
			seasonService.findClash(group, group.slots, group.season.startDate, group.season.endDate)
				?.let { throw ConflictException(ErrorCode.RESTORE_SLOT_TAKEN, it.name) }
			// The free ones that took the place of its own.
			val free = slots.free(group.season).toMutableList()
			for (slot in group.slots) {
				// A center can have others at the same time, for other teachers.
				val replaced = if (owner.centerId == null) free.filter(slot::overlaps) else listOfNotNull(free.find(slot::sameTimeAs))
				replaced.forEach(slots::remove)
				free -= replaced.toSet()
			}
		}
	}

	private fun requireGrade(code: String) {
		if (grades.findSharedByCode(code) == null) throw ConflictException(ErrorCode.RESTORE_GRADE_FIRST)
	}

	/** [table] is never sent by a caller. */
	private fun <Entity : KeptEntity> bringBack(table: String, type: KClass<Entity>, id: UUID, notFound: ErrorCode): Entity {
		val restored = jdbc.sql("update $table set deleted_at = null where id = ? and deleted_at is not null").param(id.toString()).update()
		if (restored == 0) throw NotFoundException(notFound)
		return entities.find(type.java, id).orNotFound(notFound).also { it.markRestored() }
	}

	private fun idOf(column: String, table: String, id: UUID): UUID? =
		jdbc.sql("select $column from $table where id = ?").param(id.toString()).query { row, _ -> row.getIdOrNull(column) }.list().firstOrNull()

	private fun fullName(user: String) = "trim(concat($user.first_name, ' ', $user.last_name))"

	/** Every kind with the same columns. */
	private fun query(kind: DeletedKind, catalogName: String): String {
		fun columns(name: String, code: String = "''", owner: String? = null, season: String? = null) = """
			select r.id as id, $name as name, $code as code, r.deleted_at as deleted_at, r.updated_by as updated_by,
				${owner?.let { "$it.id" } ?: "null"} as owner_id, ${owner?.let(::fullName) ?: "null"} as owner,
				${season?.let { "$it.start_date" } ?: "null"} as start_date, ${season?.let { "$it.end_date" } ?: "null"} as end_date
		"""
		return when (kind) {
			DeletedKind.CHILD -> "${columns(fullName("r"), owner = "o")} from children r join users o on o.id = r.user_id"
			DeletedKind.SEASON -> "${columns("c.name", owner = "o", season = "r")} from seasons r left join users o on o.id = r.teacher_id left join centers c on c.id = r.center_id"
			DeletedKind.GROUP ->
				"${columns("r.name", owner = "o", season = "s")} from teaching_groups r join seasons s on s.id = r.season_id join users o on o.id = r.teacher_id"
			DeletedKind.CENTER -> "${columns("r.name")} from centers r"
			DeletedKind.GRADE -> "${columns(catalogName, "r.code")} from grades r"
			DeletedKind.SUBJECT -> "${columns(catalogName, "r.code")} from subjects r"
		} + " where r.deleted_at is not null"
	}

	private fun ResultSet.person(id: String, name: String): AuditPerson? = getIdOrNull(id)?.let { AuditPerson(it, getString(name).orEmpty()) }
}
