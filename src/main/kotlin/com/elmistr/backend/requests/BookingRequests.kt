package com.elmistr.backend.requests

import com.elmistr.backend.enums.BookingLength
import com.elmistr.backend.enums.DeclineReason
import com.elmistr.backend.enums.PaidWith
import com.elmistr.backend.enums.RefundMethod
import com.elmistr.backend.enums.TeachingPlace
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.Size
import org.hibernate.validator.constraints.Range
import java.util.UUID

/** Either `groupId`, or `slotIds` with a `place`. */
data class BookingRequest(
	val teacherId: UUID,
	@field:Schema(description = "Null when I am the student")
	val childId: UUID?,
	@field:Schema(description = "One of the groups in the options. The student comes to all of its lessons")
	val groupId: UUID?,
	@field:Size(min = 1, max = 2, message = "{validation.invalid}")
	@field:Schema(description = "One or two of the free times in the options, for which the teacher then makes a group")
	val slotIds: Set<UUID>?,
	@field:Schema(description = "Only with `slotIds`")
	val place: TeachingPlace?,
	val length: BookingLength,
	@field:Range(min = 2, max = 15, message = "{validation.range}")
	@field:Schema(description = "Only for `SEVERAL_SESSIONS`, and needed then")
	val sessions: Int?,
	@field:Size(max = 500, message = "{validation.max}")
	val note: String?,
	@field:Schema(description = "One of `payWith` in the options. Left out means `CASH`")
	val payWith: PaidWith? = null,
)

data class AssignBookingRequest(
	val length: BookingLength,
	@field:Range(min = 2, max = 15, message = "{validation.range}")
	@field:Schema(description = "Only for `SEVERAL_SESSIONS`, and needed then")
	val sessions: Int?,
)

data class AcceptBookingRequest(
	@field:Schema(description = "Needed when the parent asked for free times: the group that has exactly these")
	val groupId: UUID?,
)

data class OfferGroupRequest(val groupId: UUID)

data class DeclineBookingRequest(
	val reason: DeclineReason,
	@field:Size(max = 500, message = "{validation.max}")
	val message: String?,
	@field:Schema(description = "A group that the parent can ask for instead")
	val suggestedGroupId: UUID?,
)

data class RefundedRequest(val method: RefundMethod)

data class RefundReceivedRequest(val received: Boolean)
