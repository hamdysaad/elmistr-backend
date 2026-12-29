package com.elmistr.backend.enums

/** What stays in the database after it is deleted, and can be restored. */
enum class DeletedKind { CHILD, SESSION, GROUP, CENTER, GRADE, SUBJECT }
