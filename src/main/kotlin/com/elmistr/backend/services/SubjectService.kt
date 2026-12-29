package com.elmistr.backend.services

import com.elmistr.backend.entities.Subject
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.repositories.SubjectRepository
import org.springframework.stereotype.Service

@Service
class SubjectService(subjects: SubjectRepository) : CatalogService<Subject>(
	subjects, notFound = ErrorCode.SUBJECT_NOT_FOUND, codeInUse = ErrorCode.SUBJECT_CODE_IN_USE, inUse = ErrorCode.SUBJECT_IN_USE, invalid = ErrorCode.INVALID_SUBJECT,
) {
	override fun newEntry(code: String, nameEn: String, nameAr: String, sortOrder: Int) = Subject(code, nameEn, nameAr, sortOrder)
}
