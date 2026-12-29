package com.elmistr.backend.responses

import com.elmistr.backend.enums.Relation
import com.elmistr.backend.enums.SchoolType
import com.elmistr.backend.enums.StudentKind
import java.util.UUID

/** A student as their center sees them, so without phone numbers, emails or the other places they learn at. */
data class CenterStudentResponse(
	val kind: StudentKind,
	val id: UUID,
	val fullName: String,
	val grade: String?,
	/** Only for a child, like the three below. */
	val schoolType: SchoolType?,
	val school: String?,
	/** Like the relation, only for the center's own students. */
	val managedBy: String?,
	val relation: Relation?,
	/** Only those who also teach at this center. */
	val teachers: List<TeacherOption>,
	/** False for someone who only comes for a group that meets at the center. */
	val ownStudent: Boolean,
)

/** A teacher as their center sees them, so without contact details, documents or what they charge elsewhere. */
data class CenterTeacherResponse(val id: UUID, val fullName: String, val profile: TeacherProfileResponse, val prices: List<PriceResponse>)
