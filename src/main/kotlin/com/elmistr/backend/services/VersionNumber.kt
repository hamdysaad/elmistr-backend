package com.elmistr.backend.services

/** Such as 3.10.2. Compared part by part, so 3.10 is newer than 3.9, and 3.1 is the same as 3.1.0. */
class VersionNumber private constructor(private val parts: List<Int>) : Comparable<VersionNumber> {
	override fun compareTo(other: VersionNumber): Int =
		(0 until maxOf(parts.size, other.parts.size)).map { part(it).compareTo(other.part(it)) }.find { it != 0 } ?: 0

	private fun part(index: Int) = parts.getOrElse(index) { 0 }

	companion object {
		const val PATTERN = "[0-9]{1,6}(\\.[0-9]{1,6}){0,3}"
		private val WHOLE = Regex(PATTERN)

		/** Null when it is none. What comes after the numbers does not count, such as the build in 1.4.0+27, where an address can turn the + into a space. */
		fun of(text: String): VersionNumber? = text.trim().split('+', '-', ' ').first().takeIf(WHOLE::matches)
			?.let { numbers -> VersionNumber(numbers.split('.').map(String::toInt)) }
	}
}
