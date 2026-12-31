package com.elmistr.backend.entities

import jakarta.persistence.*
import java.time.Instant

const val NOT_DELETED = "deleted_at is null"

/**
 * For entities that stay in the database after they are deleted. [updatedBy] is then who deleted it.
 *
 * Each also needs `@SQLRestriction(NOT_DELETED)`, which hides it from everything except native SQL and formulas. The
 * database no longer refuses to delete something in use, so a service must check that itself.
 */
@MappedSuperclass
abstract class KeptEntity : AuditedEntity() {
	/** Null while it is not deleted. */
	var deletedAt: Instant? = null
		protected set

	/** Instead of the `delete` of a repository, which would remove the row. */
	fun markDeleted() {
		deletedAt = now()
	}

	/** Only so the audit log knows. */
	@Transient
	var restored = false
		protected set

	/** Call it after SQL has cleared [deletedAt], because a deleted record cannot be loaded. */
	fun markRestored() {
		restored = true
		touch()
	}
}
