package com.elmistr.backend

import org.flywaydb.core.Flyway
import org.h2.jdbcx.JdbcDataSource
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles
import org.springframework.test.web.servlet.MockMvc
import tools.jackson.databind.json.JsonMapper
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import java.time.Instant
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(FakeSenderConfig::class)
class IdTests {
	@Autowired lateinit var mvc: MockMvc
	@Autowired lateinit var json: JsonMapper
	@Autowired lateinit var encoder: JwtEncoder
	private val api by lazy { ApiClient(mvc, json) }

	@Test
	fun `ids are uuids in the order the records were added`() {
		val made = (1..20).map { api.createCenter("Center in order $it") }
		assertEquals(made.map(UUID::toString).sorted(), made.map(UUID::toString))
		assertTrue(made.all { it.version() == 7 })
	}

	@Test
	fun `an id that is not a uuid is a bad request`() {
		api.call("GET", "/api/users/12", token = api.root()).expect(400, "INVALID_PARAMETER")
	}

	/** So the apps refresh it, instead of showing an error of the server. */
	@Test
	fun `a token with a number as user is refused like an old one`() {
		val now = Instant.now()
		val claims = JwtClaimsSet.builder().issuer("elmistr").issuedAt(now).expiresAt(now.plusSeconds(60)).subject("1").build()
		val token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).tokenValue
		api.call("GET", "/api/me", token = token).expect(401, "INVALID_ACCESS_TOKEN")
	}
}

/** Moves a database with numbers as ids to UUIDs. */
class UuidMigrationTests {
	private val database = JdbcDataSource().apply { setURL("jdbc:h2:mem:uuids;MODE=MySQL;DB_CLOSE_DELAY=-1") }
	private val db = JdbcTemplate(database)

	private fun migrate(to: String) = Flyway.configure().dataSource(database).target(to).load().migrate()
	private fun texts(sql: String): List<String?> = db.queryForList(sql, String::class.java)

	@Test
	fun `everything still belongs together after ids become uuids`() {
		migrate("21")
		for (number in 1..12) db.update(
			"insert into users (id, email, first_name, last_name, status, created_at, updated_at, created_by) values (?, ?, 'A', 'B', 'ACTIVE', now(), now(), ?)",
			number, "$number@test.local", if (number == 1) null else 1,
		)
		db.update("insert into centers (id, name, created_at, updated_at) values (5, 'Center', now(), now())")
		db.update("update users set managed_center_id = 5 where id = 2")
		db.update("insert into user_roles (user_id, role_id) select 3, id from roles where name = 'TEACHER'")
		for (child in 9..10) db.update(
			"insert into children (id, user_id, first_name, last_name, grade, created_at, updated_at) values (?, 4, 'C', 'D', 'PREP_1', now(), now())", child,
		)
		db.update("insert into child_teachers (child_id, teacher_id) values (10, 3)")
		db.update("insert into audit_log (kind, record_id, action, actor_id, happened_at, changes) values ('CHILD', 10, 'CREATED', 4, now(), '[]')")
		// Deleted for good, twice in the log.
		repeat(2) { db.update("insert into audit_log (kind, record_id, action, actor_id, happened_at, changes) values ('USER', 77, 'DELETED', 1, now(), '[]')") }
		val permissions = texts("select concat(r.name, p.permission) from role_permissions p join roles r on r.id = p.role_id order by 1")

		migrate("22")

		assertEquals((1..12).map { "$it@test.local" }, texts("select email from users order by id"), "the order changed")
		assertEquals(12, texts("select id from users").map { UUID.fromString(it) }.filter { it.version() == 7 && it.variant() == 2 }.toSet().size)
		assertEquals(List(11) { "1@test.local" }, texts("select c.email from users u join users c on c.id = u.created_by"))
		assertEquals(listOf<String?>("Center"), texts("select c.name from users u join centers c on c.id = u.managed_center_id where u.email = '2@test.local'"))
		assertEquals(listOf<String?>("TEACHER"), texts("select r.name from user_roles h join roles r on r.id = h.role_id join users u on u.id = h.user_id where u.email = '3@test.local'"))
		assertEquals(listOf<String?>("4@test.local", "4@test.local"), texts("select u.email from children c join users u on u.id = c.user_id"))
		val second = texts("select id from children order by id").last()
		assertEquals(listOf(second), texts("select child_id from child_teachers t join users u on u.id = t.teacher_id where u.email = '3@test.local'"))
		assertEquals(listOf(second), texts("select record_id from audit_log where kind = 'CHILD'"))
		val gone = texts("select record_id from audit_log where kind = 'USER'")
		assertEquals(1, gone.toSet().size)
		assertNotEquals("77", gone.first())
		assertEquals(permissions, texts("select concat(r.name, p.permission) from role_permissions p join roles r on r.id = p.role_id order by 1"))
	}
}
