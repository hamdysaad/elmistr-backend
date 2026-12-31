package com.elmistr.backend.entities

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Table

/** There is only one row. */
@Entity
@Table(name = "plan_settings")
class PlanSettings(
	/** While it is off, every teacher can do everything, whatever their plan. */
	@Column(nullable = false)
	var limitsOn: Boolean,
) : AuditedEntity()
