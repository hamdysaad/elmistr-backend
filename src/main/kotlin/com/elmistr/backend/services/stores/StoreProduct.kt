package com.elmistr.backend.services.stores

import com.elmistr.backend.enums.PlanCode
import com.elmistr.backend.enums.PlanPeriod

/** What can be bought in a store. The products in Google Play and the App Store must have exactly these [id]s. */
data class StoreProduct(
	val plan: PlanCode,
	val period: PlanPeriod,
	/** The plan for a season that it makes bigger, for only the difference in price. */
	val from: PlanCode? = null,
) {
	val id: String get() = "${plan}_$period".lowercase() + from?.let { "_from_$it".lowercase() }.orEmpty()

	companion object {
		private val PAID = PlanCode.entries - PlanCode.FREE

		val ALL: List<StoreProduct> = PlanPeriod.entries.flatMap { period -> PAID.map { StoreProduct(it, period) } } +
			PAID.flatMap { from -> PAID.filter { it > from }.map { StoreProduct(it, PlanPeriod.SEASON, from) } }

		fun of(id: String): StoreProduct? = ALL.find { it.id == id }
	}
}
