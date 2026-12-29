package com.elmistr.backend.repositories

import com.elmistr.backend.entities.TeacherPrice
import org.springframework.data.jpa.repository.JpaRepository

interface TeacherPriceRepository : JpaRepository<TeacherPrice, Long> {
	fun findByUserId(userId: Long): List<TeacherPrice>
}
