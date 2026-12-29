package com.elmistr.backend.services.files

import java.awt.Color
import java.awt.RenderingHints
import java.awt.geom.AffineTransform
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.imageio.ImageIO
import javax.imageio.stream.MemoryCacheImageInputStream
import kotlin.math.max
import kotlin.math.roundToInt

const val JPEG = "image/jpeg"
const val PNG = "image/png"
const val PDF = "application/pdf"
const val MP4 = "video/mp4"

/** The largest image or document. Videos may be larger, up to the limit for any upload in application.properties. */
const val MAX_FILE_BYTES = 10L * 1024 * 1024

/** Looks at the content, because the name and type sent with a file can say anything. */
fun detectType(bytes: ByteArray): String? = when {
	bytes.startsWith(0xFF, 0xD8, 0xFF) -> JPEG
	bytes.startsWith(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) -> PNG
	bytes.startsWith(0x25, 0x50, 0x44, 0x46, 0x2D) -> PDF
	else -> null
}

/** Needs the first 12 bytes. QuickTime files (`qt  `) look alike, but many phones and browsers cannot play them. */
fun isMp4(start: ByteArray) = start.size >= 12 &&
	String(start, 4, 4, Charsets.ISO_8859_1) == "ftyp" && String(start, 8, 4, Charsets.ISO_8859_1) != "qt  "

private fun ByteArray.startsWith(vararg start: Int) =
	size >= start.size && start.indices.all { this[it] == start[it].toByte() }

/**
 * Draws a photo again as a smaller JPEG. This drops everything hidden in the original, such as the
 * place it was taken, which could give away a teacher's home. Returns null if it is not a readable image.
 */
object Photos {
	private const val MAX_PIXELS = 50_000_000L

	/** [maxSide] is the longest side of the result, in pixels. */
	fun clean(bytes: ByteArray, maxSide: Int = 1024): ByteArray? {
		val image = try {
			decode(bytes, maxSide)
		} catch (_: Exception) { // Damaged images fail in many ways, not only with IOException.
			null
		} ?: return null
		val out = ByteArrayOutputStream()
		check(ImageIO.write(draw(image, orientation(bytes), maxSide), "jpg", out)) { "No JPEG writer" }
		return out.toByteArray()
	}

	private fun decode(bytes: ByteArray, maxSide: Int): BufferedImage? = MemoryCacheImageInputStream(ByteArrayInputStream(bytes)).use { input ->
		val reader = ImageIO.getImageReaders(input).asSequence().firstOrNull() ?: return null
		try {
			reader.input = input
			val width = reader.getWidth(0)
			val height = reader.getHeight(0)
			// Checked before decoding: a tiny file can claim to be an enormous image.
			if (width.toLong() * height > MAX_PIXELS) return null
			val step = max(1, max(width, height) / (maxSide * 2))
			reader.read(0, reader.defaultReadParam.apply { setSourceSubsampling(step, step, 0, 0) })
		} finally {
			reader.dispose()
		}
	}

	private fun draw(image: BufferedImage, orientation: Int, maxSide: Int): BufferedImage {
		val scale = minOf(1.0, maxSide.toDouble() / max(image.width, image.height))
		val width = max(1, (image.width * scale).roundToInt())
		val height = max(1, (image.height * scale).roundToInt())
		val sideways = orientation == 6 || orientation == 8
		val result = BufferedImage(if (sideways) height else width, if (sideways) width else height, BufferedImage.TYPE_INT_RGB)
		val turn = AffineTransform()
		when (orientation) {
			3 -> { turn.translate(width.toDouble(), height.toDouble()); turn.quadrantRotate(2) }
			6 -> { turn.translate(height.toDouble(), 0.0); turn.quadrantRotate(1) }
			8 -> { turn.translate(0.0, width.toDouble()); turn.quadrantRotate(3) }
		}
		result.createGraphics().apply {
			color = Color.WHITE // Behind transparent images.
			fillRect(0, 0, result.width, result.height)
			setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
			transform(turn)
			drawImage(image, 0, 0, width, height, null)
			dispose()
		}
		return result
	}

	/** Phones often save a photo sideways with a note (EXIF tag 0x0112) on how to turn it. 1 means upright. */
	private fun orientation(bytes: ByteArray): Int = try {
		findOrientation(ByteBuffer.wrap(bytes))
	} catch (_: IndexOutOfBoundsException) {
		1
	} catch (_: IllegalArgumentException) {
		1
	}

	private fun findOrientation(data: ByteBuffer): Int {
		if (data.getShort(0) != 0xFFD8.toShort()) return 1
		var at = 2
		while (true) {
			val marker = data.getShort(at).toInt() and 0xFFFF
			if (marker !in 0xFFE0..0xFFEF && marker != 0xFFFE) return 1 // Past the headers.
			val length = data.getShort(at + 2).toInt() and 0xFFFF
			if (marker == 0xFFE1 && data.getInt(at + 4) == 0x45786966) { // "Exif"
				val tiff = data.slice(at + 10, length - 8)
				tiff.order(if (tiff.get(0) == 'I'.code.toByte()) ByteOrder.LITTLE_ENDIAN else ByteOrder.BIG_ENDIAN)
				val directory = tiff.getInt(4)
				repeat(tiff.getShort(directory).toInt() and 0xFFFF) {
					val entry = directory + 2 + it * 12
					if (tiff.getShort(entry) == 0x0112.toShort()) return tiff.getShort(entry + 8).toInt()
				}
				return 1
			}
			at += 2 + length
		}
	}
}
