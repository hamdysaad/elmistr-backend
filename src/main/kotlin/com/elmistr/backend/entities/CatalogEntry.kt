package com.elmistr.backend.entities

import jakarta.persistence.*

/** Something people choose from a list that admins manage. Other tables refer to its [code], so that never changes. */
@MappedSuperclass
abstract class CatalogEntry(
	@Column(nullable = false, updatable = false)
	var code: String,
	@Column(nullable = false)
	var nameEn: String,
	@Column(nullable = false)
	var nameAr: String,
	@Column(nullable = false)
	var sortOrder: Int,
) : AuditedEntity() {
	/** When off, nobody can choose it any more, but those who already have it keep it. */
	@Column(nullable = false)
	var active: Boolean = true
}
