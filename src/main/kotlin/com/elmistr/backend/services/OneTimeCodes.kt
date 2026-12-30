package com.elmistr.backend.services

import com.elmistr.backend.config.JwtProperties
import com.elmistr.backend.services.codes.OtpProperties
import org.springframework.stereotype.Component
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.HexFormat
import java.util.Locale
import javax.crypto.Mac

/** Makes, hashes and compares the six-digit codes that are sent. */
@Component
class OneTimeCodes(private val jwt: JwtProperties, private val otp: OtpProperties) {
	private val random = SecureRandom()

	/** Everyone knows the code then, so it must not open the account of an admin. */
	val isFixed: Boolean get() = otp.isFixed

	fun new(): String = otp.fixedCode.ifEmpty { "%06d".format(Locale.ROOT, random.nextInt(1_000_000)) }

	/** Keyed, because a plain hash of six digits could be reversed by trying them all. */
	fun hash(value: String): String = Mac.getInstance("HmacSHA256").run {
		init(jwt.key)
		HexFormat.of().formatHex(doFinal(value.toByteArray()))
	}

	fun sameHash(a: String, b: String) = MessageDigest.isEqual(a.toByteArray(), b.toByteArray())

	/** Arabic keyboards can type ٤٥٦ instead of 456. */
	fun latinDigits(code: String): String =
		code.filterNot { it.isWhitespace() }.map { if (it.isDigit()) '0' + it.digitToInt() else it }.joinToString("")
}
