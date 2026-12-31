package com.elmistr.backend.services

import com.elmistr.backend.entities.GroupSlot
import com.elmistr.backend.entities.Season
import com.elmistr.backend.entities.TeachingGroup
import com.elmistr.backend.exceptions.BadRequestException
import com.elmistr.backend.exceptions.ConflictException
import com.elmistr.backend.exceptions.ErrorCode
import com.elmistr.backend.repositories.GroupSlotRepository
import com.elmistr.backend.requests.CreateSlotsRequest
import com.elmistr.backend.requests.SlotRequest
import com.elmistr.backend.responses.GroupOption
import com.elmistr.backend.responses.SLOT_ORDER
import com.elmistr.backend.responses.SeasonSlotResponse
import com.elmistr.backend.responses.minuteOfDay
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * The slots of a season. Its owner adds them first, and then makes groups that each take one or more.
 * Those of a teacher never overlap. Those of a center can, because its teachers give lessons at the same time.
 */
@Service
@Transactional
class SlotService(
	private val slots: GroupSlotRepository,
	private val seasons: SeasonService,
	private val plans: PlanService,
) : BaseService() {

	@Transactional(readOnly = true)
	fun list(teacherId: UUID, seasonId: UUID, byTeacher: Boolean = false): List<SeasonSlotResponse> =
		list(seasons.findOwn(teacherId, seasonId).also { if (byTeacher) plans.requireMayOpen(it) })

	fun add(teacherId: UUID, seasonId: UUID, request: CreateSlotsRequest): List<SeasonSlotResponse> = add(seasons.findOpen(teacherId, seasonId), request)

	fun update(teacherId: UUID, id: UUID, request: SlotRequest): SeasonSlotResponse = change(findOpen(teacherId, id), request)

	fun delete(teacherId: UUID, id: UUID) = delete(findOpen(teacherId, id))

	/** From Saturday, those in a group and those that are free. */
	fun list(season: Season): List<SeasonSlotResponse> = of(season).toResponse()

	/** All or none. The owner of the season must be locked. The same goes for the two below. */
	fun add(season: Season, request: CreateSlotsRequest): List<SeasonSlotResponse> {
		val added = request.slots.map { read(it, season) }
		season.teacherId?.let { teacherId ->
			val before = of(season)
			for ((index, slot) in added.withIndex()) {
				if (added.drop(index + 1).any(slot::overlaps)) throw ConflictException(ErrorCode.SLOT_EXISTS)
				requireFree(teacherId, slot, before)
			}
		}
		slots.saveAllAndFlush(added)
		return added.associateWith { null }.toResponse()
	}

	/** Also moves the group that meets then, whose teacher must be locked. Sessions that were held keep their time. */
	fun change(slot: GroupSlot, request: SlotRequest): SeasonSlotResponse {
		val season = slot.season
		val wanted = read(request, season)
		val all = of(season)
		val group = all[slot]
		group?.let(plans::requireUnlocked)
		val teacherId = season.teacherId
		if (teacherId != null) requireFree(teacherId, wanted, all - slot, group)
		else if (group != null) {
			if ((group.slots - slot).any(wanted::overlaps)) throw ConflictException(ErrorCode.SLOT_TAKEN, group.name)
			seasons.requireNoClash(group, listOf(wanted), season.startDate, season.endDate)
		}
		slot.weekday = wanted.weekday
		slot.onlyOn = wanted.onlyOn
		slot.startMinute = wanted.startMinute
		slot.minutes = wanted.minutes
		return mapOf(slot to group).toResponse().single()
	}

	fun delete(slot: GroupSlot) {
		groupOf(slot)?.let { throw ConflictException(ErrorCode.SLOT_IN_GROUP, it.name) }
		remove(slot)
	}

	/** Null when it is free. */
	fun groupOf(slot: GroupSlot): TeachingGroup? = of(slot.season)[slot]

	/** For changing it. One of a deleted group is not found. */
	fun requireOpen(slot: GroupSlot?): GroupSlot {
		val found = slot.orNotFound(ErrorCode.SLOT_NOT_FOUND)
		seasons.requireOpen(found.season)
		return found.takeIf { it in of(it.season) }.orNotFound(ErrorCode.SLOT_NOT_FOUND)
	}

	fun remove(slot: GroupSlot) {
		slot.deletedAt = Instant.now().truncatedTo(ChronoUnit.MICROS)
	}

	/** Every slot of the season with its group, or null when it is free. */
	fun of(season: Season): Map<GroupSlot, TeachingGroup?> =
		season.groups.flatMap { group -> group.slots.map { it to group } }.toMap<GroupSlot, TeachingGroup?>() + free(season).associateWith { null }

	fun free(season: Season): List<GroupSlot> = slots.findBySeasonIdAndGroupIdIsNull(season.requireId())

	/** Free slots with the same times, for when a group is deleted. Its own stay with it, so it can be restored. */
	fun copy(group: TeachingGroup) {
		slots.saveAll(group.slots.map { GroupSlot(group.season, it.weekday, it.onlyOn, it.startMinute, it.minutes) })
	}

	fun read(request: SlotRequest, season: Season): GroupSlot {
		val start = request.startTime.hour * 60 + request.startTime.minute
		val inSeason = request.date == null || request.date in season.startDate..season.endDate
		if ((request.day == null) == (request.date == null) || !inSeason || start + request.minutes > MINUTES_IN_DAY) {
			throw BadRequestException(ErrorCode.INVALID_SLOT)
		}
		return GroupSlot(season, request.day ?: checkNotNull(request.date).dayOfWeek, request.date, start, request.minutes)
	}

	/** Also not at the time of a group in another season, such as one of a center. [own] is the group that has the slot. */
	private fun requireFree(teacherId: UUID, slot: GroupSlot, others: Map<GroupSlot, TeachingGroup?>, own: TeachingGroup? = null) {
		others.entries.find { it.key.overlaps(slot) }?.let { (_, group) ->
			throw if (group == null) ConflictException(ErrorCode.SLOT_EXISTS) else ConflictException(ErrorCode.SLOT_TAKEN, group.name)
		}
		seasons.findClash(teacherId, listOf(slot), slot.season.startDate, slot.season.endDate) { it === own }
			?.let { throw ConflictException(ErrorCode.SLOT_TAKEN, it.name) }
	}

	private fun findOpen(teacherId: UUID, id: UUID): GroupSlot {
		seasons.lock(teacherId)
		return requireOpen(slots.findOfTeacher(id, teacherId))
	}

	private fun Map<GroupSlot, TeachingGroup?>.toResponse() = toSortedMap(SLOT_ORDER.thenBy { it.requireId() }).map { (slot, group) ->
		SeasonSlotResponse(slot.requireId(), slot.weekday, slot.onlyOn, minuteOfDay(slot.startMinute), slot.minutes, group?.let { GroupOption(it.requireId(), it.name) })
	}

	private companion object {
		const val MINUTES_IN_DAY = 24 * 60
	}
}
