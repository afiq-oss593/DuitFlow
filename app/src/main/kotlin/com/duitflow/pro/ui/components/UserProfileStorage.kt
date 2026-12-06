package com.duitflow.pro.ui.components

import android.content.Context
import io.github.jan.supabase.auth.user.UserInfo

data class BuiltInUserAvatar(
    val id: String,
    val emoji: String,
    val label: String,
    val bgHex: Long
)

object UserProfileStorage {
    private const val PREFS = "duitflow_user_profile"
    private const val KEY_CUSTOM_NAME = "custom_display_name"
    private const val KEY_AVATAR_ID = "selected_builtin_avatar_id"

    val builtInAvatars = listOf(
        BuiltInUserAvatar("cat_oyen", "🐱", "Oyen", 0xFF3B2618),
        BuiltInUserAvatar("cat_putih", "🐈", "Si Putih", 0xFF1E293B),
        BuiltInUserAvatar("cat_hitam", "🐈‍⬛", "Hitam", 0xFF141B29),
        BuiltInUserAvatar("cat_ceria", "😺", "Ceria", 0xFF133B2E),
        BuiltInUserAvatar("cat_senyum", "😸", "Senyum", 0xFF172B4D),
        BuiltInUserAvatar("cat_sayang", "😻", "Sayang", 0xFF331B3F),
        BuiltInUserAvatar("cat_boss", "😼", "Boss", 0xFF3D3212),
        BuiltInUserAvatar("cat_manja", "😽", "Manja", 0xFF2A1E36),
        BuiltInUserAvatar("cat_kejut", "🙀", "Terkejut", 0xFF172B3A),
        BuiltInUserAvatar("cat_sedih", "😿", "Sedih", 0xFF1B2438),
        BuiltInUserAvatar("cat_garang", "😾", "Garang", 0xFF3B1A22),
        BuiltInUserAvatar("cat_tiger", "🐯", "Harimau", 0xFF3D2A12)
    )

    fun getCustomName(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_CUSTOM_NAME, null)?.takeIf { it.isNotBlank() }

    fun setCustomName(context: Context, name: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_CUSTOM_NAME, name.trim()).apply()
    }

    fun getSelectedAvatarId(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_AVATAR_ID, "cat_oyen") ?: "cat_oyen"

    fun setSelectedAvatarId(context: Context, id: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_AVATAR_ID, id).apply()
    }

    fun getSelectedAvatar(context: Context): BuiltInUserAvatar {
        val id = getSelectedAvatarId(context)
        return builtInAvatars.firstOrNull { it.id == id } ?: builtInAvatars.first()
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
