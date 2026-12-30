package com.elmistr.backend.services.codes

import com.elmistr.backend.config.JwtProperties
import com.elmistr.backend.entities.CodeProvider
import com.elmistr.backend.enums.OtpChannel
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Reads and writes the settings of providers. The secrets are encrypted with a key made from JWT_SECRET, so a copy of
 * the database is not enough to read them. After JWT_SECRET changes they have to be entered again.
 */
@Component
class ProviderSettings(jwt: JwtProperties, private val json: JsonMapper) {
	private val key = SecretKeySpec(Mac.getInstance("HmacSHA256").run { init(jwt.key); doFinal("code-provider-secrets".toByteArray()) }, "AES")
	private val random = SecureRandom()

	fun visible(provider: CodeProvider): Map<String, String> = read(provider.settings)

	/** Null when none were entered yet, or they were encrypted with another key. */
	fun secrets(provider: CodeProvider): Map<String, String>? = runCatching { read(decrypt(provider.secrets)) }.getOrNull()

	/** Those it has all the details for. */
	fun channels(provider: CodeProvider): List<OtpChannel> {
		val has = visible(provider).keys + (secrets(provider) ?: return emptyList()).keys
		if (!has.containsAll(provider.type.fields.filter { it.required }.map { it.name })) return emptyList()
		return provider.type.channels.filterValues { has.containsAll(it) }.keys.toList()
	}

	fun write(values: Map<String, String>): String = json.writeValueAsString(values)
	fun writeSecrets(values: Map<String, String>): String = encrypt(write(values))

	private fun read(text: String): Map<String, String> = json.readTree(text).properties().associate { it.key to it.value.asString() }

	private fun encrypt(text: String): String {
		val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
		return Base64.getEncoder().encodeToString(nonce + cipher(Cipher.ENCRYPT_MODE, nonce).doFinal(text.toByteArray()))
	}

	private fun decrypt(text: String): String {
		val bytes = Base64.getDecoder().decode(text)
		val nonce = bytes.copyOf(NONCE_BYTES)
		return String(cipher(Cipher.DECRYPT_MODE, nonce).doFinal(bytes, NONCE_BYTES, bytes.size - NONCE_BYTES))
	}

	private fun cipher(mode: Int, nonce: ByteArray) =
		Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode, key, GCMParameterSpec(128, nonce)) }

	private companion object {
		const val NONCE_BYTES = 12
	}
}
