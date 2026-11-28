package com.teleppapp.teleprompter.data.importer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.teleppapp.teleprompter.data.ai.AiAttachment
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import com.teleppapp.teleprompter.R

/** Tệp đính kèm đã đọc xong, kèm ảnh thu nhỏ (chỉ với ảnh) để hiện trên chip. */
data class ReadAttachment(val attachment: AiAttachment, val thumbnail: Bitmap?)

/**
 * Đọc tệp người dùng đính kèm ở "Sửa cho dễ nói":
 * - Ảnh: thu nhỏ cạnh dài còn 1600px, nén JPEG để gửi cho AI (đủ đọc chữ trên ảnh).
 * - PDF: gửi nguyên tệp (AI đọc được cả PDF scan), tối đa 15 MB.
 * - Word, TXT, MD, CSV: lấy chữ qua [FileImporter], gửi dạng văn bản.
 */
@Singleton
class AttachmentReader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val importer: FileImporter,
) {
    suspend fun read(uri: Uri): ReadAttachment = withContext(Dispatchers.IO) {
        val name = displayName(uri) ?: context.getString(R.string.attachment_default_name)
        val mime = context.contentResolver.getType(uri).orEmpty()
        val ext = name.substringAfterLast('.', "").lowercase()
        when {
            mime.startsWith("image/") || ext in IMAGE_EXT -> readImage(uri, name)
            mime == "application/pdf" || ext == "pdf" -> {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw ImportException(R.string.import_error_open)
                if (bytes.size > MAX_PDF_BYTES) throw ImportException(R.string.attachment_error_pdf_size, MAX_PDF_BYTES / (1024 * 1024))
                ReadAttachment(AiAttachment(name, "application/pdf", bytes = bytes), null)
            }
            else -> {
                val text = importer.import(uri).body.take(MAX_TEXT_CHARS)
                ReadAttachment(AiAttachment(name, "text/plain", text = text), null)
            }
        }
    }

    private fun readImage(uri: Uri, name: String): ReadAttachment {
        val bitmap = decode(uri) ?: throw ImportException(R.string.attachment_error_image)
        val scale = MAX_IMAGE_SIDE.toFloat() / max(bitmap.width, bitmap.height)
        val sized = if (scale < 1f) {
            Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
        } else bitmap
        val bytes = ByteArrayOutputStream().use { out ->
            sized.compress(Bitmap.CompressFormat.JPEG, 85, out)
            out.toByteArray()
        }
        val thumbScale = THUMB_SIDE.toFloat() / max(sized.width, sized.height)
        val thumb = Bitmap.createScaledBitmap(
            sized, (sized.width * thumbScale).toInt().coerceAtLeast(1), (sized.height * thumbScale).toInt().coerceAtLeast(1), true,
        )
        return ReadAttachment(AiAttachment(name, "image/jpeg", bytes = bytes), thumb)
    }

    /** Giải mã ảnh, đã xoay đúng chiều (ImageDecoder tự đọc EXIF); máy cũ dùng BitmapFactory thu nhỏ sẵn. */
    private fun decode(uri: Uri): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val side = max(info.size.width, info.size.height)
                if (side > MAX_IMAGE_SIDE) {
                    val s = MAX_IMAGE_SIDE.toFloat() / side
                    decoder.setTargetSize((info.size.width * s).toInt(), (info.size.height * s).toInt())
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_IMAGE_SIDE) sample *= 2
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        }
    }.getOrNull()

    private fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    companion object {
        const val MAX_ATTACHMENTS = 5
        private const val MAX_IMAGE_SIDE = 1600
        private const val THUMB_SIDE = 160
        private const val MAX_PDF_BYTES = 15 * 1024 * 1024
        private const val MAX_TEXT_CHARS = 20_000
        private val IMAGE_EXT = setOf("jpg", "jpeg", "png", "webp", "heic", "heif")
    }
}
