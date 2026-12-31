package com.elmistr.backend.services

import com.elmistr.backend.entities.PhoneCode
import com.elmistr.backend.enums.CodePurpose
import com.elmistr.backend.enums.OtpChannel
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.TooManyRequestsException
import com.elmistr.backend.repositories.PhoneCodeRepository
import com.elmistr.backend.services.codes.CodeRecipient
import com.elmistr.backend.services.codes.CodeSender
import com.elmistr.backend.services.codes.requireChannel
import org.springframework.data.repository.findByIdOrNull
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.core.task.TaskExecutor
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import java.time.Duration
import java.time.Instant
import java.util.UUID

/** Codes to sign up, sign in or change number. Only those to sign in may also go to an email address. */
@Service
class PhoneCodeService(
	private val codes: PhoneCodeRepository,
	private val oneTime: OneTimeCodes,
	private val sender: CodeSender,
	transaction: TransactionTemplate,
	@param:Qualifier("applicationTaskExecutor") private val executor: TaskExecutor,
) : TransactionalService(transaction) {
	private val limitLock = Any()

	/**
	 * It goes to the [email] too when WhatsApp and SMS cannot send it or come later in the order. A chosen [channel] is the only one used. With [deliver] false nothing is sent, but the limits and the answer are the same,
	 * so a caller cannot find out whether the number has an account. A code for an [account] opens only that one, because it can
	 * go to its email, and the number can have another account.
	 */
	fun send(phone: String, purpose: CodePurpose, language: String, channel: OtpChannel? = null, email: String? = null, deliver: Boolean = true, account: UUID? = null) {
		sender.requireChannel(emailToo = purpose == CodePurpose.LOGIN, channel)
		val code = oneTime.new()
		// One request at a time, so requests at the same moment cannot get around the limits.
		// This covers one running server. More than one would need a lock in the database.
		val id = synchronized(limitLock) {
			inTransaction {
				val now = Instant.now()
				if (codes.countByPhoneAndCreatedAtAfter(phone, now - RESEND_DELAY) > 0 ||
					codes.countByPhoneAndCreatedAtAfter(phone, now - Duration.ofHours(1)) >= MAX_PER_HOUR
				) throw TooManyRequestsException(ErrorCode.TOO_MANY_CODES)
				codes.save(PhoneCode(phone, purpose, hash(phone, purpose, account, code), createdAt = now, expiresAt = now + TTL)).requireId()
			}
		}
		if (deliver) executor.execute { sender.send(CodeRecipient(phone, email), code, language, channel) { codes.markEmailed(id) } }
	}

	/**
	 * Checks a code and returns its id for [use]. Call it outside a transaction: a wrong guess
	 * must stay counted even though the request fails.
	 */
	fun check(phone: String, purpose: CodePurpose, code: String, account: UUID? = null): UUID {
		val id = inTransaction {
			val sent = codes.findFirstByPhoneAndPurposeOrderByIdDesc(phone, purpose)
			if (sent == null || sent.expiresAt <= Instant.now()) return@inTransaction null
			val id = sent.requireId()
			if (codes.countAttempt(id, MAX_ATTEMPTS) == 0) return@inTransaction null
			if (oneTime.sameHash(sent.codeHash, hash(phone, purpose, account, oneTime.latinDigits(code)))) id else null
		}
		return id ?: throw invalid()
	}

	/** Uses up a checked code together with the change it allows. If that change fails, the code still works. */
	@Transactional(propagation = Propagation.MANDATORY)
	fun use(id: UUID) {
		if (codes.markUsed(id, Instant.now()) == 0) throw invalid()
	}

	/** Whether the code surely went to the phone. */
	fun provesPhone(id: UUID): Boolean = codes.findByIdOrNull(id)?.emailed == false

	private fun hash(phone: String, purpose: CodePurpose, account: UUID?, code: String) = oneTime.hash("phone-code:$purpose:$phone:${account ?: ""}:$code")

	private fun invalid() = BadRequestException(ErrorCode.INVALID_CODE)

	companion object {
		val TTL: Duration = Duration.ofMinutes(5)
		private val RESEND_DELAY: Duration = Duration.ofMinutes(1)
		private const val MAX_ATTEMPTS = 5
		private const val MAX_PER_HOUR = 5
	}
}
