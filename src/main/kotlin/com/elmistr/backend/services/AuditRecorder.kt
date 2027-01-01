package com.elmistr.backend.services

import com.elmistr.backend.entities.AppSetting
import com.elmistr.backend.entities.AppVersion
import com.elmistr.backend.entities.BaseEntity
import com.elmistr.backend.entities.Center
import com.elmistr.backend.entities.CenterMedia
import com.elmistr.backend.entities.Child
import com.elmistr.backend.entities.KeptEntity
import com.elmistr.backend.entities.Role
import com.elmistr.backend.entities.TeacherFile
import com.elmistr.backend.entities.TeacherPlace
import com.elmistr.backend.entities.TeacherPrice
import com.elmistr.backend.entities.User
import com.elmistr.backend.enums.AuditAction
import com.elmistr.backend.enums.AuditedKind
import com.elmistr.backend.repositories.getId
import com.elmistr.backend.responses.AuditChange
import com.elmistr.backend.security.currentUserId
import jakarta.annotation.PostConstruct
import jakarta.persistence.EntityManagerFactory
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.concurrent.ConcurrentHashMap
import org.hibernate.collection.spi.PersistentCollection
import org.hibernate.engine.spi.SessionFactoryImplementor
import org.hibernate.engine.spi.SharedSessionContractImplementor
import org.hibernate.engine.spi.TransactionCompletionCallbacks.AfterCompletionCallback
import org.hibernate.engine.spi.TransactionCompletionCallbacks.BeforeCompletionCallback
import org.hibernate.event.spi.AbstractCollectionEvent
import org.hibernate.event.spi.EventSource
import org.hibernate.event.spi.EventType
import org.hibernate.event.spi.PostDeleteEvent
import org.hibernate.event.spi.PostDeleteEventListener
import org.hibernate.event.spi.PostInsertEvent
import org.hibernate.event.spi.PostInsertEventListener
import org.hibernate.event.spi.PostUpdateEvent
import org.hibernate.event.spi.PostUpdateEventListener
import org.hibernate.event.spi.PreCollectionRecreateEvent
import org.hibernate.event.spi.PreCollectionRecreateEventListener
import org.hibernate.event.spi.PreCollectionRemoveEvent
import org.hibernate.event.spi.PreCollectionRemoveEventListener
import org.hibernate.event.spi.PreCollectionUpdateEvent
import org.hibernate.event.spi.PreCollectionUpdateEventListener
import org.hibernate.persister.entity.EntityPersister
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper
import java.util.UUID

/**
 * Writes the audit log of users, children, centers, and the versions and settings of the apps. It listens to the database layer, so services do not have to
 * remember it. SQL and `@Modifying` queries that change these tables would go unnoticed.
 *
 * Everything one transaction changes in a record becomes one entry, saved in that same transaction.
 */
@Component
class AuditRecorder(
	private val factory: EntityManagerFactory,
	private val jdbc: JdbcClient,
	private val json: JsonMapper,
) : PostInsertEventListener, PostUpdateEventListener, PostDeleteEventListener,
	PreCollectionRecreateEventListener, PreCollectionUpdateEventListener, PreCollectionRemoveEventListener {

	private val open = ConcurrentHashMap<SharedSessionContractImplementor, Changes>()

	@PostConstruct
	fun listen() {
		val registry = factory.unwrap(SessionFactoryImplementor::class.java).eventListenerRegistry
		registry.getEventListenerGroup(EventType.POST_INSERT).appendListener(this)
		registry.getEventListenerGroup(EventType.POST_UPDATE).appendListener(this)
		registry.getEventListenerGroup(EventType.POST_DELETE).appendListener(this)
		registry.getEventListenerGroup(EventType.PRE_COLLECTION_RECREATE).appendListener(this)
		registry.getEventListenerGroup(EventType.PRE_COLLECTION_UPDATE).appendListener(this)
		registry.getEventListenerGroup(EventType.PRE_COLLECTION_REMOVE).appendListener(this)
	}

	override fun requiresPostCommitHandling(persister: EntityPersister) = false

	override fun onPostInsert(event: PostInsertEvent) {
		val entity = event.entity
		if (!isAudited(entity)) return
		val changes = changesOf(event.session)
		when (entity) {
			is User -> changes.of(AuditedKind.USER, entity.requireId()).action = AuditAction.CREATED
			is Center -> changes.of(AuditedKind.CENTER, entity.requireId()).action = AuditAction.CREATED
			is AppVersion -> changes.of(AuditedKind.APP_VERSION, entity.requireId()).action = AuditAction.CREATED
			is AppSetting -> changes.of(AuditedKind.APP_SETTING, entity.requireId()).action = AuditAction.CREATED
			is Child -> {
				changes.of(AuditedKind.CHILD, entity.requireId()).action = AuditAction.CREATED
				changes.of(AuditedKind.USER, entity.userId).add("children", entity.name())
			}
			is CenterMedia -> changes.of(AuditedKind.CENTER, entity.center.requireId()).add("media", entity.kind.name)
			is TeacherFile -> changes.of(AuditedKind.USER, entity.userId).add("documents", entity.kind.name)
			is TeacherPrice -> changes.of(AuditedKind.USER, entity.userId).add("prices", priceText(event.values(event.state)))
			is TeacherPlace -> changes.place(entity.requireId(), null, placeText(event.values(event.state)))
		}
	}

	override fun onPostUpdate(event: PostUpdateEvent) {
		val entity = event.entity
		val oldState = event.oldState
		if (!isAudited(entity) || oldState == null) return
		val before = event.values(oldState)
		val after = event.values(event.state)
		fun changed(field: String) = before[field] != after[field]
		val changes = changesOf(event.session)
		fun fields(kind: AuditedKind, names: List<String>) =
			names.filter(::changed).forEach { changes.of(kind, (entity as BaseEntity).requireId()).set(it, before[it].text(), after[it].text()) }

		when (entity) {
			is KeptEntity if changed("deletedAt") || entity.restored -> deletedOrRestored(entity, changes)
			is User -> {
				fields(AuditedKind.USER, USER_FIELDS)
				if (changed("passwordHash")) changes.of(AuditedKind.USER, entity.requireId()).passwordChanged = true
				if (changed("managedCenterId")) {
					(before["managedCenterId"] as UUID?)?.let { changes.of(AuditedKind.CENTER, it).remove("logins", entity.fullName) }
					(after["managedCenterId"] as UUID?)?.let { changes.of(AuditedKind.CENTER, it).add("logins", entity.fullName) }
				}
			}
			is Child -> {
				fields(AuditedKind.CHILD, CHILD_FIELDS)
				if (changed("userId")) {
					changes.of(AuditedKind.USER, before["userId"] as UUID).remove("children", entity.name())
					changes.of(AuditedKind.USER, entity.userId).add("children", entity.name())
				}
			}
			is Center -> fields(AuditedKind.CENTER, CENTER_FIELDS)
			is AppVersion -> fields(AuditedKind.APP_VERSION, APP_VERSION_FIELDS)
			is AppSetting -> fields(AuditedKind.APP_SETTING, APP_SETTING_FIELDS)
			is TeacherFile -> if (changed("checkedAt")) changes.of(AuditedKind.USER, entity.userId).add("checkedDocuments", entity.kind.name)
			is TeacherPrice -> changes.of(AuditedKind.USER, entity.userId).replace("prices", priceText(before), priceText(after))
			is TeacherPlace -> changes.place(entity.requireId(), placeText(before), placeText(after))
		}
	}

	override fun onPostDelete(event: PostDeleteEvent) {
		val entity = event.entity
		if (!isAudited(entity)) return
		val changes = changesOf(event.session)
		when (entity) {
			is User -> changes.of(AuditedKind.USER, entity.requireId()).action = AuditAction.DELETED
			is AppVersion -> changes.of(AuditedKind.APP_VERSION, entity.requireId()).action = AuditAction.DELETED
			is AppSetting -> changes.of(AuditedKind.APP_SETTING, entity.requireId()).action = AuditAction.DELETED
			is CenterMedia -> changes.of(AuditedKind.CENTER, entity.center.requireId()).remove("media", entity.kind.name)
			is TeacherFile -> changes.of(AuditedKind.USER, entity.userId).remove("documents", entity.kind.name)
			is TeacherPrice -> changes.of(AuditedKind.USER, entity.userId).remove("prices", priceText(event.values(event.deletedState)))
		}
	}

	/** Their rows stay, so the database layer sees a change. The lists of a child stay too, and must have been loaded. */
	private fun deletedOrRestored(entity: KeptEntity, changes: Changes) {
		val action = if (entity.restored) AuditAction.RESTORED else AuditAction.DELETED
		fun list(kind: AuditedKind, id: UUID, field: String, name: String) =
			changes.of(kind, id).let { if (entity.restored) it.add(field, name) else it.remove(field, name) }
		when (entity) {
			is Center -> changes.of(AuditedKind.CENTER, entity.requireId()).action = action
			is Child -> {
				changes.of(AuditedKind.CHILD, entity.requireId()).action = action
				list(AuditedKind.USER, entity.userId, "children", entity.name())
				entity.teachers.forEach { list(AuditedKind.USER, it.requireId(), "students", entity.name()) }
				entity.studyCenters.forEach { list(AuditedKind.CENTER, it.requireId(), "students", entity.name()) }
			}
		}
	}

	override fun onPreRecreateCollection(event: PreCollectionRecreateEvent) = collection(event, before = false, after = true)
	override fun onPreUpdateCollection(event: PreCollectionUpdateEvent) = collection(event, before = true, after = true)
	override fun onPreRemoveCollection(event: PreCollectionRemoveEvent) = collection(event, before = true, after = false)

	/** Replacing a whole list arrives as removing the old one and then creating the new one. */
	private fun collection(event: AbstractCollectionEvent, before: Boolean, after: Boolean) {
		val owner = event.affectedOwnerOrNull ?: return
		if (owner !is User && owner !is Child) return
		val field = event.collectionPersister?.role?.substringAfterLast('.') ?: return
		val list = event.collection?.takeIf { it.wasInitialized() } ?: return
		val tracked = changesOf(event.session).lists.getOrPut(owner to field) { TrackedList(if (before) list.saved() else emptySet()) }
		tracked.after = if (after) (list as Collection<*>).filterNotNull().toSet() else emptySet()
	}

	/** What the list held when it was loaded. Hibernate keeps sets as the keys of a map. */
	private fun PersistentCollection<*>.saved(): Set<Any> = (storedSnapshot as? Map<*, *>)?.keys.orEmpty().filterNotNull().toSet()

	private fun changesOf(session: SharedSessionContractImplementor): Changes = open.getOrPut(session) {
		val queue = (session as EventSource).actionQueue
		// Runs after the last changes were sent to the database, and before the commit.
		queue.registerCallback(BeforeCompletionCallback { save(it) })
		queue.registerCallback(AfterCompletionCallback { _, ended -> open.remove(ended) })
		Changes(currentUserId())
	}

	private fun save(session: SharedSessionContractImplementor) {
		val changes = open.remove(session) ?: return
		changes.lists.forEach { (key, list) -> list(changes, key.first, key.second, list) }
		for ((id, texts) in changes.places) {
			// Only the table knows whose place it is. A place that is already gone needs no details.
			val userId = jdbc.sql("select user_id from teaching_places where id = ?").param(id.toString()).query { row, _ -> row.getId("user_id") }.optional().orElse(null) ?: continue
			changes.of(AuditedKind.USER, userId).replace("placeDetails", texts.first, texts.second)
		}
		val now = LocalDateTime.now(ZoneOffset.UTC)
		for ((key, record) in changes.records) {
			val found = if (record.action == AuditAction.UPDATED) record.result() else emptyList()
			if (record.action == AuditAction.UPDATED && found.isEmpty()) continue
			jdbc.sql("insert into audit_log (kind, record_id, action, actor_id, happened_at, changes) values (:kind, :id, :action, :actor, :now, :changes)")
				.param("kind", key.first.name).param("id", key.second.toString()).param("action", record.action.name)
				.param("actor", changes.actorId?.toString()).param("now", now).param("changes", json.writeValueAsString(found)).update()
		}
	}

	/** Who learns or teaches where is also part of the log of the center or teacher. */
	private fun list(changes: Changes, owner: Any, field: String, list: TrackedList) {
		val added = list.after - list.before
		val removed = list.before - list.after
		val (kind, name) = if (owner is User) AuditedKind.USER to owner.fullName else AuditedKind.CHILD to (owner as Child).name()
		val record = changes.of(kind, (owner as BaseEntity).requireId())
		added.forEach { record.add(field, it.label()) }
		removed.forEach { record.remove(field, it.label()) }

		val (otherKind, otherField) = when (field) {
			"centers" -> AuditedKind.CENTER to "teachers"
			"studyCenters" -> AuditedKind.CENTER to "students"
			"teachers" -> AuditedKind.USER to "students"
			else -> return
		}
		added.forEach { changes.of(otherKind, (it as BaseEntity).requireId()).add(otherField, name) }
		removed.forEach { changes.of(otherKind, (it as BaseEntity).requireId()).remove(otherField, name) }
	}

	private fun isAudited(entity: Any) =
		entity is User || entity is Child || entity is Center || entity is CenterMedia || entity is TeacherFile || entity is TeacherPrice || entity is TeacherPlace ||
			entity is AppVersion || entity is AppSetting

	private fun org.hibernate.event.spi.AbstractPostDatabaseOperationEvent.values(state: Array<Any?>): Map<String, Any?> =
		persister.propertyNames.withIndex().associate { (index, name) -> name to state[index] }

	private fun Any?.text(): String? = if (this is Enum<*>) name else this?.toString()
	private fun Child.name() = "$firstName $lastName".trim()

	private fun Any.label(): String = when (this) {
		is User -> fullName
		is Center -> name
		is Role -> name.name
		is TeacherPlace -> place.name
		else -> toString()
	}

	private fun priceText(values: Map<String, Any?>) =
		listOf("grade", "place", "oneSession", "severalSessions", "term", "fullYear").joinToString(" ") { values[it].text().orEmpty() }

	/** Null for a place without details. */
	private fun placeText(values: Map<String, Any?>): String? =
		listOfNotNull(values["address"] ?: values["maxDistanceKm"], values["lat"]?.let { "($it, ${values["lng"]})" })
			.takeIf { it.isNotEmpty() }?.joinToString(" ", "${values["place"].text()} ")

	private class TrackedList(val before: Set<Any>) {
		var after: Set<Any> = before
	}

	private class Changes(val actorId: UUID?) {
		val records = LinkedHashMap<Pair<AuditedKind, UUID>, Record>()
		val lists = LinkedHashMap<Pair<Any, String>, TrackedList>()
		val places = LinkedHashMap<UUID, Pair<String?, String?>>()

		fun of(kind: AuditedKind, id: UUID): Record = records.getOrPut(kind to id) { Record() }

		fun place(id: UUID, before: String?, after: String?) {
			places[id] = (if (id in places) places.getValue(id).first else before) to after
		}
	}

	private class Record {
		var action = AuditAction.UPDATED
		var passwordChanged = false
		private val values = LinkedHashMap<String, Pair<String?, String?>>()
		private val added = LinkedHashMap<String, MutableList<String>>()
		private val removed = LinkedHashMap<String, MutableList<String>>()

		/** Keeps the oldest value when one transaction changes a field twice. */
		fun set(field: String, before: String?, after: String?) {
			values[field] = (if (field in values) values.getValue(field).first else before) to after
		}

		fun add(field: String, value: String) = move(field, value, added, removed)
		fun remove(field: String, value: String) = move(field, value, removed, added)

		fun replace(field: String, before: String?, after: String?) {
			if (before == after) return
			before?.let { remove(field, it) }
			after?.let { add(field, it) }
		}

		private fun move(field: String, value: String, into: MutableMap<String, MutableList<String>>, opposite: Map<String, MutableList<String>>) {
			// Two files of the same kind are different files, but anything else removed and added again has not changed.
			if (field !in FILES && opposite[field]?.remove(value) == true) return
			into.getOrPut(field) { mutableListOf() } += value
		}

		fun result(): List<AuditChange> =
			values.filterValues { it.first != it.second }.map { (field, value) -> AuditChange(field, value.first, value.second) } +
				listOfNotNull(if (passwordChanged) AuditChange("password") else null) +
				(added.keys + removed.keys).map { AuditChange(it, added = added[it].orEmpty().sorted(), removed = removed[it].orEmpty().sorted()) }
					.filter { it.added.isNotEmpty() || it.removed.isNotEmpty() }
	}

	private companion object {
		val FILES = setOf("documents", "media")

		// Chosen one by one, so a secret added to an entity later does not end up in the log.
		val USER_FIELDS = listOf(
			"firstName", "lastName", "email", "emailVerified", "phone", "phoneVerified", "status", "relation", "grade",
			"about", "yearsOfExperience", "takingNewStudents", "reviewRequestedAt", "rejectionReason",
		)
		val CHILD_FIELDS = listOf("firstName", "lastName", "grade", "schoolType", "school")
		val CENTER_FIELDS = listOf("name", "address", "lat", "lng", "active")
		val APP_VERSION_FIELDS = listOf("minimumVersion", "latestVersion", "storeUrl")
		val APP_SETTING_FIELDS = listOf("enabled", "value", "description", "forApps")
	}
}
