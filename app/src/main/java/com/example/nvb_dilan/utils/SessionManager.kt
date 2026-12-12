package com.example.nvb_dilan.utils

import android.content.Context
import android.content.SharedPreferences
import com.example.nvb_dilan.data.model.UserModel

class SessionManager(private val context: Context) {
    private val pref: SharedPreferences = context.getSharedPreferences("user_session", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_IS_LOGIN = "is_login"
        private const val KEY_ID = "id"
        private const val KEY_NAMA_LENGKAP = "nama_lengkap"
        private const val KEY_USERNAME = "username"
        private const val KEY_EMAIL = "email"
        private const val KEY_PASSWORD = "password"
        private const val KEY_NO_HP = "no_hp"
        private const val KEY_SALDO_POIN = "saldo_poin"
        private const val KEY_LEVEL_MEMBER = "level_member"
        private const val KEY_ROLE = "role"
    }

    fun saveUser(user: UserModel) {
        pref.edit().apply {
            putBoolean(KEY_IS_LOGIN, true)
            putLong(KEY_ID, user.id ?: 0L)
            putString(KEY_NAMA_LENGKAP, user.nama_lengkap)
            putString(KEY_USERNAME, user.username)
            putString(KEY_EMAIL, user.email)
            putString(KEY_PASSWORD, user.password)
            putString(KEY_NO_HP, user.no_hp)
            putInt(KEY_SALDO_POIN, user.saldo_poin)
            putString(KEY_LEVEL_MEMBER, user.level_member)
            putString(KEY_ROLE, "user")
            apply()
        }
    }

    fun getUser(): UserModel? {
        if (!isLoggedIn()) return null
        return UserModel(
            id = pref.getLong(KEY_ID, 0L),
            nama_lengkap = pref.getString(KEY_NAMA_LENGKAP, "") ?: "",
            username = pref.getString(KEY_USERNAME, "") ?: "",
            email = pref.getString(KEY_EMAIL, "") ?: "",
            password = pref.getString(KEY_PASSWORD, "") ?: "",
            no_hp = pref.getString(KEY_NO_HP, "") ?: "",
            saldo_poin = pref.getInt(KEY_SALDO_POIN, 500),
            level_member = pref.getString(KEY_LEVEL_MEMBER, "Gold Member") ?: "Gold Member",
            role = "user"
        )
    }

    fun updatePassword(newPassword: String) {
        pref.edit().putString(KEY_PASSWORD, newPassword).apply()
    }

    fun updateSaldoPoin(saldo: Int) {
        pref.edit().putInt(KEY_SALDO_POIN, saldo).apply()
    }

    fun saveProfilePhotoUri(uriString: String) {
        val username = getUser()?.username?.ifEmpty { null }
            ?: pref.getString(KEY_USERNAME, "default")
            ?: "default"

        val photoPref = context.getSharedPreferences("user_profile_photos", Context.MODE_PRIVATE)
        photoPref.edit().putString("photo_uri_$username", uriString).apply()
    }

    fun getProfilePhotoUri(): String? {
        val username = getUser()?.username?.ifEmpty { null }
            ?: pref.getString(KEY_USERNAME, "default")
            ?: "default"

        val photoPref = context.getSharedPreferences("user_profile_photos", Context.MODE_PRIVATE)
        return photoPref.getString("photo_uri_$username", null)
    }

    fun isLoggedIn(): Boolean = pref.getBoolean(KEY_IS_LOGIN, false)

    fun logout() {
        pref.edit().clear().apply()
    }
}
