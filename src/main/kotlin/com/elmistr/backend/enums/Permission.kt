package com.elmistr.backend.enums

/**
 * Every endpoint needs one of these, apart from signing in, a person's own account and the lists to choose from.
 * Which roles hold which is in `role_permissions`, and only a super admin changes that.
 */
enum class Permission {
	USER_READ,
	USER_CREATE,
	USER_UPDATE,
	/** Approving, suspending and reactivating. */
	USER_STATUS_UPDATE,
	USER_ROLE_ASSIGN,
	/** Seeing a teacher's photo, ID and certificates, and turning them down. */
	TEACHER_REVIEW,
	/** The subjects and grades of a teacher. */
	TEACHING_UPDATE,
	CHILD_READ,
	/** The seasons of any teacher or center, with their slots, groups and who is in them. */
	SEASON_UPDATE,
	/** What the plans of teachers allow and cost, and which one a teacher has. */
	PLAN_READ,
	PLAN_UPDATE,
	/** Who learns with which teachers and at which centers. */
	MEMBERSHIP_READ,
	MEMBERSHIP_UPDATE,

	CENTER_READ,
	CENTER_CREATE,
	CENTER_UPDATE,
	CENTER_STATUS_UPDATE,
	CENTER_DELETE,
	CENTER_TEACHER_UPDATE,
	CENTER_MEDIA_UPDATE,
	CENTER_ACCOUNT_READ,
	CENTER_ACCOUNT_CREATE,
	CENTER_ACCOUNT_PASSWORD,

	GRADE_READ,
	GRADE_CREATE,
	GRADE_UPDATE,
	GRADE_DELETE,
	SUBJECT_READ,
	SUBJECT_CREATE,
	SUBJECT_UPDATE,
	SUBJECT_DELETE,

	ROLE_READ,
	ROLE_UPDATE,
	/** Seeing who added and last changed something. */
	AUDIT_READ,
	/** Seeing what was deleted, and bringing it back. */
	RECORD_RESTORE,
	/** Whoever has the second decides where codes go, and could so sign in as anyone. Only a super admin has it at first. */
	CODE_PROVIDER_READ,
	CODE_PROVIDER_UPDATE,
	/** Whoever has the second decides where the money of payments goes. Only a super admin has it at first. */
	PAYMENT_GATEWAY_READ,
	PAYMENT_GATEWAY_UPDATE,
	/** What parents booked with any teacher, and their payments and refunds. */
	BOOKING_READ,
	/** Settling online money that could not be used. */
	BOOKING_UPDATE,
	/** Where teachers get their online money. Whoever has the second decides where it goes. Only a super admin has it at first. */
	PAYOUT_ACCOUNT_READ,
	PAYOUT_ACCOUNT_UPDATE,
	/** The versions of the apps that still work, and the settings that they get. */
	APP_CONFIG_READ,
	APP_CONFIG_UPDATE,

	// For a person's own data. Teachers and centers share MY_STUDENTS_READ.
	MY_CHILDREN_READ,
	MY_CHILDREN_CREATE,
	MY_CHILDREN_UPDATE,
	MY_CHILDREN_DELETE,
	MY_MEMBERSHIPS_READ,
	/** Only for users: what they booked, with the payments and refunds. */
	MY_BOOKINGS_READ,
	MY_BOOKINGS_UPDATE,
	/** A teacher's profile, places and prices. */
	MY_TEACHING_READ,
	MY_TEACHING_UPDATE,
	MY_DOCUMENTS_READ,
	MY_DOCUMENTS_UPDATE,
	/** Only for teachers: their seasons with the groups, slots and students in them. */
	MY_SEASONS_READ,
	MY_SEASONS_UPDATE,
	/** Only for teachers: starting and ending sessions, with attendance. */
	MY_SESSIONS_READ,
	MY_SESSIONS_UPDATE,
	/** Only for teachers: the requests of parents, and the payments and refunds. */
	MY_EARNINGS_READ,
	MY_EARNINGS_UPDATE,
	MY_STUDENTS_READ,
	/** Only for centers: adding and removing their students. */
	MY_STUDENTS_UPDATE,
	MY_CENTER_READ,
	/** Its details, images and videos. */
	MY_CENTER_UPDATE;

	val isOwn get() = name.startsWith("MY_")

	/** No other role can be given these. */
	val isForAdmins get() = this in setOf(CODE_PROVIDER_READ, CODE_PROVIDER_UPDATE, PAYMENT_GATEWAY_READ, PAYMENT_GATEWAY_UPDATE, PAYOUT_ACCOUNT_READ, PAYOUT_ACCOUNT_UPDATE)
}
