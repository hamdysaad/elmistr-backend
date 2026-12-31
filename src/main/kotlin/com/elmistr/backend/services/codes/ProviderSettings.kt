package com.elmistr.backend.services.codes

import com.elmistr.backend.config.JwtProperties
import com.elmistr.backend.entities.ProviderAccount
import com.elmistr.backend.exceptions.InvalidFieldsException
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

	fun visible(provider: ProviderAccount): Map<String, String> = read(provider.settings)

	/** Null when none were entered yet, or they were encrypted with another key. */
	fun secrets(provider: ProviderAccount): Map<String, String>? = runCatching { read(decrypt(provider.secrets)) }.getOrNull()

	/** Whether all its details are there, so it can send. */
	fun isReady(provider: ProviderAccount): Boolean {
		val has = visible(provider).keys + (secrets(provider) ?: return false).keys
		return has.containsAll(provider.fields.filter { it.required }.map { it.name })
	}

	/** Everything that its client needs. */
	fun all(provider: ProviderAccount): Map<String, String> = visible(provider) + secrets(provider).orEmpty()

	/** Those left out of [changes] stay, and so does a secret that is empty. */
	fun change(provider: ProviderAccount, changes: Map<String, String>) {
		val fields = provider.fields.associateBy { it.name }
		// Without the settings that an older version had.
		val before = all(provider).filterKeys { it in fields }
		val values = check(provider, before + changes.filterNot { (name, value) -> fields[name]?.secret == true && value.isBlank() })
		val (secret, visible) = values.entries.partition { fields.getValue(it.key).secret }
		provider.settings = write(visible.associate { it.toPair() })
		provider.secrets = encrypt(write(secret.associate { it.toPair() }))
	}

	/** Returns those that are not empty. */
	private fun check(provider: ProviderAccount, values: Map<String, String>): Map<String, String> {
		val given = values.mapValues { it.value.trim() }.filterValues { it.isNotEmpty() }
		val errors = mutableMapOf<String, String>()
		(given.keys - provider.fields.map { it.name }.toSet()).forEach { errors["settings.$it"] = "validation.invalid" }
		for (field in provider.fields) {
			val value = given[field.name]
			if (value == null) {
				if (field.required) errors["settings.${field.name}"] = "validation.required"
			} else if (value.length > (if (field.isFile) MAX_FILE_LENGTH else MAX_LENGTH) || value.any { it.isISOControl() && !(field.isFile && it.isWhitespace()) } || field.format?.matches(value) == false) {
				errors["settings.${field.name}"] = "validation.invalid"
			}
		}
		if (errors.isNotEmpty()) throw InvalidFieldsException(errors)
		return given
	}

	private fun write(values: Map<String, String>): String = json.writeValueAsString(values)

	private fun read(text: String): Map<String, String> = json.readTree(text).properties().associate { it.key to it.value.asString() }

	fun encrypt(text: String): String {
		val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
		return Base64.getEncoder().encodeToString(nonce + cipher(Cipher.ENCRYPT_MODE, nonce).doFinal(text.toByteArray()))
	}

	fun decrypt(text: String): String {
		val bytes = Base64.getDecoder().decode(text)
		val nonce = bytes.copyOf(NONCE_BYTES)
		return String(cipher(Cipher.DECRYPT_MODE, nonce).doFinal(bytes, NONCE_BYTES, bytes.size - NONCE_BYTES))
	}

	private fun cipher(mode: Int, nonce: ByteArray) =
		Cipher.getInstance("AES/GCM/NoPadding").apply { init(mode, key, GCMParameterSpec(128, nonce)) }

	private companion object {
		const val NONCE_BYTES = 12
		const val MAX_LENGTH = 1000
		const val MAX_FILE_LENGTH = 4000
	}
}
