package com.elmistr.backend.repositories

import com.elmistr.backend.entities.CenterMedia
import com.elmistr.backend.enums.CenterMediaKind
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface CenterMediaRepository : JpaRepository<CenterMedia, UUID> {
	fun countByCenterIdAndKind(centerId: UUID, kind: CenterMediaKind): Long
	fun findByIdAndCenterId(id: UUID, centerId: UUID): CenterMedia?
}
