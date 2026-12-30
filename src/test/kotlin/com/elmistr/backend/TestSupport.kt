package com.elmistr.backend

import com.elmistr.backend.enums.OtpChannel
import com.elmistr.backend.services.codes.CodeRecipient
import com.elmistr.backend.services.codes.CodeSender
import com.elmistr.backend.services.codes.InvitationSender
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import java.util.UUID

/** Receives the codes and invitations in tests. */
class FakeSender : CodeSender, InvitationSender {
	data class Sent(val phone: String?, val email: String?, val code: String, val language: String, val channel: OtpChannel?)

	private val sent = LinkedBlockingQueue<Sent>()
	var isAvailable = true
	var byEmail = false

	override fun canSend(emailToo: Boolean) = isAvailable
	override fun channels(emailToo: Boolean) = listOfNotNull(OtpChannel.WHATSAPP, OtpChannel.EMAIL.takeIf { emailToo })
	override fun send(to: CodeRecipient, code: String, language: String, channel: OtpChannel?, beforeEmail: () -> Unit) {
		if (byEmail) beforeEmail()
		sent.add(Sent(to.phone, to.email, code, language, channel))
	}
	fun next(): Sent = assertNotNull(sent.poll(3, TimeUnit.SECONDS), "no code was sent")
	fun nextOrNull(): Sent? = sent.poll(300, TimeUnit.MILLISECONDS)
	fun clear() { sent.clear(); invited.clear() }

	private val invited = LinkedBlockingQueue<List<String>>()
	override var canInvite = true
	override fun invite(phone: String, teacher: String, student: String, language: String) { invited.add(listOf(phone, teacher, student, language)) }
	/** The phone, the teacher, the student and the language. */
	fun nextInvitation(): List<String> = assertNotNull(invited.poll(3, TimeUnit.SECONDS), "nobody was invited")
	fun nextInvitationOrNull(): List<String>? = invited.poll(300, TimeUnit.MILLISECONDS)
}

@TestConfiguration
class FakeSenderConfig {
	@Bean @Primary fun fakeSender() = FakeSender()
}

/** All tests share one database, so each value is used once. */
object Unique {
	private val counter = AtomicInteger()
	fun email() = "user${counter.incrementAndGet()}@test.local"
	fun phone() = "+20109%07d".format(counter.incrementAndGet())
}

/** An id that nothing has. */
val UNKNOWN: UUID = UUID.fromString("00000000-0000-7000-8000-000000000000")

fun JsonNode.uuid(): UUID = UUID.fromString(asString())

/**
 * Checks that an answer has the shape of `BaseResponse`, and returns what was asked for: null when there is nothing.
 * An error, or an answer that is only a message, is returned whole.
 */
fun unwrap(status: Int, answer: JsonNode): JsonNode? {
	assertEquals(setOf("success", "code", "message", "data", "errors"), answer.propertyNames().toSet(), "$answer")
	val worked = status < 400
	assertEquals(worked, answer["success"].asBoolean(), "$status $answer")
	assertEquals(worked, answer["code"].isNull, "$answer")
	if (!worked) {
		assertTrue(answer["data"].isNull && answer["message"].asString().isNotBlank(), "$answer")
		return answer
	}
	return if (!answer["data"].isNull) answer["data"] else answer.takeUnless { it["message"].isNull }
}

class Reply(val status: Int, val body: JsonNode?) {
	val code get() = body?.get("code")?.asString()
	val access get() = body!!["tokens"]["accessToken"].asString()
	val refresh get() = body!!["tokens"]["refreshToken"].asString()
	val userId get() = (body!!["user"] ?: body)["id"].uuid()

	fun expect(status: Int, code: String? = null): Reply {
		assertEquals(status, this.status, "body: $body")
		if (code != null) assertEquals(code, this.code)
		return this
	}
}

class ApiClient(private val mvc: MockMvc, private val json: JsonMapper) {
	fun call(method: String, path: String, body: Any? = null, token: String? = null, language: String = "en"): Reply {
		val builder = request(HttpMethod.valueOf(method), path).header("Accept-Language", language)
		if (body != null) builder.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body))
		if (token != null) builder.header("Authorization", "Bearer $token")
		val response = mvc.perform(builder).andReturn().response
		val text = response.getContentAsString(Charsets.UTF_8)
		return Reply(response.status, unwrap(response.status, json.readTree(text)))
	}

	fun root(): String =
		call("POST", "/api/auth/login", mapOf("identifier" to "root@test.local", "password" to "root-password")).expect(200).access

	fun createUser(role: String, email: String? = Unique.email(), phone: String? = null, password: String = PASSWORD, token: String = root()) = call(
		"POST", "/api/users",
		mapOf("firstName" to "Test", "lastName" to "User", "email" to email, "phone" to phone, "password" to password, "roles" to listOf(role)), token,
	)

	fun createCenter(name: String, token: String = root()): UUID = call(
		"POST", "/api/centers", mapOf("name" to name, "address" to "1 Test Street", "lat" to 30, "lng" to 31), token,
	).expect(201).body!!["id"].uuid()

	fun createCenterAccount(centerId: UUID, email: String?, token: String = root()) = call(
		"POST", "/api/centers/$centerId/accounts",
		mapOf("firstName" to "Center", "lastName" to "Desk", "email" to email, "password" to PASSWORD), token,
	)

	/** Adds the slots to a season of the teacher first, as a group needs. */
	fun addSlots(season: UUID, slots: List<Any>, token: String) = call("POST", "/api/me/teacher/seasons/$season/slots", mapOf("slots" to slots), token)

	fun slotIds(season: UUID, slots: List<Any>, token: String): List<String> =
		if (slots.isEmpty()) emptyList() else addSlots(season, slots, token).expect(201).body!!.values().map { it["id"].asString() }

	companion object { const val PASSWORD = "good-password-1" }
}
