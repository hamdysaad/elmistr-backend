package com.elmistr.backend.entities

import com.elmistr.backend.enums.App
import com.elmistr.backend.enums.Permission
import com.elmistr.backend.enums.Relation
import com.elmistr.backend.enums.RoleName
import com.elmistr.backend.enums.UserStatus
import jakarta.persistence.*
import java.time.Instant
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.util.UUID

@Entity
@Table(name = "users")
class User(
	@Column(nullable = false)
	var firstName: String,
	@Column(nullable = false)
	var lastName: String,
	var email: String? = null,
	var phone: String? = null,
	/** Null for people who have only signed in through a social provider. */
	var passwordHash: String? = null,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var status: UserStatus = UserStatus.ACTIVE,
) : AuditedEntity(), Student {
	@Column(nullable = false)
	var emailVerified: Boolean = false

	@Column(nullable = false)
	var phoneVerified: Boolean = false

	/** Only for users with children. */
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	var relation: Relation? = null

	/** The code of the [Grade] a user studies in, if they study themselves. */
	var grade: String? = null

	/** Only for teachers. */
	@ElementCollection
	@CollectionTable(name = "teacher_subjects", joinColumns = [JoinColumn(name = "user_id")])
	@Column(name = "subject", nullable = false)
	var subjects: MutableSet<String> = mutableSetOf()

	/** Only for teachers: the codes of the grades they teach. */
	@ElementCollection
	@CollectionTable(name = "teacher_grades", joinColumns = [JoinColumn(name = "user_id")])
	@Column(name = "grade", nullable = false)
	var grades: MutableSet<String> = mutableSetOf()

	/** What a teacher tells users about themselves. */
	var about: String? = null
	var yearsOfExperience: Int? = null

	/** When a teacher turns this off, users can no longer find or book them. */
	@Column(nullable = false)
	var takingNewStudents: Boolean = true

	/** Only for teachers. */
	@OneToMany(cascade = [CascadeType.ALL], orphanRemoval = true)
	@JoinColumn(name = "user_id", nullable = false, updatable = false)
	var teachingPlaces: MutableSet<TeacherPlace> = mutableSetOf()

	/** Only for teachers who teach at a [com.elmistr.backend.enums.TeachingPlace.CENTER]. */
	@ManyToMany
	@JoinTable(
		name = "teacher_centers",
		joinColumns = [JoinColumn(name = "user_id")],
		inverseJoinColumns = [JoinColumn(name = "center_id")],
	)
	var centers: MutableSet<Center> = mutableSetOf()

	/** Who a user learns with. */
	@ManyToMany
	@JoinTable(
		name = "user_teachers",
		joinColumns = [JoinColumn(name = "user_id")],
		inverseJoinColumns = [JoinColumn(name = "teacher_id")],
	)
	override var teachers: MutableSet<User> = mutableSetOf()

	/** Where a user learns, unlike [centers], where a teacher teaches. */
	@ManyToMany
	@JoinTable(
		name = "user_centers",
		joinColumns = [JoinColumn(name = "user_id")],
		inverseJoinColumns = [JoinColumn(name = "center_id")],
	)
	override var studyCenters: MutableSet<Center> = mutableSetOf()

	/** The center that someone with the CENTER role signs in for. Kept when that center is deleted, so restoring it brings its accounts back. */
	var managedCenterId: UUID? = null

	/** When a teacher sent their photo and ID to be checked. */
	var reviewRequestedAt: Instant? = null

	/** What the teacher must fix, after an admin turned down their photo or ID. */
	var rejectionReason: String? = null

	/**
	 * Set while the account exists only because a teacher added a student with this phone number. Nobody can sign in to
	 * it until the owner of the number signs up.
	 */
	var invitedAt: Instant? = null

	var termsAcceptedAt: Instant? = null
	var passwordChangedAt: Instant? = null

	/**
	 * Whether the [phone] and [email] are taken for the teacher app and for the parent app. A teacher and a user can have the
	 * same ones, and anyone else has theirs alone. [giveRoles] sets both.
	 */
	@Column(nullable = false)
	var inTeacherApp: Boolean = true
		protected set

	@Column(nullable = false)
	var inUserApp: Boolean = true
		protected set

	fun isIn(app: App) = if (app == App.TEACHER) inTeacherApp else inUserApp

	/** Whether they are in the same app, so they cannot share a phone number or email. */
	fun sharesAppWith(other: User) = App.entries.any { isIn(it) && other.isIn(it) }

	val fullName: String get() = "$firstName $lastName".trim()

	@ManyToMany
	@JoinTable(
		name = "user_roles",
		joinColumns = [JoinColumn(name = "user_id")],
		inverseJoinColumns = [JoinColumn(name = "role_id")],
	)
	var roles: MutableSet<Role> = mutableSetOf()
		protected set

	fun giveRoles(roles: Set<Role>) {
		this.roles = roles.toMutableSet()
		val names = roleNames()
		inTeacherApp = names.isEmpty() || names.any { it != RoleName.USER }
		inUserApp = names.isEmpty() || names.any { it != RoleName.TEACHER }
	}

	fun roleNames(): Set<RoleName> = roles.mapTo(sortedSetOf()) { it.name }

	/** A teacher under review can sign in and complete their own data, but gets nothing else before they are approved. */
	fun effectivePermissions(): Set<Permission> =
		when (status) {
			UserStatus.ACTIVE -> roles.flatMapTo(sortedSetOf()) { it.effectivePermissions() }
			UserStatus.PENDING_APPROVAL -> roles.flatMap { it.effectivePermissions() }.filterTo(sortedSetOf()) { it.isOwn }
			UserStatus.SUSPENDED -> emptySet()
		}

	/** Whom users may see and book. */
	val isActiveTeacher: Boolean get() = status == UserStatus.ACTIVE && RoleName.TEACHER in roleNames()

	fun isPrivileged(): Boolean = roles.any { it.name.isPrivileged }
}
