package com.elmistr.backend.enums

/** At a center, in private at one of two homes, or anywhere else, such as online. */
enum class TeachingPlace {
	CENTER, STUDENT_HOME, TEACHER_HOME, OTHER;

	/** Its location is that of the teacher's home, which others may only know roughly. */
	val isHome get() = this == STUDENT_HOME || this == TEACHER_HOME
}
