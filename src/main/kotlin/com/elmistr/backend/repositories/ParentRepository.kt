package com.elmistr.backend.repositories

import com.elmistr.backend.entities.Child
import com.elmistr.backend.entities.User
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.Repository
import java.util.UUID

/** A child [c] who learns with the teacher or at the center. Without either, every child. */
private const val IN_SCOPE = "(:teacherId is null or exists (select 1 from c.teachers t where t.id = :teacherId)) " +
	"and (:centerId is null or exists (select 1 from c.studyCenters s where s.id = :centerId))"

/** See [Child.hidesParentFrom]. */
private const val KNOWN = "(:own = false or c.createdBy is null or c.createdBy <> :teacherId or c.schoolType is not null)"

/** The users who have children. */
interface ParentRepository : Repository<User, UUID> {
	/**
	 * With a [teacherId] or [centerId], only parents of children who learn there. An empty [search] matches everyone.
	 * With [own], for the teacher: it does not search the parents whom they cannot see.
	 */
	@Query(
		"select u from User u where exists (select 1 from Child c where c.userId = u.id and $IN_SCOPE) and (:search = '' " +
			"or (locate(:search, lower(concat(u.firstName, ' ', u.lastName))) > 0 and exists (select 1 from Child c where c.userId = u.id and $IN_SCOPE and $KNOWN)) " +
			"or (:byEmail = true and locate(:search, u.email) > 0) " +
			"or (:byPhone = true and locate(:search, u.phone) > 0 and exists (select 1 from Child c where c.userId = u.id and $IN_SCOPE and $KNOWN)) " +
			"or exists (select 1 from Child c where c.userId = u.id and $IN_SCOPE and locate(:search, lower(concat(c.firstName, ' ', c.lastName))) > 0))",
	)
	fun search(teacherId: UUID?, centerId: UUID?, search: String, own: Boolean, byEmail: Boolean, byPhone: Boolean, pageable: Pageable): Page<User>

	@Query("select c from Child c where c.userId in :userIds and $IN_SCOPE order by c.firstName, c.lastName, c.id")
	fun childrenOf(userIds: Collection<UUID>, teacherId: UUID?, centerId: UUID?): List<Child>
}
