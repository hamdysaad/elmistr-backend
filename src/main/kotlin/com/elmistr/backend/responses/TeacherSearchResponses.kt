package com.elmistr.backend.responses

import com.elmistr.backend.enums.TeachingPlace
import com.fasterxml.jackson.annotation.JsonFormat
import io.swagger.v3.oas.annotations.media.Schema
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

/** A teacher in the results of a search. */
data class FoundTeacherResponse(
	val id: UUID,
	val fullName: String,
	@field:Schema(description = "Null without a checked photo. It changes with the photo. Get it from `GET /api/teachers/{id}/photo`")
	val photoId: UUID?,
	val subjects: List<String>,
	val grades: List<String>,
	val yearsOfExperience: Int?,
	@field:Schema(description = "Days with a free time, or with a seat in a group for the grade at one of these places. Saturday first")
	val freeDays: List<DayOfWeek>,
	@field:Schema(description = "Only those that match the search, the nearest first. Show the first one in the list")
	val places: List<FoundPlaceResponse>,
)

data class FoundPlaceResponse(
	val place: TeachingPlace,
	@field:Schema(description = "Only for `CENTER`")
	val center: GroupCenter?,
	@field:Schema(description = "From the point that was sent, in a straight line. For `STUDENT_HOME`, how far the teacher comes. Null for `OTHER`")
	val distanceKm: Double?,
	val lat: Double?,
	val lng: Double?,
	@field:Schema(description = "True for homes: the point and the distance can be a few hundred metres off, so nobody learns where a teacher lives")
	val approximate: Boolean,
	@field:Schema(description = "EGP for one session. The lowest one when the grade is not known")
	val price: Int,
)

/** What parents see of a teacher. */
data class PublicTeacherResponse(
	val id: UUID,
	val fullName: String,
	@field:Schema(description = "Null without a checked photo. It changes with the photo. Get it from `GET /api/teachers/{id}/photo`")
	val photoId: UUID?,
	val about: String?,
	val yearsOfExperience: Int?,
	val subjects: List<String>,
	val grades: List<String>,
	@field:Schema(description = "An admin checked both sides of the ID")
	val idChecked: Boolean,
	@field:Schema(description = "An admin checked a certificate")
	val degreeChecked: Boolean,
	@field:Schema(description = "When false, only students who already learn with the teacher can book")
	val takingNewStudents: Boolean,
	@field:Schema(description = "The nearest first. A teacher with several centers has one for each")
	val places: List<PublicPlaceResponse>,
	@field:Schema(description = "Times in seasons that have not ended, Saturday first")
	val times: List<PublicTimeResponse>,
)

data class PublicPlaceResponse(
	val place: TeachingPlace,
	@field:Schema(description = "Only for `CENTER`")
	val center: GroupCenter?,
	@field:Schema(description = "Of the center, or what `OTHER` is, such as online. That of a home is never sent")
	val address: String?,
	@field:Schema(description = "Null when no point was sent, or when the place has none")
	val distanceKm: Double?,
	val lat: Double?,
	val lng: Double?,
	@field:Schema(description = "True for homes: the point and the distance can be a few hundred metres off")
	val approximate: Boolean,
	@field:Schema(description = "Only for `STUDENT_HOME`: how far the teacher travels")
	val maxDistanceKm: Int?,
	@field:Schema(description = "Seats of the largest group for the grade here. Null without a group")
	val groupSeats: Int?,
	@field:Schema(description = "For the grade of the student. All grades when it is not known. Empty when the teacher has no price for it here")
	val prices: List<PriceResponse>,
)

data class PublicTimeResponse(
	val day: DayOfWeek,
	@field:Schema(description = "Null when it repeats every week")
	val date: LocalDate?,
	@field:JsonFormat(pattern = "HH:mm") @field:Schema(type = "string", example = "17:00")
	val startTime: LocalTime,
	val minutes: Int,
	@field:Schema(description = "False when it is full, or for another grade")
	val free: Boolean,
)
