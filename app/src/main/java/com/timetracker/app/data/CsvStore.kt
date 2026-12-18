package com.timetracker.app.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.IOException

/** CSV 文件存取：导出到系统「下载」目录（API 29+ 走 MediaStore，无需权限） */
object CsvStore {

    fun export(context: Context, fileName: String, contentWithBom: String): String {
        val bytes = contentWithBom.toByteArray(Charsets.UTF_8)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("无法在下载目录创建文件")
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: throw IOException("无法写入下载目录")
            return "${Environment.DIRECTORY_DOWNLOADS}/$fileName"
        } else {
            @Suppress("DEPRECATION")
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!dir.exists() && !dir.mkdirs()) throw IOException("无法创建下载目录")
            val f = File(dir, fileName)
            f.writeBytes(bytes)
            return "${Environment.DIRECTORY_DOWNLOADS}/$fileName"
        }
    }

    fun readText(context: Context, uri: Uri): String {
        return context.contentResolver.openInputStream(uri)?.use {
            it.readBytes().toString(Charsets.UTF_8)
        } ?: throw IOException("无法读取所选文件")
    }
}