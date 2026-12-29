package com.elmistr.backend.services

import com.elmistr.backend.entities.CenterMedia
import com.elmistr.backend.enums.CenterMediaKind
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.FileTooLargeException
import com.elmistr.backend.repositories.CenterMediaRepository
import com.elmistr.backend.repositories.CenterRepository
import com.elmistr.backend.responses.CenterMediaResponse
import com.elmistr.backend.responses.toResponse
import com.elmistr.backend.services.files.FileStorage
import com.elmistr.backend.services.files.JPEG
import com.elmistr.backend.services.files.MAX_FILE_BYTES
import com.elmistr.backend.services.files.MP4
import com.elmistr.backend.services.files.PDF
import com.elmistr.backend.services.files.Photos
import com.elmistr.backend.services.files.detectType
import com.elmistr.backend.services.files.isMp4
import org.springframework.core.io.InputStreamSource
import org.springframework.core.io.Resource
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import java.time.Instant
import java.util.UUID

class MediaContent(val type: String, val resource: Resource)

/** The images and videos of a center. */
@Service
class CenterMediaService(
	private val centers: CenterRepository,
	private val media: CenterMediaRepository,
	private val storage: FileStorage,
	transaction: TransactionTemplate,
) : TransactionalService(transaction) {

	/** The content decides whether it is an image or a video. */
	fun upload(centerId: UUID, file: InputStreamSource, size: Long): CenterMediaResponse {
		val video = isMp4(file.inputStream.use { it.readNBytes(12) })
		if (!video && size > MAX_FILE_BYTES) throw FileTooLargeException()
		val image = if (video) null else cleanImage(file.inputStream.use { it.readAllBytes() })
		val key = if (image == null) file.inputStream.use(storage::save) else storage.save(image)
		return try {
			inTransaction {
				// Locked, so two uploads at once cannot both take the last place.
				val center = centers.findLockedById(centerId).orNotFound(ErrorCode.CENTER_NOT_FOUND)
				val kind = if (video) CenterMediaKind.VIDEO else CenterMediaKind.IMAGE
				if (media.countByCenterIdAndKind(centerId, kind) >= MAX.getValue(kind)) throw ConflictException(ErrorCode.TOO_MANY_MEDIA)
				media.save(CenterMedia(center, kind, key, if (video) MP4 else JPEG, image?.size?.toLong() ?: size, Instant.now())).toResponse()
			}
		} catch (ex: Exception) {
			storage.delete(key)
			throw ex
		}
	}

	fun read(centerId: UUID, id: UUID): MediaContent = find(centerId, id).let { MediaContent(it.contentType, storage.open(it.storageKey)) }

	@Transactional
	fun remove(centerId: UUID, id: UUID) {
		val found = find(centerId, id)
		media.delete(found)
		storage.deleteAfterCommit(listOf(found.storageKey))
	}

	private fun cleanImage(bytes: ByteArray): ByteArray {
		val type = detectType(bytes)
		if (type == null || type == PDF) throw BadRequestException(ErrorCode.INVALID_MEDIA)
		return Photos.clean(bytes, maxSide = 1600) ?: throw BadRequestException(ErrorCode.INVALID_MEDIA)
	}

	private fun find(centerId: UUID, id: UUID): CenterMedia = media.findByIdAndCenterId(id, centerId)?.takeIf { centers.existsById(centerId) }.orNotFound(ErrorCode.FILE_NOT_FOUND)

	private companion object {
		val MAX = mapOf(CenterMediaKind.IMAGE to 20L, CenterMediaKind.VIDEO to 5L)
	}
}
