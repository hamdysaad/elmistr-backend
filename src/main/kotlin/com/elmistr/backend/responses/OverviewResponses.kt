package com.elmistr.backend.responses

/** A group in a list of many teachers. */
data class GroupOverviewResponse(
	val group: GroupResponse,
	val season: SeasonOption,
	/** Whose season it is. Null when it belongs to the teacher. */
	val seasonCenter: GroupCenter?,
	val progress: ProgressResponse,
)

/** A season to choose from. It belongs to either the [center] or the [teacher]. */
data class SeasonOverviewResponse(val season: SeasonOption, val center: GroupCenter?, val teacher: GroupTeacher?)

/** A session in a list of many teachers. */
data class SessionOverviewResponse(val session: SessionResponse, val teacher: GroupTeacher)
