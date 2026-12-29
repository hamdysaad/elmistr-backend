package com.elmistr.backend.responses

import com.elmistr.backend.entities.User

data class TeacherProfileResponse(
	val about: String?,
	val yearsOfExperience: Int?,
	val takingNewStudents: Boolean,
	val grades: List<String>,
	val subjects: Set<String>,
)

/** [gradePositions] puts the grades in school order. */
fun User.toTeacherProfile(gradePositions: Map<String, Int>) =
	TeacherProfileResponse(about, yearsOfExperience, takingNewStudents, grades.sortedBy { gradePositions[it] }, subjects.toSortedSet())
