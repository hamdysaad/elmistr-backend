package com.elmistr.backend.repositories

import com.elmistr.backend.entities.TeacherFile
import org.springframework.data.jpa.repository.JpaRepository

interface TeacherFileRepository : JpaRepository<TeacherFile, Long> {
	fun findByUserIdOrderById(userId: Long): List<TeacherFile>
	fun findByIdAndUserId(id: Long, userId: Long): TeacherFile?
}
