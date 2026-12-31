package com.elmistr.backend.responses

import io.swagger.v3.oas.annotations.media.Schema

data class MapSettingsResponse(
	@field:Schema(description = "Null while the server has no key. The dashboard then shows no map")
	val googleMapsKey: String?,
)
