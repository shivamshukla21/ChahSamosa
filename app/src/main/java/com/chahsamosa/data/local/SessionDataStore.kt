package com.chahsamosa.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.chahsamosa.domain.model.AppRole
import com.chahsamosa.domain.model.UserSessionProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.chahDataStore: DataStore<Preferences> by preferencesDataStore(name = "chahsamosa_prefs")

class SessionDataStore(private val context: Context) {

    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val SESSION_ID = stringPreferencesKey("session_id")
        val USER_ID = stringPreferencesKey("user_id")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_PHONE = stringPreferencesKey("user_phone")
        val EMAIL_VERIFIED = booleanPreferencesKey("email_verified")
        val PHONE_VERIFIED = booleanPreferencesKey("phone_verified")
        val USER_ROLES = stringPreferencesKey("user_roles")
        val ACTIVE_WORKSPACE = stringPreferencesKey("active_workspace")
        val SELECTED_ZONE_ID = stringPreferencesKey("selected_zone_id")
        val BOOTSTRAP_ETAG = stringPreferencesKey("bootstrap_etag")
        val BOOTSTRAP_JSON = stringPreferencesKey("bootstrap_json")
        val SUPPORT_CHAT_JSON = stringPreferencesKey("support_chat_json")
        val PENDING_PAYMENT_RECOVERY_JSON = stringPreferencesKey("pending_payment_recovery_json")
        val FCM_TOKEN = stringPreferencesKey("fcm_token")
    }

    val sessionFlow: Flow<UserSessionProfile?> = context.chahDataStore.data.map { prefs ->
        val userId = prefs[Keys.USER_ID] ?: return@map null
        val accessToken = prefs[Keys.ACCESS_TOKEN] ?: return@map null
        if (accessToken.isBlank()) return@map null
        val roles = (prefs[Keys.USER_ROLES] ?: "CUSTOMER")
            .split(",")
            .filter { it.isNotBlank() }
            .map { AppRole.fromWire(it) }
            .ifEmpty { listOf(AppRole.CUSTOMER) }
        val activeWorkspace = prefs[Keys.ACTIVE_WORKSPACE]?.let { AppRole.fromWire(it) }
            ?.takeIf { it in roles }
            ?: roles.first()

        UserSessionProfile(
            userId = userId,
            fullName = prefs[Keys.USER_NAME].orEmpty(),
            email = prefs[Keys.USER_EMAIL].orEmpty(),
            phone = prefs[Keys.USER_PHONE].orEmpty(),
            emailVerified = prefs[Keys.EMAIL_VERIFIED] ?: false,
            phoneVerified = prefs[Keys.PHONE_VERIFIED] ?: false,
            roles = roles,
            sessionId = prefs[Keys.SESSION_ID].orEmpty(),
            activeWorkspace = activeWorkspace,
        )
    }

    val selectedZoneIdFlow: Flow<String> = context.chahDataStore.data.map { prefs ->
        val stored = prefs[Keys.SELECTED_ZONE_ID]
        if (stored.isNullOrBlank() || stored.startsWith("zone_blr_")) "zone_delhi" else stored
    }

    suspend fun getAccessToken(): String? = context.chahDataStore.data.first()[Keys.ACCESS_TOKEN]

    suspend fun getRefreshToken(): String? = context.chahDataStore.data.first()[Keys.REFRESH_TOKEN]

    suspend fun getSessionId(): String? = context.chahDataStore.data.first()[Keys.SESSION_ID]

    suspend fun getBootstrapEtag(): String? = context.chahDataStore.data.first()[Keys.BOOTSTRAP_ETAG]

    suspend fun getCachedBootstrapJson(): String? = context.chahDataStore.data.first()[Keys.BOOTSTRAP_JSON]

    suspend fun saveAuthSession(
        accessToken: String,
        refreshToken: String,
        sessionId: String,
        userId: String,
        fullName: String,
        email: String,
        phone: String,
        emailVerified: Boolean,
        phoneVerified: Boolean,
        roles: List<AppRole>,
    ) {
        val defaultWorkspace = when {
            AppRole.VENDOR in roles && AppRole.CUSTOMER !in roles -> AppRole.VENDOR
            AppRole.OPS_ADMIN in roles && roles.size == 1 -> AppRole.OPS_ADMIN
            AppRole.VENDOR in roles -> AppRole.VENDOR
            else -> AppRole.CUSTOMER
        }
        context.chahDataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = accessToken
            prefs[Keys.REFRESH_TOKEN] = refreshToken
            prefs[Keys.SESSION_ID] = sessionId
            prefs[Keys.USER_ID] = userId
            prefs[Keys.USER_NAME] = fullName
            prefs[Keys.USER_EMAIL] = email
            prefs[Keys.USER_PHONE] = phone
            prefs[Keys.EMAIL_VERIFIED] = emailVerified
            prefs[Keys.PHONE_VERIFIED] = phoneVerified
            prefs[Keys.USER_ROLES] = roles.joinToString(",") { it.wireValue }
            prefs[Keys.ACTIVE_WORKSPACE] = defaultWorkspace.wireValue
        }
    }

    suspend fun updateAccountProfile(
        fullName: String,
        email: String,
        phone: String,
        emailVerified: Boolean,
        phoneVerified: Boolean,
    ) {
        context.chahDataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = fullName
            prefs[Keys.USER_EMAIL] = email
            prefs[Keys.USER_PHONE] = phone
            prefs[Keys.EMAIL_VERIFIED] = emailVerified
            prefs[Keys.PHONE_VERIFIED] = phoneVerified
        }
    }

    suspend fun updateRotatedTokens(accessToken: String, refreshToken: String) {
        context.chahDataStore.edit { prefs ->
            prefs[Keys.ACCESS_TOKEN] = accessToken
            prefs[Keys.REFRESH_TOKEN] = refreshToken
        }
    }

    suspend fun setActiveWorkspace(role: AppRole) {
        context.chahDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_WORKSPACE] = role.wireValue
        }
    }

    suspend fun setSelectedZone(zoneId: String) {
        context.chahDataStore.edit { prefs ->
            prefs[Keys.SELECTED_ZONE_ID] = zoneId
        }
    }

    suspend fun saveBootstrapCache(etag: String?, rawJson: String) {
        context.chahDataStore.edit { prefs ->
            if (!etag.isNullOrBlank()) prefs[Keys.BOOTSTRAP_ETAG] = etag
            prefs[Keys.BOOTSTRAP_JSON] = rawJson
        }
    }

    suspend fun getSupportChatJson(): String? = context.chahDataStore.data.first()[Keys.SUPPORT_CHAT_JSON]

    suspend fun saveSupportChatJson(json: String) {
        context.chahDataStore.edit { prefs ->
            prefs[Keys.SUPPORT_CHAT_JSON] = json
        }
    }

    suspend fun clearSupportChatJson() {
        context.chahDataStore.edit { prefs ->
            prefs.remove(Keys.SUPPORT_CHAT_JSON)
        }
    }

    suspend fun getPendingPaymentRecoveryJson(): String? =
        context.chahDataStore.data.first()[Keys.PENDING_PAYMENT_RECOVERY_JSON]

    suspend fun savePendingPaymentRecoveryJson(json: String) {
        context.chahDataStore.edit { prefs ->
            prefs[Keys.PENDING_PAYMENT_RECOVERY_JSON] = json
        }
    }

    suspend fun clearPendingPaymentRecoveryJson() {
        context.chahDataStore.edit { prefs ->
            prefs.remove(Keys.PENDING_PAYMENT_RECOVERY_JSON)
        }
    }

    suspend fun getFcmToken(): String? = context.chahDataStore.data.first()[Keys.FCM_TOKEN]

    suspend fun saveFcmToken(token: String) {
        context.chahDataStore.edit { prefs ->
            prefs[Keys.FCM_TOKEN] = token
        }
    }

    suspend fun clearFcmToken() {
        context.chahDataStore.edit { prefs ->
            prefs.remove(Keys.FCM_TOKEN)
        }
    }

    suspend fun clearSession() {
        context.chahDataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN)
            prefs.remove(Keys.REFRESH_TOKEN)
            prefs.remove(Keys.SESSION_ID)
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.USER_NAME)
            prefs.remove(Keys.USER_EMAIL)
            prefs.remove(Keys.USER_PHONE)
            prefs.remove(Keys.EMAIL_VERIFIED)
            prefs.remove(Keys.PHONE_VERIFIED)
            prefs.remove(Keys.USER_ROLES)
            prefs.remove(Keys.ACTIVE_WORKSPACE)
            prefs.remove(Keys.SUPPORT_CHAT_JSON)
            prefs.remove(Keys.PENDING_PAYMENT_RECOVERY_JSON)
        }
    }
}
