package com.elmistr.backend.entities

import com.elmistr.backend.enums.SchoolType
import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.annotations.SQLRestriction
import org.hibernate.type.SqlTypes
import java.util.UUID

/** Someone a user manages. Children have no login. */
@Entity
@Table(name = "children")
@SQLRestriction(NOT_DELETED)
class Child(
	@Column(nullable = false)
	var userId: UUID,
	@Column(nullable = false)
	var firstName: String,
	@Column(nullable = false)
	var lastName: String,
	/** The code of a [Grade]. */
	@Column(nullable = false)
	var grade: String,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	/** Null when a teacher added the child and the user has not filled it in. */
	var schoolType: SchoolType?,
	var school: String? = null,
) : KeptEntity(), Student {
	val fullName: String get() = "$firstName $lastName".trim()

	/**
	 * Anyone can add a child to a phone number, and must not learn whose it is. So a teacher who did that sees the parent only
	 * once the parent has filled in the child, which a teacher leaves without a [schoolType].
	 */
	fun hidesParentFrom(teacherId: UUID?) = teacherId != null && createdBy == teacherId && schoolType == null

	@ManyToMany
	@JoinTable(
		name = "child_teachers",
		joinColumns = [JoinColumn(name = "child_id")],
		inverseJoinColumns = [JoinColumn(name = "teacher_id")],
	)
	override var teachers: MutableSet<User> = mutableSetOf()

	@ManyToMany
	@JoinTable(
		name = "child_centers",
		joinColumns = [JoinColumn(name = "child_id")],
		inverseJoinColumns = [JoinColumn(name = "center_id")],
	)
	override var studyCenters: MutableSet<Center> = mutableSetOf()
}
