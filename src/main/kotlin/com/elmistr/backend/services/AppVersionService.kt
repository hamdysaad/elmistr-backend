package com.elmistr.backend.services

import com.elmistr.backend.entities.AppVersion
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.repositories.AppVersionRepository
import com.elmistr.backend.repositories.hasValue
import com.elmistr.backend.requests.AppVersionFilter
import com.elmistr.backend.requests.CreateAppVersionRequest
import com.elmistr.backend.requests.UpdateAppVersionRequest
import com.elmistr.backend.responses.AppVersionResponse
import com.elmistr.backend.responses.toResponse
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional
class AppVersionService(private val versions: AppVersionRepository) :
	CrudService<AppVersion, AppVersionFilter, CreateAppVersionRequest, UpdateAppVersionRequest, AppVersionResponse>(versions, ErrorCode.APP_VERSION_NOT_FOUND) {

	override val sortable get() = listOf("app", "platform", "updatedAt").associateWith { listOf(it) }

	override fun visibleTo(userId: UUID): Specification<AppVersion> = Specification.unrestricted()
	override fun matching(filter: AppVersionFilter): Specification<AppVersion> =
		hasValue<AppVersion>("app", filter.app).and(hasValue("platform", filter.platform))

	override fun findOne(userId: UUID, id: UUID): AppVersion? = versions.findByIdOrNull(id)
	override fun respond(entity: AppVersion): AppVersionResponse = entity.toResponse()
	override fun defaultSort(): Sort = Sort.by("app", "platform")

	override fun newEntity(userId: UUID, request: CreateAppVersionRequest): AppVersion {
		if (versions.findByAppAndPlatform(request.app, request.platform) != null) throw ConflictException(ErrorCode.APP_VERSION_EXISTS)
		return AppVersion(request.app, request.platform, request.minimumVersion, request.latestVersion, request.storeUrl.orNull()).also(::requireOrder)
	}

	override fun applyUpdate(entity: AppVersion, request: UpdateAppVersionRequest) {
		request.minimumVersion?.let { entity.minimumVersion = it }
		request.latestVersion?.let { entity.latestVersion = it }
		request.storeUrl?.let { entity.storeUrl = it.orNull() }
		requireOrder(entity)
	}

	/** The app is then never told to update. */
	fun delete(id: UUID) = versions.delete(versions.findByIdOrNull(id).orNotFound(ErrorCode.APP_VERSION_NOT_FOUND))

	/** Otherwise people would have to install a version that is not there yet. */
	private fun requireOrder(version: AppVersion) {
		if (checkNotNull(VersionNumber.of(version.minimumVersion)) > checkNotNull(VersionNumber.of(version.latestVersion))) throw BadRequestException(ErrorCode.APP_VERSION_ORDER)
	}

	private fun String?.orNull() = this?.trim()?.ifEmpty { null }
}
