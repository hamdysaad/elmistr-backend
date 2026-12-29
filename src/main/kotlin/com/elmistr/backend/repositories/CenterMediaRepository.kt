package com.elmistr.backend.repositories

import com.elmistr.backend.entities.CenterMedia
import com.elmistr.backend.enums.CenterMediaKind
import org.springframework.data.jpa.repository.JpaRepository

interface CenterMediaRepository : JpaRepository<CenterMedia, Long> {
	fun countByCenterIdAndKind(centerId: Long, kind: CenterMediaKind): Long
	fun findByIdAndCenterId(id: Long, centerId: Long): CenterMedia?
}
