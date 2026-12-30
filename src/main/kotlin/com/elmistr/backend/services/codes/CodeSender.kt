package com.elmistr.backend.services.codes

import com.elmistr.backend.enums.OtpChannel
import com.elmistr.backend.enums.OtpProvider
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.ServiceUnavailableException

/** Where a code may go. Without an [email] only WhatsApp and SMS are used. */
data class CodeRecipient(val phone: String?, val email: String? = null)

/** Delivers one-time codes. An interface so tests can receive them. */
interface CodeSender {
	/** Whether any channel is set up. Not about one person, so an answer never tells whether an account exists. */
	fun canSend(emailToo: Boolean): Boolean

	/** The channels that can be used now, the first one first. */
	fun channels(emailToo: Boolean): List<OtpChannel>

	/**
	 * Tries the channels in order until one accepts the code, or only [channel] when someone chose it.
	 * [beforeEmail] is called before it goes to an email address.
	 */
	fun send(to: CodeRecipient, code: String, language: String, channel: OtpChannel? = null, beforeEmail: () -> Unit = {})
}

/** Call it before looking for an account, so the answer never tells whether there is one. */
fun CodeSender.requireChannel(emailToo: Boolean, channel: OtpChannel?) {
	if (!canSend(emailToo)) throw ServiceUnavailableException(ErrorCode.CODES_UNAVAILABLE)
	if (channel != null && channel !in channels(emailToo)) throw BadRequestException(ErrorCode.CHANNEL_UNAVAILABLE)
}

/** Invites parents to the app. An interface so tests can receive the invitations. */
interface InvitationSender {
	val canInvite: Boolean
	fun invite(phone: String, teacher: String, student: String, language: String)
}

/** Sends through one provider. */
interface CodeProviderClient {
	val type: OtpProvider

	/** Any exception means that it was not sent. [to] is a phone number or an email address. */
	fun send(settings: Map<String, String>, channel: OtpChannel, to: String, code: String, language: String)
}
