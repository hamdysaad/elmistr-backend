package com.elmistr.backend.services

import com.elmistr.backend.entities.Grade
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.repositories.GradeRepository
import org.springframework.stereotype.Service

@Service
class GradeService(grades: GradeRepository) : CatalogService<Grade>(
	grades, notFound = ErrorCode.GRADE_NOT_FOUND, codeInUse = ErrorCode.GRADE_CODE_IN_USE, inUse = ErrorCode.GRADE_IN_USE, invalid = ErrorCode.INVALID_GRADE,
) {
	override fun newEntry(code: String, nameEn: String, nameAr: String, sortOrder: Int) = Grade(code, nameEn, nameAr, sortOrder)
}
