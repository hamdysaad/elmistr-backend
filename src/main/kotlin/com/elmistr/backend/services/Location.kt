package com.elmistr.backend.services

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

/** A point on the map, in degrees. */
data class Location(val lat: Double, val lng: Double) {
	val isValid get() = lat in -90.0..90.0 && lng in -180.0..180.0

	/** In a straight line. */
	fun kmTo(other: Location): Double {
		val a = sin(Math.toRadians(other.lat - lat) / 2).pow(2) +
			cos(Math.toRadians(lat)) * cos(Math.toRadians(other.lat)) * sin(Math.toRadians(other.lng - lng) / 2).pow(2)
		return 2 * EARTH_KM * asin(minOf(1.0, sqrt(a)))
	}

	/**
	 * The middle of the square of about 500 m that this is in. Distances to a home must be measured from here too: with
	 * the real ones, asking from a few points would tell where the home is.
	 */
	fun approximate() = Location(middle(lat), middle(lng))

	private fun middle(degrees: Double) = round((floor(degrees / SQUARE) + 0.5) * SQUARE * 1e6) / 1e6

	/** A square around this with everything within [km], also after [approximate]. To let the database leave out most of the rest. */
	fun around(km: Int): Pair<Location, Location> {
		val lats = km / KM_PER_DEGREE + SQUARE
		val lngs = km / (KM_PER_DEGREE * maxOf(0.01, cos(Math.toRadians(lat)))) + SQUARE
		return Location(lat - lats, lng - lngs) to Location(lat + lats, lng + lngs)
	}

	private companion object {
		const val EARTH_KM = 6371.0
		/** A little less than it is, so nothing at the edge is left out. */
		const val KM_PER_DEGREE = 110.0
		const val SQUARE = 0.005
	}
}
