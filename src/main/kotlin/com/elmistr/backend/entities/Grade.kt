package com.elmistr.backend.entities

import jakarta.persistence.Entity
import jakarta.persistence.Table
import org.hibernate.annotations.SQLRestriction

/** A school grade, such as `PREP_3`. */
@Entity
@Table(name = "grades")
@SQLRestriction(NOT_DELETED)
class Grade(code: String, nameEn: String, nameAr: String, sortOrder: Int) : CatalogEntry(code, nameEn, nameAr, sortOrder)
