package com.elmistr.backend.services.files

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import org.springframework.core.io.FileSystemResource
import org.springframework.core.io.Resource
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import java.io.InputStream

/** Keeps private files on disk under names made here, so nothing a user sends becomes part of a path. */
@Component
class FileStorage(@Value("\${app.files.dir}") dir: String) {
	private val log = LoggerFactory.getLogger(javaClass)
	private val root: Path = Path.of(dir).toAbsolutePath()

	fun save(bytes: ByteArray): String {
		val key = UUID.randomUUID().toString()
		Files.createDirectories(root)
		Files.write(root.resolve(key), bytes)
		return key
	}

	/** For large files, which should not be held in memory. */
	fun save(input: InputStream): String {
		val key = UUID.randomUUID().toString()
		Files.createDirectories(root)
		try {
			Files.copy(input, root.resolve(key))
		} catch (ex: IOException) {
			delete(key)
			throw ex
		}
		return key
	}

	fun open(key: String): Resource = FileSystemResource(root.resolve(key))

	fun read(key: String): ByteArray = Files.readAllBytes(root.resolve(key))

	/** The database no longer refers to the file, so a failure only wastes space and must not fail the request. */
	fun delete(key: String) {
		try {
			Files.deleteIfExists(root.resolve(key))
		} catch (ex: IOException) {
			log.warn("Could not delete file {}", key, ex)
		}
	}

	/** Keeps the files if the current transaction fails, because the database then still refers to them. */
	fun deleteAfterCommit(keys: List<String>) =
		TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
			override fun afterCommit() = keys.forEach(::delete)
		})
}
