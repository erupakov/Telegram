package org.telegram.divo.screen.event_list

import android.content.Context
import android.os.Bundle
import android.view.View
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.navigation.NavController
import org.telegram.divo.common.utils.DivoDeeplinkDispatcher
import org.telegram.divo.common.arch.setDivoContent
import org.telegram.messenger.MessagesController
import org.telegram.messenger.UserConfig
import org.telegram.tgnet.TLRPC
import org.telegram.ui.ChannelCreateActivity
import org.telegram.ui.ChatActivity
import org.telegram.ui.ActionBar.BaseFragment
import org.telegram.ui.MainTabsActivityController

class FragmentEventList : BaseFragment() {

    private var eventsNavController: NavController? = null
    private var detailNavController: NavController? = null

    private val isOnHomeScreen = mutableStateOf(true)

    private var mainTabsController: MainTabsActivityController? = null

    fun setMainTabsActivityController(controller: MainTabsActivityController) {
        this.mainTabsController = controller
    }

    override fun createView(context: Context): View {
        if (fragmentView != null) return fragmentView
        actionBar.setAddToContainer(false)

        fragmentView = ComposeView(context).apply {
            setDivoContent {
                EventsNavGraph(
                    onNavControllerReady = { navController ->
                        this@FragmentEventList.eventsNavController = navController
                        DivoDeeplinkDispatcher.eventsNavController = navController
                        navController.addOnDestinationChangedListener { _, destination, _ ->
                            isOnHomeScreen.value = destination.route == EventRoute.Events.route
                            mainTabsController?.setTabsVisible(isOnHomeScreen.value)
                        }
                    },
                    onInnerNavControllerReady = { navController ->
                        detailNavController = navController
                    },
                    // Переходы из профиля организатора — те же, что во вкладках «Модели» и «Настройки».
                    onNavigateToChat = { tgId, tgHash, tgUsername ->
                            val currentAccount = UserConfig.selectedAccount
                            var user = MessagesController.getInstance(currentAccount).getUser(tgId)
                            if (user == null) {
                                user = TLRPC.TL_user()
                                user.id = tgId
                                user.first_name = tgUsername ?: "User"
                                user.username = tgUsername
                                user.access_hash = tgHash ?: 0L
                                MessagesController.getInstance(currentAccount).putUser(user, false)
                            }
                            val args = Bundle()
                            args.putLong("user_id", tgId)
                            presentFragment(ChatActivity(args))
                        },
                        onNavigateToCreateChannel = {
                            val args = Bundle()
                            args.putInt("step", 0)
                            presentFragment(ChannelCreateActivity(args))
                        },
                )
            }
        }
        return fragmentView
    }

    override fun isLightStatusBar(): Boolean {
        return true
    }

    override fun isSupportEdgeToEdge(): Boolean {
        return true
    }

    override fun drawEdgeNavigationBar(): Boolean {
        return false
    }

    override fun onBackPressed(invoked: Boolean): Boolean {
        val inner = detailNavController
        if (inner != null && inner.previousBackStackEntry != null) {
            inner.popBackStack()
            return false
        }

        val outer = eventsNavController
        if (outer != null && outer.previousBackStackEntry != null) {
            outer.popBackStack()
            return false
        }

        return super.onBackPressed(invoked)
    }

    fun openSearchFromBottomBar() {
        eventsNavController?.navigate(EventRoute.Search.route)
    }
}