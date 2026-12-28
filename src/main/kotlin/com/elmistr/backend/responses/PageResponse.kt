package com.elmistr.backend.responses

import org.springframework.data.domain.Page

data class PageResponse<T>(val items: List<T>, val page: Int, val size: Int, val totalItems: Long, val totalPages: Int)

fun <T : Any> Page<T>.toResponse() = PageResponse(content, number, size, totalElements, totalPages)
