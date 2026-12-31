package com.elmistr.backend.entities

import jakarta.persistence.*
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
