package org.telegram.divo.common.utils

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.navigation.NavController
import org.telegram.messenger.ApplicationLoader
import org.telegram.messenger.UserConfig
import org.telegram.ui.ActionBar.INavigationLayout
import org.telegram.ui.MainTabsActivity
import java.lang.ref.WeakReference

object DivoDeeplinkDispatcher {

    private const val PREFS_NAME = "divo_pending_deeplinks"
    private const val PENDING_URL_KEY = "pending_url"

    val prefs: SharedPreferences? by lazy {
        ApplicationLoader.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    var pendingEventId by mutableStateOf<Int?>(null)
    var pendingProfileId by mutableStateOf<Int?>(null)

    private var _eventsNavController: WeakReference<NavController>? = null
    private var _modelsNavController: WeakReference<NavController>? = null

    var eventsNavController: NavController?
        get() = _eventsNavController?.get()
        set(value) { _eventsNavController = value?.let { WeakReference(it) } }

    var modelsNavController: NavController?
        get() = _modelsNavController?.get()
        set(value) { _modelsNavController = value?.let { WeakReference(it) } }

    fun consumePendingEventId(): Int? {
        val id = pendingEventId
        pendingEventId = null
        return id
    }

    fun consumePendingProfileId(): Int? {
        val id = pendingProfileId
        pendingProfileId = null
        return id
    }

    fun processPendingDeeplink(actionBarLayout: INavigationLayout?) {
        val pendingUrl = prefs?.getString(PENDING_URL_KEY, null)
        if (!pendingUrl.isNullOrEmpty()) {
            prefs?.edit {remove(PENDING_URL_KEY)}

            val fakeIntent = Intent(Intent.ACTION_VIEW, pendingUrl.toUri())
            handleIntent(fakeIntent, actionBarLayout)
        }
    }

    @JvmStatic
    fun handleIntent(intent: Intent?, actionBarLayout: INavigationLayout?): Boolean {
        if (intent == null || intent.action != Intent.ACTION_VIEW) return false
        val data: Uri = intent.data ?: return false

        val scheme = data.scheme?.lowercase()
        val host = data.host?.lowercase()

        val isApiHost = host == "api.divo.fashion" || host == "api-stage.divo.fashion"
        val isDivoHost = isApiHost || host == "t.divo.global" || host == "divo.global" || host == "www.divo.global" ||
                host == "divo.fashion" || host == "www.divo.fashion"
        if ((scheme == "https" || scheme == "http") && isDivoHost) {
            if (!UserConfig.getInstance(UserConfig.selectedAccount).isClientActivated) {
                prefs?.edit { putString(PENDING_URL_KEY, data.toString()) }
                return false
            }

            val segments = data.pathSegments
            val path = segments.firstOrNull() ?: ""
            val targetId = segments.getOrNull(1)?.toIntOrNull()

            when (path) {
                "profile" -> {
                    if (targetId != null) {
                        if (actionBarLayout == null) {
                            prefs?.edit { putString(PENDING_URL_KEY, data.toString()) }
                            return true
                        }
                        actionBarLayout.presentFragment(org.telegram.divo.screen.profile.FragmentProfileN.newInstance(targetId))
                        return true
                    }
                    return false
                }
                "event" -> {
                    if (targetId != null) {
                        if (actionBarLayout == null) {
                            prefs?.edit { putString(PENDING_URL_KEY, data.toString()) }
                            return true
                        }
                        actionBarLayout.presentFragment(org.telegram.divo.screen.event_details.FragmentEventDetails.newInstance(targetId))
                        return true
                    }
                    return false
                }
                "channel" -> {
                    // Todo реализовать в будущем
                    popToMainTabs(actionBarLayout, 2)
                    return true
                }
                else -> {
                    // Старый REST-хост без пути открывал главный таб; для веб-домена это обычный
                    // Telegram-путь (например t.divo.global/username) — пусть обрабатывает LaunchActivity.
                    if (isApiHost) {
                        popToMainTabs(actionBarLayout, 0)
                        return true
                    }
                    return false
                }
            }
        }

        return false
    }

    private fun popToMainTabs(actionBarLayout: INavigationLayout?, tabPosition: Int) {
        val mainTabs = actionBarLayout?.fragmentStack?.lastOrNull { it is MainTabsActivity } as? MainTabsActivity
        if (mainTabs != null && actionBarLayout != null) {
            val stack = actionBarLayout.fragmentStack
            val index = stack.indexOf(mainTabs)
            if (index >= 0) {
                while (stack.size > index + 2) {
                    actionBarLayout.removeFragmentFromStack(stack[index + 1])
                }
                if (stack.size > index + 1) {
                    actionBarLayout.closeLastFragment(true)
                }
            }
            mainTabs.switchToTabPosition(tabPosition)
        }
    }
}