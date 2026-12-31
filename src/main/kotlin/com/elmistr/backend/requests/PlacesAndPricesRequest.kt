package com.elmistr.backend.requests

import com.elmistr.backend.enums.TeachingPlace
import jakarta.validation.Valid
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.Size
import org.hibernate.validator.constraints.Range
import java.util.UUID

/** The whole screen: a place or price left out is removed. */
data class PlacesAndPricesRequest(
	@field:Valid @field:NotEmpty(message = "{validation.required}")
	val places: List<PlaceRequest>,
	@field:Valid
	val prices: List<PriceRequest>,
)

/** Details that do not belong to the kind of place are ignored. */
data class PlaceRequest(
	val place: TeachingPlace,
	/** Only for `CENTER`: all the centers the teacher belongs to, from `GET /api/centers/options`. */
	val centerIds: Set<UUID>?,
	/** For `TEACHER_HOME`, and for `OTHER`, where it is required and describes the place, such as "Online". */
	@field:Size(max = 300, message = "{validation.max}")
	val address: String?,
	/** Only for `STUDENT_HOME`. */
	@field:Range(min = 1, max = 100, message = "{validation.range}")
	val maxDistanceKm: Int?,
	/** For `TEACHER_HOME`, and for `STUDENT_HOME`, where the teacher sets out from. Parents find the teacher there only with it, and see it roughly. */
	@field:Range(min = -90, max = 90, message = "{validation.range}")
	val lat: Double? = null,
	@field:Range(min = -180, max = 180, message = "{validation.range}")
	val lng: Double? = null,
)

/** EGP for one session, without decimals. */
data class PriceRequest(
	val grade: String,
	val place: TeachingPlace,
	@field:Range(min = 1, max = 100_000, message = "{validation.range}")
	val oneSession: Int,
	@field:Range(min = 1, max = 100_000, message = "{validation.range}")
	val severalSessions: Int,
	@field:Range(min = 1, max = 100_000, message = "{validation.range}")
	val term: Int,
	@field:Range(min = 1, max = 100_000, message = "{validation.range}")
	val fullYear: Int,
)
