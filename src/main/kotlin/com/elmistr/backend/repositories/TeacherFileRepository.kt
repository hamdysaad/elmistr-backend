package com.elmistr.backend.repositories

import com.elmistr.backend.entities.TeacherFile
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface TeacherFileRepository : JpaRepository<TeacherFile, UUID> {
	fun findByUserIdOrderById(userId: UUID): List<TeacherFile>
	fun findByIdAndUserId(id: UUID, userId: UUID): TeacherFile?
}
