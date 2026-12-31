package com.elmistr.backend.services

import com.elmistr.backend.entities.TeacherPlace
import com.elmistr.backend.entities.TeacherPrice
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.TeachingPlace
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.repositories.TeacherPriceRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.requests.PlacesAndPricesRequest
import com.elmistr.backend.requests.PriceRequest
import com.elmistr.backend.responses.PlacesAndPricesResponse
import com.elmistr.backend.responses.toOption
import com.elmistr.backend.responses.toResponse
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** Where a teacher gives sessions, and what one costs for each grade there. */
@Service
@Transactional
class PlacesAndPricesService(
	private val users: UserRepository,
	private val prices: TeacherPriceRepository,
	private val gradeService: GradeService,
	private val centerService: CenterService,
) : BaseService() {

	@Transactional(readOnly = true)
	fun get(userId: UUID): PlacesAndPricesResponse =
		respond(users.findByIdOrNull(userId).orNotFound(ErrorCode.USER_NOT_FOUND), prices.findByUserId(userId))

	fun replace(userId: UUID, request: PlacesAndPricesRequest): PlacesAndPricesResponse {
		val places = request.places.associateBy { it.place }
		if (places.size != request.places.size) throw BadRequestException(ErrorCode.DUPLICATE_PLACE)
		if (places[TeachingPlace.OTHER]?.let { it.address.clean() == null } == true) throw BadRequestException(ErrorCode.PLACE_NOT_DESCRIBED)
		if (request.places.any { it.place.isHome && (it.lat == null) != (it.lng == null) }) throw BadRequestException(ErrorCode.INVALID_LOCATION)
		val wanted = request.prices.associateBy { it.grade to it.place }
		if (wanted.size != request.prices.size) throw BadRequestException(ErrorCode.DUPLICATE_PRICE)
		if (request.prices.any { it.place !in places }) throw BadRequestException(ErrorCode.PRICE_WITHOUT_PLACE)

		// Locked, so two saves at the same moment cannot mix.
		val user = users.findLockedById(userId).orNotFound(ErrorCode.USER_NOT_FOUND)
		if (request.prices.any { it.grade !in user.grades }) throw BadRequestException(ErrorCode.PRICE_WITHOUT_GRADE)
		setPlaces(user, places.keys)
		centerService.setCenters(user, places[TeachingPlace.CENTER]?.centerIds.orEmpty())
		for (saved in user.teachingPlaces) {
			val sent = places.getValue(saved.place)
			saved.address = sent.address.clean().takeIf { saved.place == TeachingPlace.TEACHER_HOME || saved.place == TeachingPlace.OTHER }
			saved.maxDistanceKm = sent.maxDistanceKm.takeIf { saved.place == TeachingPlace.STUDENT_HOME }
			saved.lat = sent.lat.takeIf { saved.place.isHome }
			saved.lng = sent.lng.takeIf { saved.place.isHome }
		}

		val existing = prices.findByUserId(userId).associateBy { it.grade to it.place }
		prices.deleteAll(existing.filterKeys { it !in wanted }.values)
		val saved = wanted.map { (key, price) -> existing[key]?.also { change(it, price) } ?: newPrice(userId, price) }
		return respond(user, prices.saveAll(saved))
	}

	/** Keeps the details of places the teacher still has, and removes the prices of the others. */
	fun setPlaces(user: User, places: Set<TeachingPlace>) {
		user.teachingPlaces.removeIf { it.place !in places }
		if (TeachingPlace.CENTER !in places) user.centers.clear()
		val existing = user.teachingPlaces.map { it.place }
		(places - existing.toSet()).forEach { user.teachingPlaces += TeacherPlace(it) }
		user.touch()
		prices.deleteAll(prices.findByUserId(user.requireId()).filter { it.place !in places })
	}

	fun removeOtherGrades(userId: UUID, grades: Set<String>) =
		prices.deleteAll(prices.findByUserId(userId).filter { it.grade !in grades })

	private fun change(price: TeacherPrice, to: PriceRequest) {
		price.oneSession = to.oneSession
		price.severalSessions = to.severalSessions
		price.term = to.term
		price.fullYear = to.fullYear
	}

	private fun newPrice(userId: UUID, from: PriceRequest) =
		TeacherPrice(userId, from.grade, from.place, from.oneSession, from.severalSessions, from.term, from.fullYear)

	private fun respond(user: User, prices: List<TeacherPrice>): PlacesAndPricesResponse {
		val positions = gradeService.positions()
		val centers = user.centers.sortedBy { it.name }.map { it.toOption() }
		return PlacesAndPricesResponse(
			user.teachingPlaces.sortedBy { it.place }.map { it.toResponse(if (it.place == TeachingPlace.CENTER) centers else emptyList()) },
			prices.sortedWith(compareBy({ positions[it.grade] }, { it.place })).map { it.toResponse() },
		)
	}

	private fun String?.clean(): String? = this?.trim()?.ifEmpty { null }
}
