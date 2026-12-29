package com.elmistr.backend.entities

import java.time.temporal.ChronoUnit
import jakarta.persistence.PreUpdate
import jakarta.persistence.PrePersist
import com.elmistr.backend.security.currentUserId
import jakarta.persistence.*
import java.time.Instant

/** Every entity has an id from the database. */
@MappedSuperclass
abstract class BaseEntity {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	var id: Long? = null

	fun requireId(): Long = checkNotNull(id) { "${javaClass.simpleName} has not been saved" }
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
	var createdBy: Long? = null

	var updatedBy: Long? = null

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
	private fun now() = Instant.now().truncatedTo(ChronoUnit.MICROS)
}
