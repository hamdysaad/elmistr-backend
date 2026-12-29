package com.elmistr.backend.entities

import jakarta.persistence.Entity
import jakarta.persistence.Table
import org.hibernate.annotations.SQLRestriction

/** A school subject, such as `MATH`. */
@Entity
@Table(name = "subjects")
@SQLRestriction(NOT_DELETED)
class Subject(code: String, nameEn: String, nameAr: String, sortOrder: Int) : CatalogEntry(code, nameEn, nameAr, sortOrder)
