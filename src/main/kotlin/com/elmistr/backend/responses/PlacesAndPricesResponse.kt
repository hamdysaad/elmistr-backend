package com.elmistr.backend.responses

import com.elmistr.backend.entities.TeacherPlace
import com.elmistr.backend.entities.TeacherPrice
import com.elmistr.backend.enums.TeachingPlace

data class PlacesAndPricesResponse(val places: List<PlaceResponse>, val prices: List<PriceResponse>)

/** [centers] is only for `CENTER`, [address] for `TEACHER_HOME` and `OTHER`, [maxDistanceKm] for `STUDENT_HOME`, and [lat] and [lng] for both homes. */
data class PlaceResponse(
	val place: TeachingPlace, val centers: List<CenterOption>, val address: String?, val maxDistanceKm: Int?, val lat: Double?, val lng: Double?,
)

/** EGP for one session. */
data class PriceResponse(
	val grade: String,
	val place: TeachingPlace,
	val oneSession: Int,
	val severalSessions: Int,
	val term: Int,
	val fullYear: Int,
)

fun TeacherPlace.toResponse(centers: List<CenterOption>) = PlaceResponse(place, centers, address, maxDistanceKm, lat, lng)

fun TeacherPrice.toResponse() = PriceResponse(grade, place, oneSession, severalSessions, term, fullYear)
