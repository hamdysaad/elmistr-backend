package com.elmistr.backend.entities

import com.elmistr.backend.enums.BookingLength
import com.elmistr.backend.enums.StudentKind
import com.elmistr.backend.enums.TeachingPlace
import jakarta.persistence.*
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.annotations.SQLDelete
import org.hibernate.annotations.SQLRestriction
import org.hibernate.type.SqlTypes
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** Students who learn together, or a single one. The price is the teacher's for this grade and place. */
@Entity
@Table(name = "teaching_groups")
@SQLRestriction(NOT_DELETED)
class TeachingGroup(
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "season_id", nullable = false, updatable = false)
	var season: Season,
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "teacher_id", nullable = false, updatable = false)
	var teacher: User,
	@Column(nullable = false)
	var name: String,
	/** The code of a [Grade]. */
	@Column(nullable = false)
	var grade: String,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var place: TeachingPlace,
	/** Only for [TeachingPlace.CENTER]. */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "center_id")
	var center: Center?,
	@Column(nullable = false)
	var seats: Int,
) : KeptEntity() {
	/** One that is taken out is free again. */
	@OneToMany(cascade = [CascadeType.PERSIST, CascadeType.MERGE])
	@JoinColumn(name = "group_id")
	var slots: MutableSet<GroupSlot> = mutableSetOf()

	@OneToMany(mappedBy = "teachingGroup", cascade = [CascadeType.ALL], orphanRemoval = true)
	@OrderBy("id")
	var students: MutableList<GroupStudent> = mutableListOf()
}

/** A time in a [season] when a teacher can teach. It is free until it is in [TeachingGroup.slots], and is then when that group meets. */
@Entity
@Table(name = "group_slots")
@SQLRestriction(NOT_DELETED)
class GroupSlot(
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "season_id", nullable = false, updatable = false)
	var season: Season,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var weekday: DayOfWeek,
	/** Null when it repeats every week. */
	var onlyOn: LocalDate?,
	/** After midnight, in Egypt. */
	@Column(nullable = false)
	var startMinute: Int,
	@Column(nullable = false)
	var minutes: Int,
) : BaseEntity() {
	/** Only for queries: it changes when the slots of a group are saved. */
	@Column(name = "group_id", insertable = false, updatable = false)
	var groupId: UUID? = null
		protected set

	/** Null while it is not deleted. */
	var deletedAt: Instant? = null

	fun sameTimeAs(other: GroupSlot) =
		weekday == other.weekday && onlyOn == other.onlyOn && startMinute == other.startMinute && minutes == other.minutes

	fun overlaps(other: GroupSlot) = weekday == other.weekday &&
		(onlyOn == null || other.onlyOn == null || onlyOn == other.onlyOn) &&
		startMinute < other.startMinute + other.minutes && other.startMinute < startMinute + minutes
}

/**
 * A seat in a group, taken by either a [user] or a [child]. Deleting one only marks it as left, so the record stays in
 * the database, and it is no longer found here.
 */
@Entity
@Table(name = "group_students")
@SQLDelete(sql = "update group_students set left_at = current_timestamp(6), in_group = null where id = ?")
@SQLRestriction("left_at is null")
class GroupStudent(
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "group_id", nullable = false, updatable = false)
	var teachingGroup: TeachingGroup,
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "user_id", updatable = false)
	var user: User?,
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "child_id", updatable = false)
	var child: Child?,
	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(nullable = false)
	var paysFor: BookingLength = BookingLength.ONE_SESSION,
	/** The teacher says they already received the money. */
	@Column(nullable = false)
	var paidInCash: Boolean = false,
) : AuditedEntity() {
	val kind: StudentKind get() = if (child == null) StudentKind.USER else StudentKind.CHILD
	val studentId: UUID get() = child?.requireId() ?: checkNotNull(user).requireId()
	val fullName: String get() = child?.fullName ?: checkNotNull(user).fullName

	/** Null for a user who has not said what they study. */
	val studentGrade: String? get() = if (child == null) user?.grade else child?.grade

	fun isFor(kind: StudentKind, id: UUID) = this.kind == kind && studentId == id
}
