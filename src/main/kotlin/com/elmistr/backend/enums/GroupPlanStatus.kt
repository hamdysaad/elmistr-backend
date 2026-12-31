package com.elmistr.backend.enums

/** What a teacher can do with a group when their plan is for fewer students than they have. */
enum class GroupPlanStatus {
	OPEN,

	/** Not one that the teacher kept, but some of its sessions are paid. They still take place, and nothing else can be changed. */
	FINISHING,
	READ_ONLY,
}
