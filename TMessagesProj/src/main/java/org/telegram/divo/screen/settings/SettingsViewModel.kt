package org.telegram.divo.screen.settings

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import org.telegram.divo.analytics.AnalyticsEvent
import org.telegram.divo.analytics.DivoAnalytics
import org.telegram.divo.common.arch.BaseViewModel
import org.telegram.divo.common.arch.OffsetPaginator
import org.telegram.divo.common.arch.PaginatedResult
import org.telegram.divo.common.DivoSettings
import org.telegram.divo.dal.dto.event.EventListRequest
import org.telegram.divo.dal.network.DivoApi
import org.telegram.divo.dal.network.DivoResult
import org.telegram.divo.dal.network.getErrorMessage
import org.telegram.divo.entity.Event
import org.telegram.messenger.UserConfig

class SettingsViewModel : BaseViewModel<SettingsViewState, SettingsViewIntent, SettingsViewEffect>() {

    val savedProfilesPaginator = OffsetPaginator { offset, limit ->
        val result = DivoApi.publicationRepository.getFollowing(limit = limit, offset = offset)
        if (result is DivoResult.Success) {
            result.value
        } else {
            throw Exception(result.getErrorMessage())
        }
    }

    /** Сохранённые кастинги: /event/list с фильтром favourite, порядок — по времени сохранения. */
    val savedCastingsPaginator = OffsetPaginator<Event>(limit = 20) { offset, limit ->
        val result = DivoApi.eventRepository.listEvents(
            EventListRequest(offset = offset, limit = limit, favourite = true)
        )
        if (result is DivoResult.Success) {
            PaginatedResult(
                items = result.value.items,
                totalCount = result.value.pagination?.totalCount ?: result.value.items.size
            )
        } else {
            throw Exception(result.getErrorMessage())
        }
    }

    private var savedCastingsLoaded = false

    val blockedUsersPaginator = OffsetPaginator { offset, limit ->
        val result = DivoApi.userRepository.getBlockedUsers(offset = offset, limit = limit)
        if (result is DivoResult.Success) {
            result.value
        } else {
            throw Exception(result.getErrorMessage())
        }
    }

    init {
        DivoAnalytics.logEvent(AnalyticsEvent.SettingsOpened())
        viewModelScope.launch {
            DivoApi.userRepository.currentUserFlow.collect { user ->
                user?.let {
                    val tgUser = UserConfig.getInstance(UserConfig.selectedAccount).currentUser
                    val displayUserName = if (!tgUser?.username.isNullOrEmpty()) "@${tgUser.username}" else ""
                    setState {
                        copy(
                            userId = it.id,
                            role = it.roleLabel,
                            userName = displayUserName,
                            avatarUrl = it.avatarUrl,
                            phoneNumber = it.phone,
                            isModel = it.role.isModel(),
                            measuringSystem = DivoSettings.measuringSystem
                        )
                    }
                }
            }
        }
        loadUserData()
    }

    override fun createInitialState(): SettingsViewState = SettingsViewState()

    private fun logOptionTapped(option: String) {
        DivoAnalytics.logEvent(AnalyticsEvent.SettingsOptionTapped(option))
    }

    override fun handleIntent(intent: SettingsViewIntent) {
        when (intent) {
            SettingsViewIntent.OnEditProfileClicked -> {
                logOptionTapped("edit_profile")
                sendEffect(SettingsViewEffect.NavigateToEditProfile)
            }
            SettingsViewIntent.OnOpenProfileClicked -> {
                logOptionTapped("open_profile")
                sendEffect(SettingsViewEffect.NavigateToProfile())
            }
            SettingsViewIntent.OnSetUsernameClicked -> {
                logOptionTapped("set_username")
                sendEffect(SettingsViewEffect.NavigateToSetUsername)
            }
            SettingsViewIntent.OnFillParametersClicked -> {
                logOptionTapped("fill_parameters")
                sendEffect(SettingsViewEffect.NavigateToFillParameters)
            }
            SettingsViewIntent.OnPromoClicked -> {
                logOptionTapped("promo")
                sendEffect(SettingsViewEffect.NavigateToPromo)
            }
            SettingsViewIntent.OnSavedProfilesClicked -> {
                logOptionTapped("saved_profiles")
                setState { copy(isSavedProfilesSheetVisible = true) }
                viewModelScope.launch {
                    savedProfilesPaginator.loadInitial()
                }
                if (state.value.savedTab == SavedTab.CASTINGS) {
                    viewModelScope.launch {
                        if (!savedCastingsLoaded) {
                            savedCastingsLoaded = true
                            savedCastingsPaginator.loadInitial()
                        } else {
                            savedCastingsPaginator.refreshSilently()
                        }
                    }
                }
            }
            SettingsViewIntent.OnCloseSavedProfilesSheet -> {
                setState { copy(isSavedProfilesSheetVisible = false) }
            }
            is SettingsViewIntent.OnSavedTabSelected -> {
                setState { copy(savedTab = intent.tab) }
                if (intent.tab == SavedTab.CASTINGS && !savedCastingsLoaded) {
                    savedCastingsLoaded = true
                    viewModelScope.launch {
                        savedCastingsPaginator.loadInitial()
                    }
                }
            }
            SettingsViewIntent.OnBlockedUsersClicked -> {
                logOptionTapped("blocked_users")
                setState { copy(isBlockedUsersSheetVisible = true) }
                viewModelScope.launch {
                    blockedUsersPaginator.loadInitial()
                }
            }
            SettingsViewIntent.OnCloseBlockedUsersSheet -> {
                setState { copy(isBlockedUsersSheetVisible = false) }
            }
            is SettingsViewIntent.OnUnblockUser -> unblockUser(intent.userId)
            SettingsViewIntent.OnNotificationsClicked -> {
                logOptionTapped("notifications")
                sendEffect(SettingsViewEffect.NavigateToNotifications)
            }
            SettingsViewIntent.OnPrivacyClicked -> {
                logOptionTapped("privacy")
                sendEffect(SettingsViewEffect.NavigateToPrivacy)
            }
            SettingsViewIntent.OnDataStorageClicked -> {
                logOptionTapped("data_storage")
                sendEffect(SettingsViewEffect.NavigateToDataStorage)
            }
            SettingsViewIntent.OnAppearanceClicked -> {
                logOptionTapped("appearance")
                sendEffect(SettingsViewEffect.NavigateToAppearance)
            }
            SettingsViewIntent.OnLanguageClicked -> {
                logOptionTapped("language")
                sendEffect(SettingsViewEffect.NavigateToLanguage)
            }
            SettingsViewIntent.OnRefresh -> loadUserData()
            SettingsViewIntent.OnLogoutClicked -> {
                logOptionTapped("logout")
                sendEffect(SettingsViewEffect.NavigateToLogout)
            }
            SettingsViewIntent.OnMeasuringSystemClicked -> {
                logOptionTapped("measuring_system")
                sendEffect(SettingsViewEffect.ShowMeasuringSystemDialog)
            }
            SettingsViewIntent.OnQrCodeClicked -> {
                logOptionTapped("qr_code")
                sendEffect(SettingsViewEffect.ShowQrCode)
            }
            is SettingsViewIntent.OnChangeMeasuringSystem -> {
                val newSystem = intent.system
                DivoAnalytics.logEvent(AnalyticsEvent.MeasurementSystemChanged(newSystem))
                DivoSettings.measuringSystem = newSystem
                setState { copy(measuringSystem = newSystem) }
                // Also update profile silently if needed
                viewModelScope.launch {
                    val userResult = DivoApi.userRepository.getCurrentUserInfo()
                    if (userResult is DivoResult.Success) {
                        val updatedUser = userResult.value.copy(measuringSystem = newSystem)
                        DivoApi.userRepository.updateProfile(updatedUser)
                    }
                }
            }
        }
    }

    private fun unblockUser(userId: Int) {
        viewModelScope.launch {
            val result = DivoApi.userRepository.unblockUser(userId)
            if (result is DivoResult.Success) {
                DivoAnalytics.logEvent(AnalyticsEvent.UserUnblocked(userId.toLong()))
                blockedUsersPaginator.loadInitial(clearItems = false)
            } else {
                sendEffect(SettingsViewEffect.ShowError(result.getErrorMessage()))
            }
        }
    }

    private fun loadUserData() {
        viewModelScope.launch {
            setState { copy(isLoading = userId == -1) }
            val result = DivoApi.userRepository.getCurrentUserInfo()

            if (result is DivoResult.Success) {
                val tgUser = UserConfig.getInstance(UserConfig.selectedAccount).currentUser
                val displayUserName = if (!tgUser?.username.isNullOrEmpty()) "@${tgUser.username}" else ""
                setState {
                    copy(
                        userId = result.value.id,
                        userName = displayUserName,
                        avatarUrl = result.value.avatarUrl,
                        phoneNumber = result.value.phone,
                        isModel = result.value.role.isModel(),
                        measuringSystem = DivoSettings.measuringSystem,
                        isLoading = false
                    )
                }
            } else {
                setState { copy(isLoading = false) }
                sendEffect(SettingsViewEffect.ShowError(result.getErrorMessage()))
            }
        }
    }
}