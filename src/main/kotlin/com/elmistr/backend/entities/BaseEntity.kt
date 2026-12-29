package com.elmistr.backend.entities

import java.time.temporal.ChronoUnit
import jakarta.persistence.PreUpdate
import jakarta.persistence.PrePersist
import com.elmistr.backend.security.currentUserId
import jakarta.persistence.*
import java.time.Instant
import java.util.UUID
import org.hibernate.annotations.UuidGenerator

/** Every entity has a UUID that starts with the time it was made, so ordering by id is the order in which they were added. */
@MappedSuperclass
abstract class BaseEntity {
	@Id
	@UuidGenerator(style = UuidGenerator.Style.VERSION_7)
	var id: UUID? = null

	fun requireId(): UUID = checkNotNull(id) { "${javaClass.simpleName} has not been saved" }
}

/**
 * For entities people edit: records when and by whom each was created and last changed.
 * The people are null when nobody was signed in, for example when someone registers.
 */
@MappedSuperclass
abstract class AuditedEntity : BaseEntity() {
	@Column(nullable = false, updatable = false)
	var createdAt: Instant? = null

	@Column(nullable = false)
	var updatedAt: Instant? = null

	@Column(updatable = false)
	var createdBy: UUID? = null

	var updatedBy: UUID? = null

	/**
	 * Call it after changing only a collection, such as the roles of a user, because the database layer does not see
	 * that as a change of the entity itself.
	 */
	fun touch() {
		updatedAt = now()
	}

	@PrePersist
	protected fun recordCreation() {
		createdAt = now()
		createdBy = currentUserId()
		updatedAt = createdAt
		updatedBy = createdBy
	}

	@PreUpdate
	protected fun recordChange() {
		updatedAt = now()
		updatedBy = currentUserId()
	}

	/** As precise as the database. */
	protected fun now(): Instant = Instant.now().truncatedTo(ChronoUnit.MICROS)
}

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

const val NOT_DELETED = "deleted_at is null"
