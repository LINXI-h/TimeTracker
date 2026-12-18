package com.timetracker.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

/**
 * 自定义玻璃背景图存储：用户通过系统文件选择器选中的图片会被压缩后复制到应用私有目录，
 * 不上传、不联网；文件存在即表示当前使用自定义背景，删除文件即恢复内置默认背景。
 */
object BackgroundStore {
    private const val FILE_NAME = "custom_background.jpg"
    private const val MAX_SAVE_DIM = 1920
    private const val JPEG_QUALITY = 88

    fun file(ctx: Context): File = File(ctx.filesDir, FILE_NAME)

    fun hasCustom(ctx: Context): Boolean = file(ctx).let { it.isFile && it.length() > 1024 }

    fun clear(ctx: Context) {
        val f = file(ctx)
        if (f.exists()) f.delete()
    }

    /** 从系统选择器 Uri 读取图片：按需降采样、按 EXIF 摆正、压成 JPEG 存入私有目录 */
    fun saveFromUri(ctx: Context, uri: Uri): Boolean {
        val resolver = ctx.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // 注意：inJustDecodeBounds 模式下 decodeStream 固定返回 null（只回填 bounds），
        // 不能用它的返回值判断读取失败，只能判断输入流是否打开成功。
        val boundsStream = resolver.openInputStream(uri) ?: return false
        boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_SAVE_DIM * 2) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decodedStream = resolver.openInputStream(uri) ?: return false
        val decoded = decodedStream.use { BitmapFactory.decodeStream(it, null, opts) } ?: return false
        val oriented = applyExifOrientation(ctx, uri, decoded)
        val (tw, th) = fitWithin(oriented.width, oriented.height, MAX_SAVE_DIM)
        val scaled = if (tw != oriented.width || th != oriented.height) {
            Bitmap.createScaledBitmap(oriented, tw, th, true).also { if (it !== oriented) oriented.recycle() }
        } else oriented

        return try {
            val target = file(ctx)
            val ok = FileOutputStream(target).use { scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
            if (!ok) {
                target.delete()
                false
            } else true
        } catch (_: Exception) {
            file(ctx).delete()
            false
        } finally {
            if (!scaled.isRecycled) scaled.recycle()
        }
    }

    /** 加载已保存的自定义背景（降采样到适合屏幕的尺寸，避免占用过多内存） */
    fun loadCustomBitmap(ctx: Context, maxDim: Int = 1800): Bitmap? {
        val f = file(ctx)
        if (!f.isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxDim) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return try {
            BitmapFactory.decodeFile(f.absolutePath, opts)
        } catch (_: Exception) {
            null
        }
    }

    private fun fitWithin(w: Int, h: Int, maxDim: Int): Pair<Int, Int> {
        val m = maxOf(w, h)
        if (m <= maxDim) return w to h
        val s = maxDim.toFloat() / m
        return (w * s).toInt().coerceAtLeast(1) to (h * s).toInt().coerceAtLeast(1)
    }

    private fun applyExifOrientation(ctx: Context, uri: Uri, bmp: Bitmap): Bitmap {
        val orientation = try {
            ctx.contentResolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
                ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        if (orientation == ExifInterface.ORIENTATION_NORMAL || orientation == ExifInterface.ORIENTATION_UNDEFINED) return bmp
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(270f); m.postScale(-1f, 1f) }
            else -> return bmp
        }
        return try {
            Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true).also {
                if (it !== bmp) bmp.recycle()
            }
        } catch (_: Exception) {
            bmp
        }
    }
}