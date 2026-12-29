package com.elmistr.backend.services

import com.elmistr.backend.entities.TeacherFile
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.TeacherFileKind
import com.elmistr.backend.enums.UserStatus
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.NotFoundException
import com.elmistr.backend.repositories.TeacherFileRepository
import com.elmistr.backend.repositories.UserRepository
import com.elmistr.backend.requests.TeacherReviewRequest
import com.elmistr.backend.responses.TeacherFileResponse
import com.elmistr.backend.responses.UserResponse
import com.elmistr.backend.responses.toResponse
import com.elmistr.backend.services.files.FileContent
import com.elmistr.backend.services.files.FileStorage
import com.elmistr.backend.services.files.JPEG
import com.elmistr.backend.services.files.PDF
import com.elmistr.backend.services.files.Photos
import com.elmistr.backend.services.files.detectType
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import java.time.Instant
import com.elmistr.backend.exceptions.FileTooLargeException
import com.elmistr.backend.services.files.MAX_FILE_BYTES
import java.util.UUID

/** The photo, ID and certificates a teacher sends before an admin approves them. */
@Service
class TeacherReviewService(
	private val users: UserRepository,
	private val files: TeacherFileRepository,
	private val storage: FileStorage,
	private val placesAndPrices: PlacesAndPricesService,
	transaction: TransactionTemplate,
) : TransactionalService(transaction) {
	fun list(userId: UUID): List<TeacherFileResponse> = files.findByUserIdOrderById(userId).map { it.toResponse() }

	fun listForAdmin(userId: UUID): List<TeacherFileResponse> {
		if (!users.existsById(userId)) throw NotFoundException(ErrorCode.USER_NOT_FOUND)
		return list(userId)
	}

	/** Another teacher's file is "not found", so ids reveal nothing. */
	fun read(userId: UUID, id: UUID): FileContent = find(userId, id).let { FileContent(it.contentType, storage.read(it.storageKey)) }

	/** Replaces the file of that kind. Certificates are added instead. */
	fun upload(userId: UUID, kind: TeacherFileKind, bytes: ByteArray): TeacherFileResponse {
		val content = check(kind, bytes)
		val key = storage.save(content.bytes)
		val replaced = mutableListOf<TeacherFile>()
		val saved = try {
			inTransaction {
				val user = lock(userId)
				val existing = files.findByUserIdOrderById(userId).filter { it.kind == kind }
				requireMayReplace(user, kind, existing)
				if (kind != TeacherFileKind.CERTIFICATE) {
					replaced += existing
					files.deleteAll(existing)
				} else if (existing.size >= MAX_CERTIFICATES) {
					throw ConflictException(ErrorCode.TOO_MANY_CERTIFICATES)
				}
				documentsChanged(user, kind)
				files.save(TeacherFile(userId, kind, key, content.type, content.bytes.size.toLong(), Instant.now())).toResponse()
			}
		} catch (ex: Exception) {
			storage.delete(key)
			throw ex
		}
		replaced.forEach { storage.delete(it.storageKey) }
		return saved
	}

	/** Only certificates: the photo and ID are required, so they can be replaced but not removed. */
	fun removeCertificate(userId: UUID, id: UUID) {
		val key = inTransaction {
			val user = lock(userId)
			val file = find(userId, id)
			if (file.kind != TeacherFileKind.CERTIFICATE) throw NotFoundException(ErrorCode.FILE_NOT_FOUND)
			files.delete(file)
			documentsChanged(user, file.kind)
			file.storageKey
		}
		storage.delete(key)
	}

	@Transactional
	fun requestReview(userId: UUID, request: TeacherReviewRequest): UserResponse {
		val user = lock(userId)
		if (user.status != UserStatus.PENDING_APPROVAL) throw ConflictException(ErrorCode.ALREADY_APPROVED)
		val sent = files.findByUserIdOrderById(userId).map { it.kind }
		if (!sent.containsAll(REQUIRED)) throw BadRequestException(ErrorCode.PHOTO_AND_ID_REQUIRED)
		placesAndPrices.setPlaces(user, request.places)
		user.reviewRequestedAt = Instant.now()
		user.rejectionReason = null
		return user.toResponse()
	}

	private fun check(kind: TeacherFileKind, bytes: ByteArray): FileContent {
		if (bytes.size > MAX_FILE_BYTES) throw FileTooLargeException()
		val type = detectType(bytes)
		if (type == null || (type == PDF && kind != TeacherFileKind.CERTIFICATE)) throw BadRequestException(ErrorCode.INVALID_FILE)
		if (kind != TeacherFileKind.PHOTO) return FileContent(type, bytes)
		return FileContent(JPEG, Photos.clean(bytes) ?: throw BadRequestException(ErrorCode.INVALID_FILE))
	}

	/** Once approved, a teacher cannot swap the ID that was checked. */
	private fun requireMayReplace(user: User, kind: TeacherFileKind, existing: List<TeacherFile>) {
		val isId = kind == TeacherFileKind.ID_FRONT || kind == TeacherFileKind.ID_BACK
		if (isId && user.status != UserStatus.PENDING_APPROVAL && existing.any { it.checkedAt != null }) {
			throw ConflictException(ErrorCode.ALREADY_APPROVED)
		}
	}

	/** For files added after the teacher was approved. Approving a teacher checks the others. */
	@Transactional
	fun markChecked(userId: UUID, id: UUID): TeacherFileResponse {
		val file = find(userId, id)
		if (file.checkedAt == null) file.checkedAt = Instant.now()
		return file.toResponse()
	}

	/** Different documents need a new review. */
	private fun documentsChanged(user: User, kind: TeacherFileKind) {
		if (kind != TeacherFileKind.PHOTO) user.reviewRequestedAt = null
	}

	private fun lock(userId: UUID): User = users.findLockedById(userId).orNotFound(ErrorCode.USER_NOT_FOUND)

	private fun find(userId: UUID, id: UUID): TeacherFile =
		files.findByIdAndUserId(id, userId).orNotFound(ErrorCode.FILE_NOT_FOUND)

	private companion object {
		const val MAX_CERTIFICATES = 5
		val REQUIRED = setOf(TeacherFileKind.PHOTO, TeacherFileKind.ID_FRONT, TeacherFileKind.ID_BACK)
	}
}
