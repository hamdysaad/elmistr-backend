package com.elmistr.backend.entities

import jakarta.persistence.Entity
import jakarta.persistence.Table

/** A school grade, such as `PREP_3`. */
@Entity
@Table(name = "grades")
class Grade(code: String, nameEn: String, nameAr: String, sortOrder: Int) : CatalogEntry(code, nameEn, nameAr, sortOrder)
