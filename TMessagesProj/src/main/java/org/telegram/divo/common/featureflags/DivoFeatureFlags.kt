package org.telegram.divo.common.featureflags

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import org.telegram.divo.dal.network.DivoApi
import org.telegram.messenger.ApplicationLoader

/**
 * Feature-флаги из админки бэкенда: GET /system/feature-flags
 * (JSON: { "data": [{ "feature": "face_recognition", "flag": 0|1 }] }).
 *
 * Источник истины — админка; значения кэшируются в SharedPreferences, чтобы UI читал их
 * синхронно. Ключа нет / флаги ещё не загрузились → фича выключена (fail-closed).
 */
object DivoFeatureFlags {
    /** Face Recognition: экран поиска по лицу и все входы в него. */
    const val FACE_RECOGNITION = "face_recognition"

    private const val PREFS_NAME = "divo_feature_flags"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val prefs by lazy {
        ApplicationLoader.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    @Volatile
    private var cache: Map<String, Int>? = null

    fun isEnabled(feature: String): Boolean {
        val map = cache ?: loadCached()
        return (map[feature] ?: 0) != 0
    }

    /** Подтянуть флаги с сервера (best-effort; при ошибке остаёмся на кэше). */
    fun refresh() {
        scope.launch {
            runCatching {
                parse(DivoApi.systemService.getFeatureFlags().string())
            }.onSuccess { map ->
                cache = map
                prefs.edit().apply {
                    map.forEach { (key, value) -> putInt(key, value) }
                    apply()
                }
            }
        }
    }

    private fun loadCached(): Map<String, Int> {
        val map = prefs.all.mapNotNull { (key, value) -> (value as? Int)?.let { key to it } }.toMap()
        cache = map
        return map
    }

    private fun parse(body: String?): Map<String, Int> {
        if (body.isNullOrBlank()) return emptyMap()
        val json = JSONObject(body)
        val array = json.optJSONArray("data") ?: JSONArray(body)
        val map = mutableMapOf<String, Int>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            map[item.optString("feature")] = item.optInt("flag", 0)
        }
        return map
    }
}