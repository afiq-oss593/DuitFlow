package com.duitflow.pro.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import io.github.jan.supabase.auth.user.UserInfo
import java.io.File
import java.io.FileOutputStream

object UserProfileStorage {
    private const val PREFS = "duitflow_user_profile"
    private const val KEY_CUSTOM_NAME = "custom_display_name"
    private const val KEY_CUSTOM_AVATAR_PATH = "custom_avatar_path"

    fun getCustomName(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_CUSTOM_NAME, null)?.takeIf { it.isNotBlank() }

    fun setCustomName(context: Context, name: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_CUSTOM_NAME, name.trim()).apply()
    }

    fun getCustomAvatarPath(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_CUSTOM_AVATAR_PATH, null)?.takeIf { File(it).exists() }

    fun saveAvatarFromUri(context: Context, uri: Uri): String? {
        return runCatching {
            val dir = File(context.filesDir, "profile_avatar").apply { mkdirs() }
            val outFile = File(dir, "avatar_user.jpg")

            val orientation = context.contentResolver.openInputStream(uri)?.use { exifStream ->
                ExifInterface(exifStream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val rawBmp = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input)
            } ?: return null

            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }

            val finalBmp = if (degrees != 0f) {
                val matrix = Matrix().apply { postRotate(degrees) }
                Bitmap.createBitmap(rawBmp, 0, 0, rawBmp.width, rawBmp.height, matrix, true).also {
                    if (it != rawBmp) rawBmp.recycle()
                }
            } else {
                rawBmp
            }

            FileOutputStream(outFile).use { out ->
                finalBmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_CUSTOM_AVATAR_PATH, outFile.absolutePath).apply()
            outFile.absolutePath
        }.getOrNull()
    }

    fun clearCustomAvatar(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_CUSTOM_AVATAR_PATH).apply()
    }

    fun resolveDisplayName(context: Context, user: UserInfo?): String {
        getCustomName(context)?.let { return it }
        val meta = user?.userMetadata
        val googleName = listOf("full_name", "name", "display_name")
            .firstNotNullOfOrNull { k -> meta?.get(k)?.toString()?.trim('"')?.takeIf { it.isNotBlank() && it != "null" } }
        if (!googleName.isNullOrBlank()) return googleName
        return user?.email?.substringBefore("@")?.replaceFirstChar { it.uppercase() } ?: "Pengguna DuitFlow"
    }
}
