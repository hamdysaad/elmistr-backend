package com.elmistr.backend.requests

import com.elmistr.backend.enums.PlanCode
import com.elmistr.backend.enums.PlanPeriod
import jakarta.validation.constraints.Size
import org.hibernate.validator.constraints.Range
import java.util.UUID

data class UpdatePlanRequest(
	/** Null when there is no limit, which only the biggest plan has. */
	@field:Range(min = 1, max = 100_000, message = "{validation.range}")
	val maxStudents: Int?,
	@field:Range(min = 0, max = 1_000_000, message = "{validation.range}")
	val monthlyPrice: Int,
	@field:Range(min = 0, max = 1_000_000, message = "{validation.range}")
	val seasonPrice: Int,
)

data class PlanLimitsRequest(val active: Boolean)

data class GivePlanRequest(val plan: PlanCode, val period: PlanPeriod)

data class KeepGroupsRequest(
	@field:Size(max = 500, message = "{validation.invalid}")
	val groupIds: Set<UUID>,
)
