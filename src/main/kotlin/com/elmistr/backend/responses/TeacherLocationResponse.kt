package com.elmistr.backend.responses

import com.elmistr.backend.enums.TeachingPlace
import com.elmistr.backend.enums.UserStatus
import io.swagger.v3.oas.annotations.media.Schema
import java.util.UUID

/** A teacher on the map of admins. */
data class TeacherLocationResponse(
	val id: UUID,
	val fullName: String,
	val status: UserStatus,
	@field:Schema(description = "When false, parents cannot find the teacher")
	val takingNewStudents: Boolean,
	val subjects: List<String>,
	@field:Schema(description = "Only those with a location, one for each center. Empty when the teacher is nowhere on the map")
	val places: List<TeacherPointResponse>,
)

data class TeacherPointResponse(
	val place: TeachingPlace,
	@field:Schema(description = "Only for `CENTER`")
	val center: GroupCenter?,
	@field:Schema(description = "The real one, also of homes")
	val lat: Double,
	val lng: Double,
	@field:Schema(description = "Only for `STUDENT_HOME`: how far the teacher travels from here")
	val maxDistanceKm: Int?,
)
