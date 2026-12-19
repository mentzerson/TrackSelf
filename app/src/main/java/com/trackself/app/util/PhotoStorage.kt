package com.trackself.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID
import kotlin.math.max

/**
 * Copies picked or captured progress photos into internal app storage (filesDir/checkin_photos)
 * so they remain permanently accessible without gallery permission issues.
 */
object PhotoStorage {
    private const val PHOTOS_DIR = "checkin_photos"
    private const val CAMERA_TEMP_DIR = "camera_temp"
    private const val MAX_PHOTO_SIDE_PX = 1600
    private const val JPEG_QUALITY = 84

    internal fun computeInSampleSize(width: Int, height: Int, maxSide: Int): Int {
        if (width <= 0 || height <= 0 || maxSide <= 0) return 1
        val largest = max(width, height)
        var sample = 1
        while (largest / sample > maxSide * 2) {
            sample *= 2
        }
        return sample
    }

    private fun buildExifTransformMatrix(
        exifOrientation: Int,
        srcWidth: Int,
        srcHeight: Int,
        maxSide: Int
    ): Matrix {
        val matrix = Matrix()
        when (exifOrientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
        }
        val largest = max(srcWidth, srcHeight)
        if (largest > maxSide) {
            val scale = maxSide.toFloat() / largest.toFloat()
            matrix.postScale(scale, scale)
        }
        return matrix
    }

    private fun compressAndNormalizeImageFile(
        sourceFile: File,
        destFile: File,
        maxSide: Int = MAX_PHOTO_SIDE_PX,
        jpegQuality: Int = JPEG_QUALITY
    ): Boolean {
        var decoded: Bitmap? = null
        var transformed: Bitmap? = null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxSide)
            }
            decoded = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts) ?: return false

            val orientation = runCatching {
                ExifInterface(sourceFile.absolutePath)
                    .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            val matrix = buildExifTransformMatrix(orientation, decoded.width, decoded.height, maxSide)
            val outputBitmap = if (!matrix.isIdentity) {
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                    .also { if (it !== decoded) transformed = it }
            } else {
                decoded
            }

            destFile.outputStream().buffered().use { out ->
                outputBitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
            }
            destFile.exists() && destFile.length() > 0L
        } catch (_: Exception) {
            runCatching { destFile.delete() }
            false
        } finally {
            transformed?.let { if (!it.isRecycled) it.recycle() }
            decoded?.let { if (!it.isRecycled) it.recycle() }
        }
    }

    internal fun isSafePhotoFileName(fileName: String?): Boolean {
        if (fileName.isNullOrBlank()) return false
        if (fileName.trim() != fileName) return false
        if (fileName.contains('\u0000')) return false
        if (fileName.contains('/') || fileName.contains('\\')) return false
        if (fileName.contains("..")) return false
        return true
    }

    private fun safePhotoFile(context: Context, fileName: String?): File? {
        if (!isSafePhotoFileName(fileName)) return null
        return runCatching {
            val photosDir = getPhotosDir(context).canonicalFile
            val target = File(photosDir, fileName!!).canonicalFile
            if (target.parentFile == photosDir) target else null
        }.getOrNull()
    }

    fun getPhotosDir(context: Context): File {
        return File(context.filesDir, PHOTOS_DIR).apply { if (!exists()) mkdirs() }
    }

    fun resolvePhotoFile(context: Context, fileName: String?): File? {
        return safePhotoFile(context, fileName)?.takeIf { it.exists() }
    }

    fun copyUriToInternalStorage(context: Context, sourceUri: Uri, tag: String): String? {
        val fileName = "${tag}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg"
        val destFile = File(getPhotosDir(context), fileName)
        val tempDir = File(context.cacheDir, CAMERA_TEMP_DIR).apply { if (!exists()) mkdirs() }
        val tempFile = File(tempDir, "import_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.tmp")
        return try {
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                tempFile.outputStream().buffered().use { output ->
                    input.copyTo(output)
                }
            } ?: return null

            val normalized = compressAndNormalizeImageFile(tempFile, destFile)
            if (normalized) {
                fileName
            } else {
                tempFile.copyTo(destFile, overwrite = true)
                fileName
            }
        } catch (_: Exception) {
            runCatching { destFile.delete() }
            null
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    fun createTempCameraUri(context: Context, tag: String): Pair<Uri, File> {
        val tempDir = File(context.cacheDir, CAMERA_TEMP_DIR).apply { if (!exists()) mkdirs() }
        val file = File(tempDir, "cam_${tag}_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return uri to file
    }

    fun moveTempFileToInternal(context: Context, tempFile: File, tag: String): String? {
        if (!tempFile.exists() || tempFile.length() == 0L) return null
        val fileName = "${tag}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg"
        val destFile = File(getPhotosDir(context), fileName)
        return try {
            val normalized = compressAndNormalizeImageFile(tempFile, destFile)
            if (!normalized) {
                tempFile.copyTo(destFile, overwrite = true)
            }
            tempFile.delete()
            fileName
        } catch (_: Exception) {
            runCatching { destFile.delete() }
            null
        }
    }

    fun deletePhoto(context: Context, fileName: String?) {
        val target = safePhotoFile(context, fileName) ?: return
        runCatching {
            target.delete()
        }
    }
}
