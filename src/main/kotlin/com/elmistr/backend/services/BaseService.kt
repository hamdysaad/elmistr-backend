package com.elmistr.backend.services

import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.exceptions.NotFoundException
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.transaction.support.TransactionTemplate

abstract class BaseService {
	protected fun <T : Any> T?.orNotFound(code: ErrorCode): T = this ?: throw NotFoundException(code)

	/**
	 * [sort] comes from the caller: a name in [sortable], alone or followed by `,asc` or `,desc`. Only those names
	 * work, because sorting by a hidden field would reveal it bit by bit.
	 */
	protected fun pageOf(page: Int, size: Int, sort: String?, sortable: Map<String, List<String>>, default: Sort): PageRequest {
		if (page < 0 || size !in 1..100) throw BadRequestException(ErrorCode.INVALID_PAGE)
		// The id comes last, because rows in no fixed order can appear on two pages.
		return PageRequest.of(page, size, (if (sort == null) default else parse(sort, sortable)).and(Sort.by("id")))
	}

	private fun parse(sort: String, sortable: Map<String, List<String>>): Sort {
		val parts = sort.split(',')
		val fields = sortable[parts[0]]
		val direction = if (parts.size == 1) Sort.Direction.ASC else Sort.Direction.fromOptionalString(parts[1]).orElse(null)
		if (fields == null || direction == null || parts.size > 2) throw BadRequestException(ErrorCode.INVALID_SORT)
		return Sort.by(direction, *fields.toTypedArray())
	}
}

/**
 * For services that do slow or outside work, such as sending a code or saving a file, and so
 * cannot be one `@Transactional` method. Other services use [BaseService] and the annotation.
 */
abstract class TransactionalService(private val transaction: TransactionTemplate) : BaseService() {
	/** Any exception undoes the changes made in [block]. */
	@Suppress("UNCHECKED_CAST")
	protected fun <T> inTransaction(block: () -> T): T = transaction.execute<Any?> { block() } as T
}
