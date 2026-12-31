package com.elmistr.backend.common

import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ErrorCode
import jakarta.validation.Constraint
import jakarta.validation.ConstraintValidator
import jakarta.validation.ConstraintValidatorContext
import jakarta.validation.Payload
import kotlin.reflect.KClass

/**
 * At least 8 characters with a number, and at most 72 UTF-8 bytes, the most bcrypt accepts.
 * The limit is in bytes because an Arabic letter takes two.
 */
@Target(AnnotationTarget.FIELD)
@Retention(AnnotationRetention.RUNTIME)
@Constraint(validatedBy = [ValidPasswordValidator::class])
annotation class ValidPassword(
	val message: String = "{validation.password}",
	val groups: Array<KClass<*>> = [],
	val payload: Array<KClass<out Payload>> = [],
)

class ValidPasswordValidator : ConstraintValidator<ValidPassword, String> {
	override fun isValid(value: String?, context: ConstraintValidatorContext): Boolean =
		value == null || (value.length >= 8 && value.any(Char::isDigit) && value.toByteArray().size <= 72)
}

/** Emails and phones are stored in one canonical form, so lookups and unique constraints are reliable. */
object Identifiers {
	private val E164 = Regex("""\+[1-9]\d{7,14}""")
	private val EGYPT_MOBILE = Regex("""01[0125]\d{8}""")
	private val SEPARATORS = Regex("""[\s\-()]""")

	/** Vowel signs, and the line that makes a word longer. */
	private val ARABIC_MARKS = Regex("[\u064B-\u065F\u0670\u0640]")
	private val SAME_LETTERS = mapOf('أ' to 'ا', 'إ' to 'ا', 'آ' to 'ا', 'ٱ' to 'ا', 'ى' to 'ي', 'ة' to 'ه')

	fun email(raw: String): String = raw.trim().lowercase()

	/** Only for comparing names. Arabic letters that people write in more than one way count as the same. */
	fun name(raw: String): String = raw.replace(ARABIC_MARKS, "").map { SAME_LETTERS[it] ?: it }.joinToString("").trim().replace(Regex("\\s+"), " ").lowercase()

	/** Returns E.164. Egyptian mobiles may be given locally (010...); other numbers need a country code. */
	fun phone(raw: String): String = phoneOrNull(raw)
		?: throw BadRequestException(ErrorCode.INVALID_PHONE)

	fun phoneOrNull(raw: String): String? {
		val compact = raw.replace(SEPARATORS, "")
		val number = when {
			EGYPT_MOBILE.matches(compact) -> "+2$compact"
			compact.startsWith("00") -> "+" + compact.drop(2)
			else -> compact
		}
		return number.takeIf(E164::matches)
	}
}
