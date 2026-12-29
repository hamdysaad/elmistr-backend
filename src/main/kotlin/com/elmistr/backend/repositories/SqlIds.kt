package com.elmistr.backend.repositories

import java.sql.ResultSet
import java.util.UUID

/** For SQL. The database keeps ids as text, and drivers do not agree on how to send a UUID, so send [UUID.toString]. */
fun ResultSet.getId(column: String): UUID = checkNotNull(getIdOrNull(column)) { "$column is null" }

fun ResultSet.getIdOrNull(column: String): UUID? = getString(column)?.let(UUID::fromString)
