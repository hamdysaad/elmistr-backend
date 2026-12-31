package com.elmistr.backend.entities

import com.elmistr.backend.enums.TeachingPlace
import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes

/** Somewhere a teacher gives sessions. Belongs to [User.teachingPlaces]. */
@Entity
@Table(name = "teaching_places")
class TeacherPlace(
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var place: TeachingPlace,
) : AuditedEntity() {
	/**
	 * The teacher's home, which is only for users who have paid, or a description of another place. A center has its
	 * own address.
	 */
	var address: String? = null

	/** Only for students' homes: how far the teacher travels. */
	var maxDistanceKm: Int? = null

	/**
	 * Only for homes: where the teacher's own is, or where they set out from to those of students. Users only see it
	 * roughly. Without it they cannot find the teacher there.
	 */
	var lat: Double? = null
	var lng: Double? = null
}
