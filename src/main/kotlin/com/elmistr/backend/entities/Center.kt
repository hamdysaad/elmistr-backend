package com.elmistr.backend.entities

import jakarta.persistence.*
import org.hibernate.annotations.Formula

/** A learning center where teachers give sessions. Its teachers are in [User.centers]. */
@Entity
@Table(name = "centers")
class Center(
	@Column(nullable = false)
	var name: String,
	/** Null only for a center that a teacher once named without an address. */
	var address: String?,
	/** Null only for a center added before locations were required. */
	var lat: Double? = null,
	var lng: Double? = null,
) : AuditedEntity() {
	/** When off, teachers can no longer choose it, but those who already belong to it stay. */
	@Column(nullable = false)
	var active: Boolean = true

	/** As it was when the center was loaded. */
	@Formula("(select count(*) from teacher_centers tc where tc.center_id = id)")
	var teacherCount: Long = 0

	/** Users and children who learn here, as it was when the center was loaded. */
	@Formula("((select count(*) from user_centers uc where uc.center_id = id) + (select count(*) from child_centers cc where cc.center_id = id))")
	var studentCount: Long = 0

	/** Each is added and deleted on its own, but they go with the center. */
	@OneToMany(mappedBy = "center", cascade = [CascadeType.REMOVE])
	@OrderBy("id")
	var media: MutableList<CenterMedia> = mutableListOf()
}
