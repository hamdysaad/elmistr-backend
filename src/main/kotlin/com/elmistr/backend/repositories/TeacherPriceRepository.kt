package com.elmistr.backend.repositories

import com.elmistr.backend.entities.TeacherPrice
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface TeacherPriceRepository : JpaRepository<TeacherPrice, UUID> {
	fun findByUserId(userId: UUID): List<TeacherPrice>
}
