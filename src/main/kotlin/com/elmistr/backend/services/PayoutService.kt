package com.elmistr.backend.services

import com.elmistr.backend.common.Identifiers
import com.elmistr.backend.entities.PayoutAccount
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.PaidWith
import com.elmistr.backend.enums.PayoutKind
import com.elmistr.backend.enums.PayoutStatus
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.InvalidFieldsException
import com.elmistr.backend.repositories.PayoutAccountRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.requests.CheckPayoutAccountRequest
import com.elmistr.backend.requests.PayoutAccountRequest
import com.elmistr.backend.requests.WaysToPayRequest
import com.elmistr.backend.responses.PageResponse
import com.elmistr.backend.responses.PayoutAccountDetails
import com.elmistr.backend.responses.PayoutAccountResponse
import com.elmistr.backend.responses.PayoutAccountRow
import com.elmistr.backend.responses.PersonOption
import com.elmistr.backend.responses.WaysToPayResponse
import com.elmistr.backend.responses.toResponse
import com.elmistr.backend.services.codes.ProviderSettings
import java.math.BigInteger
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** How teachers are paid. Online only works after an admin has registered their account with the payment company. */
@Service
@Transactional
class PayoutService(
	private val accounts: PayoutAccountRepository,
	private val users: UserRepository,
	private val gateways: PaymentGatewayService,
	private val cipher: ProviderSettings,
) : BaseService() {

	@Transactional(readOnly = true)
	fun waysToPay(teacherId: UUID): List<PaidWith> {
		val account = accounts.findByTeacherId(teacherId) ?: return listOf(PaidWith.CASH)
		val online = account.online && gateways.methods().isNotEmpty()
		return listOfNotNull(PaidWith.CASH.takeIf { account.cash || !online }, PaidWith.ONLINE.takeIf { online })
	}

	/** Null when the teacher cannot be paid online now. */
	@Transactional(readOnly = true)
	fun merchantId(teacherId: UUID): String? = accounts.findByTeacherId(teacherId)?.takeIf { it.online }?.merchantId

	@Transactional(readOnly = true)
	fun get(teacherId: UUID): WaysToPayResponse {
		val account = accounts.findByTeacherId(teacherId)
		val ways = waysToPay(teacherId)
		return WaysToPayResponse(PaidWith.CASH in ways, PaidWith.ONLINE in ways, account?.acceptsOnline ?: false, account?.toResponse())
	}

	/** It is checked again after every change. Until then parents can pay in cash. */
	fun send(teacherId: UUID, request: PayoutAccountRequest): WaysToPayResponse {
		val teacher = users.findLockedById(teacherId).orNotFound(ErrorCode.USER_NOT_FOUND)
		val number = if (request.kind == PayoutKind.WALLET) wallet(request.number) else iban(request.number)
		val secret = cipher.encrypt(number)
		val name = request.holderName.trim()
		val account = accounts.findByTeacherId(teacherId) ?: PayoutAccount(teacher, request.kind, name, secret, number.takeLast(4), now())
		account.kind = request.kind
		account.holderName = name
		account.number = secret
		account.ending = number.takeLast(4)
		account.sentAt = now()
		account.status = PayoutStatus.CHECKING
		account.rejectReason = null
		account.checkedAt = null
		accounts.saveAndFlush(account)
		return get(teacherId)
	}

	fun choose(teacherId: UUID, request: WaysToPayRequest): WaysToPayResponse {
		users.findLockedById(teacherId)
		if (!request.cash && !request.online) throw InvalidFieldsException(mapOf("cash" to "validation.required"))
		val account = accounts.findByTeacherId(teacherId)
		if (request.online && account?.status != PayoutStatus.CHECKED) throw ConflictException(ErrorCode.PAYOUT_ACCOUNT_NOT_CHECKED)
		account?.acceptsCash = request.cash
		account?.acceptsOnline = request.online
		accounts.flush()
		return get(teacherId)
	}

	/** For admins: those that wait the longest first. */
	@Transactional(readOnly = true)
	fun list(search: String?, status: PayoutStatus?, page: Int, size: Int): PageResponse<PayoutAccountRow> {
		val wanted = Specification<PayoutAccount> { account, _, sql ->
			val teacher = account.get<User>("teacher")
			val name = sql.concat(sql.concat(teacher.get("firstName"), " "), teacher.get<String>("lastName"))
			sql.and(*listOfNotNull(
				status?.let { sql.equal(account.get<PayoutStatus>("status"), it) },
				search?.trim()?.lowercase()?.ifEmpty { null }?.let { sql.greaterThan(sql.locate(sql.lower(name), it), 0) },
			).toTypedArray())
		}
		return accounts.findAll(wanted, pageOf(page, size, null, emptyMap(), Sort.by("sentAt")))
			.map { PayoutAccountRow(it.teacher.toOption(), it.toResponse(), it.merchantId) }.toResponse()
	}

	@Transactional(readOnly = true)
	fun details(teacherId: UUID): PayoutAccountDetails {
		val account = find(teacherId)
		val number = runCatching { cipher.decrypt(account.number) }.getOrNull()
		return PayoutAccountDetails(account.teacher.toOption(), account.toResponse(), account.merchantId, account.teacher.phone, number)
	}

	/** Also changes an earlier decision, for example when the payment company closes the account. */
	fun check(teacherId: UUID, request: CheckPayoutAccountRequest): PayoutAccountDetails {
		users.findLockedById(teacherId)
		val account = find(teacherId)
		val merchantId = request.merchantId?.ifEmpty { null }
		val reason = request.reason?.trim()?.ifEmpty { null }
		if (request.approved && merchantId == null) throw InvalidFieldsException(mapOf("merchantId" to "validation.required"))
		if (!request.approved && reason == null) throw InvalidFieldsException(mapOf("reason" to "validation.required"))
		account.status = if (request.approved) PayoutStatus.CHECKED else PayoutStatus.REJECTED
		if (request.approved) account.merchantId = merchantId
		account.rejectReason = reason.takeUnless { request.approved }
		account.checkedAt = now()
		accounts.flush()
		return details(teacherId)
	}

	private fun find(teacherId: UUID) = accounts.findByTeacherId(teacherId).orNotFound(ErrorCode.PAYOUT_ACCOUNT_NOT_FOUND)

	private fun wallet(raw: String): String =
		Identifiers.phoneOrNull(raw)?.takeIf(EGYPTIAN_MOBILE::matches) ?: throw BadRequestException(ErrorCode.INVALID_WALLET)

	/** With its check digits, so that a typing mistake is found before money is sent. */
	private fun iban(raw: String): String {
		val iban = raw.filterNot { it.isWhitespace() || it == '-' }.uppercase()
		val valid = IBAN.matches(iban) && BigInteger((iban.drop(4) + iban.take(4)).map { it.digitToInt(36) }.joinToString("")).mod(BigInteger.valueOf(97)) == BigInteger.ONE
		return if (valid) iban else throw BadRequestException(ErrorCode.INVALID_IBAN)
	}

	private fun PayoutAccount.toResponse() = PayoutAccountResponse(kind, ending, holderName, status, rejectReason, sentAt, checkedAt)
	private fun User.toOption() = PersonOption(requireId(), fullName)

	/** As precise as the database. */
	private fun now(): Instant = Instant.now().truncatedTo(ChronoUnit.MICROS)

	private companion object {
		val EGYPTIAN_MOBILE = Regex("\\+201[0125][0-9]{8}")
		val IBAN = Regex("EG[0-9]{27}")
	}
}
