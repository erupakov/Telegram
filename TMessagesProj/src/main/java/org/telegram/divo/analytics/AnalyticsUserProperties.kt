package org.telegram.divo.analytics

import android.content.SharedPreferences
import org.telegram.messenger.ApplicationLoader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * User properties GA4 из §7.2 Spec_3: user_role (ID роли A1–E1), role_category, signup_date,
 * city_id, account_kind, user_id. GA4 сбрасывает user properties при холодном старте, поэтому
 * role id, дата регистрации и user id хранятся локально и повторно выставляются restore()
 * при старте приложения.
 */
object AnalyticsUserProperties {
    private const val PREFS = "divo_analytics_user_props"
    private const val KEY_ROLE_ID = "role_id"
    private const val KEY_SIGNUP_DATE = "signup_date"
    private const val KEY_USER_ID = "user_id"

    private val prefs: SharedPreferences
        get() = ApplicationLoader.applicationContext.getSharedPreferences(PREFS, 0)

    /** ID выбранной в онбординге роли (A1–E1): user_role + role_category. */
    var roleId: String?
        get() = prefs.getString(KEY_ROLE_ID, null)
        set(value) {
            if (!value.isNullOrEmpty()) {
                prefs.edit().putString(KEY_ROLE_ID, value).apply()
                DivoAnalytics.setUserProperty("user_role", value)
                DivoAnalytics.setUserProperty("role_category", roleCategory(value))
            } else {
                prefs.edit().remove(KEY_ROLE_ID).apply()
                DivoAnalytics.setUserProperty("user_role", null)
                DivoAnalytics.setUserProperty("role_category", null)
            }
        }

    /** A1–A6 → hiring_org, B1–B4 → hiring_individual, C1–C8 → creative, D1–D5 → talent, E1 → audience. */
    fun roleCategory(roleId: String): String? = when (roleId.firstOrNull()) {
        'A' -> "hiring_org"
        'B' -> "hiring_individual"
        'C' -> "creative"
        'D' -> "talent"
        'E' -> "audience"
        else -> null
    }

    /** signup_date — ISO-дата (YYYY-MM-DD) момента sign_up_complete. */
    fun setSignupDate(date: Date = Date()) {
        val value = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)
        prefs.edit().putString(KEY_SIGNUP_DATE, value).apply()
        DivoAnalytics.setUserProperty("signup_date", value)
    }

    /** GA4 User-ID — внутренний id аккаунта (не email). null — очистить. */
    fun setUserId(userId: Int?) {
        if (userId != null) {
            prefs.edit().putInt(KEY_USER_ID, userId).apply()
        } else {
            prefs.edit().remove(KEY_USER_ID).apply()
        }
        DivoAnalytics.setUserId(userId?.toString())
    }

    /** account_kind: ACQ-001 считает только regular; тестовые/внутренние аккаунты — test/internal. */
    fun setAccountKind(kind: String = "regular") {
        DivoAnalytics.setUserProperty("account_kind", kind)
    }

    /** city_id — GeoNames id города профиля. */
    fun setCityId(cityId: Int?) {
        if (cityId != null && cityId > 0) {
            DivoAnalytics.setUserProperty("city_id", cityId.toString())
        }
    }

    /** Повторно выставить сохранённые свойства при старте приложения. */
    fun restore() {
        roleId?.let { value ->
            DivoAnalytics.setUserProperty("user_role", value)
            DivoAnalytics.setUserProperty("role_category", roleCategory(value))
        }
        prefs.getString(KEY_SIGNUP_DATE, null)?.let {
            DivoAnalytics.setUserProperty("signup_date", it)
        }
        setAccountKind()
        val userId = prefs.getInt(KEY_USER_ID, 0).takeIf { it > 0 }
        DivoAnalytics.setUserId(userId?.toString())
    }
}
