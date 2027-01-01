package com.elmistr.backend.services

import com.elmistr.backend.entities.AppSetting
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.repositories.AppSettingRepository
import com.elmistr.backend.repositories.containsText
import com.elmistr.backend.repositories.hasValue
import com.elmistr.backend.requests.AppSettingFilter
import com.elmistr.backend.requests.CreateAppSettingRequest
import com.elmistr.backend.requests.UpdateAppSettingRequest
import com.elmistr.backend.responses.AppSettingResponse
import com.elmistr.backend.responses.toResponse
import org.springframework.data.domain.Sort
import org.springframework.data.jpa.domain.Specification
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
@Transactional
class AppSettingService(private val settings: AppSettingRepository) :
	CrudService<AppSetting, AppSettingFilter, CreateAppSettingRequest, UpdateAppSettingRequest, AppSettingResponse>(settings, ErrorCode.APP_SETTING_NOT_FOUND) {

	override val sortable get() = listOf("name", "updatedAt").associateWith { listOf(it) }

	override fun visibleTo(userId: UUID): Specification<AppSetting> = Specification.unrestricted()
	override fun matching(filter: AppSettingFilter): Specification<AppSetting> =
		containsText<AppSetting>(filter.search, "name", "value", "description").and(hasValue("enabled", filter.enabled))

	override fun findOne(userId: UUID, id: UUID): AppSetting? = settings.findByIdOrNull(id)
	override fun respond(entity: AppSetting): AppSettingResponse = entity.toResponse()
	override fun defaultSort(): Sort = Sort.by("name")

	override fun newEntity(userId: UUID, request: CreateAppSettingRequest): AppSetting {
		if (settings.existsByName(request.name)) throw ConflictException(ErrorCode.APP_SETTING_EXISTS)
		return AppSetting(request.name, request.enabled, request.value.orNull(), request.description.orNull(), request.forApps)
	}

	override fun applyUpdate(entity: AppSetting, request: UpdateAppSettingRequest) {
		request.enabled?.let { entity.enabled = it }
		request.value?.let { entity.value = it.orNull() }
		request.description?.let { entity.description = it.orNull() }
		request.forApps?.let { entity.forApps = it }
	}

	fun delete(id: UUID) = settings.delete(settings.findByIdOrNull(id).orNotFound(ErrorCode.APP_SETTING_NOT_FOUND))

	private fun String?.orNull() = this?.trim()?.ifEmpty { null }
}
