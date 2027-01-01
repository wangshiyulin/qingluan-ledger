package com.qingluan.ledger

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.exifinterface.media.ExifInterface
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

suspend fun decodeAvatar(context: Context, uri: Uri): Bitmap =
    withContext(Dispatchers.IO) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "无法读取图片" }
        val options =
            BitmapFactory.Options().apply {
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1024) sample *= 2
                inSampleSize = sample
            }
        val raw =
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: error("无法读取图片")
        val orientation =
            context.contentResolver.openInputStream(uri)?.use {
                runCatching { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }
                    .getOrDefault(1)
            } ?: 1
        val matrix =
            Matrix().apply {
                when (orientation) {
                    2 -> setScale(-1f, 1f)
                    3 -> setRotate(180f)
                    4 -> setScale(1f, -1f)
                    5 -> {
                        setRotate(90f)
                        postScale(-1f, 1f)
                    }
                    6 -> setRotate(90f)
                    7 -> {
                        setRotate(-90f)
                        postScale(-1f, 1f)
                    }
                    8 -> setRotate(-90f)
                }
            }
        val oriented = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (oriented !== raw) raw.recycle()
        oriented
    }

fun avatarCropRect(image: Bitmap, zoom: Float, panX: Float, panY: Float): android.graphics.Rect {
    val side = (minOf(image.width, image.height) / zoom.coerceIn(1f, 4f)).toInt().coerceAtLeast(1)
    val x = (image.width / 2f - panX * side - side / 2f).toInt().coerceIn(0, image.width - side)
    val y = (image.height / 2f - panY * side - side / 2f).toInt().coerceIn(0, image.height - side)
    return android.graphics.Rect(x, y, x + side, y + side)
}

fun avatarCrop(image: Bitmap, zoom: Float, panX: Float, panY: Float): Bitmap {
    val rect = avatarCropRect(image, zoom, panX, panY)
    val square = Bitmap.createBitmap(image, rect.left, rect.top, rect.width(), rect.height())
    val scaled = Bitmap.createScaledBitmap(square, 512, 512, true)
    if (square !== image && square !== scaled) square.recycle()
    return if (scaled === image) image.copy(Bitmap.Config.ARGB_8888, false) else scaled
}

suspend fun commitAvatar(context: Context, image: Bitmap) =
    withContext(Dispatchers.IO) {
        val file = android.util.AtomicFile(File(context.filesDir, "avatar.jpg"))
        val stream = file.startWrite()
        try {
            check(image.compress(Bitmap.CompressFormat.JPEG, 90, stream))
            file.finishWrite(stream)
        } catch (e: Throwable) {
            file.failWrite(stream)
            throw e
        }
    }
