package com.elmistr.backend.services

import com.elmistr.backend.entities.GroupStudent
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.repositories.GroupSessionRepository
import com.elmistr.backend.repositories.SessionStudentRepository
import com.elmistr.backend.responses.GroupProgressResponse
import com.elmistr.backend.responses.ProgressResponse
import com.elmistr.backend.responses.StudentProgressResponse
import com.elmistr.backend.responses.oneDecimal
import org.springframework.stereotype.Service
import java.util.UUID
import kotlin.math.roundToInt

/** Counts who came to the sessions that have ended. */
@Service
class ProgressService(private val sessions: GroupSessionRepository, private val attended: SessionStudentRepository) : BaseService() {

	/** Of all [groups] together, and of each. */
	fun of(groups: List<TeachingGroup>): Pair<ProgressResponse, List<GroupProgressResponse>> {
		val ids = groups.map { it.requireId() }
		val counts = if (ids.isEmpty()) emptyMap() else sessions.countOfGroups(ids).associateBy { it.groupId }
		return progress(counts.values) to ids.map { GroupProgressResponse(it, progress(listOfNotNull(counts[it]))) }
	}

	/** In the season of the [group] with its teacher. With [centerId], only what was at that center. */
	fun of(group: TeachingGroup, students: List<GroupStudent>, centerId: UUID?): List<StudentProgressResponse> {
		val counts = attended.countInSeason(group.season.requireId(), group.teacher.requireId(), centerId).associateBy { it.childId ?: it.userId }
		return students.map {
			val count = counts[it.studentId]
			StudentProgressResponse(it.kind, it.studentId, count?.came ?: 0, count?.expected ?: 0, count?.quizAverage?.oneDecimal())
		}
	}

	private fun progress(counts: Collection<GroupSessionRepository.GroupCount>): ProgressResponse {
		val expected = counts.sumOf { it.expected }
		return ProgressResponse(counts.sumOf { it.sessions }, if (expected == 0L) null else (counts.sumOf { it.came } * 100.0 / expected).roundToInt())
	}
}
