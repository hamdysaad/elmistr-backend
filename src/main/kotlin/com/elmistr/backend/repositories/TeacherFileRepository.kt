package com.elmistr.backend.repositories

import com.elmistr.backend.entities.TeacherFile
import com.elmistr.backend.enums.TeacherFileKind
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import java.util.UUID

interface TeacherFileRepository : JpaRepository<TeacherFile, UUID> {
	fun findByUserIdOrderById(userId: UUID): List<TeacherFile>
	fun findByUserIdInAndKindAndCheckedAtIsNotNull(userIds: Collection<UUID>, kind: TeacherFileKind): List<TeacherFile>

	/** One that an admin checked, of a teacher whom users may see. */
	@Query(
		"""
		select f from TeacherFile f where f.userId = :userId and f.kind = PHOTO and f.checkedAt is not null and exists (
		select 1 from User u join u.roles r where u.id = f.userId and u.status = ACTIVE and r.name = TEACHER)
		""",
	)
	fun findPublicPhoto(userId: UUID): TeacherFile?

	fun findByIdAndUserId(id: UUID, userId: UUID): TeacherFile?
}
