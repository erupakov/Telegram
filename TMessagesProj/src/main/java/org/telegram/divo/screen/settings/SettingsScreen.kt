package org.telegram.divo.screen.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import org.telegram.divo.common.controllers.AppSnackbarHost
import org.telegram.divo.common.controllers.AppSnackbarHostState
import org.telegram.divo.common.DivoSettings
import org.telegram.divo.common.controllers.SnackbarEvent.ErrorWithRetry
import org.telegram.divo.components.media.LottieProgressIndicator
import org.telegram.divo.screen.settings.components.ContainerItems
import org.telegram.divo.screen.settings.components.MeasuringSystemDialog
import org.telegram.divo.screen.settings.components.ProfileRow
import org.telegram.divo.screen.settings.components.QrCodeBottomSheet
import org.telegram.divo.screen.settings.components.SavedItemsBottomSheet
import org.telegram.divo.screen.settings.components.SavedProfilesBottomSheet
import org.telegram.divo.screen.settings.components.SettingsItemRow
import org.telegram.divo.screen.settings.components.SettingsTopBar
import org.telegram.divo.style.AppTheme
import org.telegram.messenger.R

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    navigateToFillParameters: () -> Unit = {},
    navigateToProfile: (Int) -> Unit = {},
    navigateToEvent: (Int) -> Unit = {},
    navigateToSavedMessages: () -> Unit = {},
    navigateToNotifications: () -> Unit = {},
    navigateToPrivacy: () -> Unit = {},
    navigateToDataStorage: () -> Unit = {},
    navigateToAppearance: () -> Unit = {},
    navigateToSetUsername: () -> Unit = {},
    navigateToLanguage: () -> Unit = {},
    navigateToLogout: () -> Unit = {}
) {
    val state by viewModel.state.collectAsState()
    val snackbarState = remember { AppSnackbarHostState() }
    val context = LocalContext.current

    val dividerColor = Color(0x1A000000)
    val scrollState = rememberScrollState()

    var showMeasuringSystemDialog by remember { mutableStateOf(false) }
    var showQrBottomSheet by remember { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        viewModel.setIntent(SettingsViewIntent.OnRefresh)
        onPauseOrDispose { }
    }

    LaunchedEffect(viewModel.effect) {
        viewModel.effect.collect {
            when (it) {
                SettingsViewEffect.NavigateToAppearance -> {
                    navigateToAppearance()
                }

                SettingsViewEffect.NavigateToDataStorage -> {
                    navigateToDataStorage()
                }

                SettingsViewEffect.NavigateToLanguage -> {
                    navigateToLanguage()
                }

                SettingsViewEffect.NavigateToEditProfile -> {
                    navigateToProfile(state.userId)
                }

                SettingsViewEffect.NavigateToFillParameters -> {
                    navigateToFillParameters()
                }

                SettingsViewEffect.NavigateToNotifications -> {
                    navigateToNotifications()
                }

                SettingsViewEffect.NavigateToPrivacy -> {
                    navigateToPrivacy()
                }

                is SettingsViewEffect.NavigateToProfile -> navigateToProfile(it.userId ?: state.userId)
                SettingsViewEffect.NavigateToPromo -> {
                    // TODO: Implement promo screen
                }
                SettingsViewEffect.NavigateToSetUsername -> navigateToSetUsername()

                is SettingsViewEffect.ShowError -> {
                    snackbarState.show(
                        ErrorWithRetry(
                            message = it.message,
                            actionLabel = context.getString(R.string.RetryLabel),
                            onRetry = { viewModel.setIntent(SettingsViewIntent.OnRefresh) }
                        )
                    )
                }

                SettingsViewEffect.NavigateToLogout -> navigateToLogout()
                SettingsViewEffect.ShowMeasuringSystemDialog -> showMeasuringSystemDialog = true
                SettingsViewEffect.ShowQrCode -> showQrBottomSheet = true
            }
        }
    }

    if (showMeasuringSystemDialog) {
        MeasuringSystemDialog(
            currentSystem = state.measuringSystem,
            onApply = { newSystem ->
                showMeasuringSystemDialog = false
                viewModel.setIntent(SettingsViewIntent.OnChangeMeasuringSystem(newSystem))
            },
            onDismiss = { showMeasuringSystemDialog = false }
        )
    }

    if (showQrBottomSheet) {
        QrCodeBottomSheet(
            userId = state.userId,
            message = "${state.userName} - ${state.role}",
            onDismiss = { showQrBottomSheet = false }
        )
    }

    if (state.isSavedProfilesSheetVisible) {
        SavedItemsBottomSheet(
            profilesPaginator = viewModel.savedProfilesPaginator,
            castingsPaginator = viewModel.savedCastingsPaginator,
            selectedTab = state.savedTab,
            isModel = state.isModel,
            onTabSelected = { viewModel.setIntent(SettingsViewIntent.OnSavedTabSelected(it)) },
            onDismiss = { viewModel.setIntent(SettingsViewIntent.OnCloseSavedProfilesSheet) },
            onProfileClick = { userId -> navigateToProfile(userId) },
            onEventClick = { eventId -> navigateToEvent(eventId) },
        )
    }

    if (state.isBlockedUsersSheetVisible) {
        SavedProfilesBottomSheet(
            paginator = viewModel.blockedUsersPaginator,
            title = stringResource(R.string.DivoBlockedUsers),
            emptyText = stringResource(R.string.DivoBlockedUsersEmpty),
            actionLabel = stringResource(R.string.DivoUnblock),
            onAction = { userId -> viewModel.setIntent(SettingsViewIntent.OnUnblockUser(userId)) },
            onDismiss = { viewModel.setIntent(SettingsViewIntent.OnCloseBlockedUsersSheet) },
            onProfileClick = { userId -> navigateToProfile(userId) }
        )
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize(),
        containerColor = AppTheme.colors.backgroundLight,
        topBar = {
            SettingsTopBar(
                onAction = { viewModel.setIntent(SettingsViewIntent.OnEditProfileClicked) },
                onQrCode = { viewModel.setIntent(SettingsViewIntent.OnQrCodeClicked) }
            )
        },
        snackbarHost = {
            AppSnackbarHost(
                state = snackbarState,
                bottomPadding = 74.dp
            )
        }
    ) { padding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                LottieProgressIndicator(Modifier.size(32.dp))
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(scrollState)
            ) {
                Spacer(Modifier.height(24.dp))

                ProfileRow(
                    name = state.userName,
                    avatar = state.avatarUrl,
                    phone = state.phoneNumber
                )

                Spacer(Modifier.height(24.dp))

                ContainerItems {
                    SettingsItemRow(
                        item = SettingsItem(
                            title = stringResource(R.string.SetUsernameLabel),
                            iconResId = R.drawable.ic_divo_settings_username,
                            intent = SettingsViewIntent.OnSetUsernameClicked
                        ),
                        viewModel = viewModel
                    )
                    if (state.isModel) {
                        HorizontalDivider(modifier = Modifier.padding(start = 39.dp), color = dividerColor)
                        SettingsItemRow(
                            item = SettingsItem(
                                title = stringResource(R.string.FillYourParametersLabel),
                                iconResId = R.drawable.ic_divo_settings_parameters,
                                intent = SettingsViewIntent.OnFillParametersClicked
                            ),
                            viewModel = viewModel
                        )
                    }
                }

//                Spacer(Modifier.height(16.dp))
//
//                PromoCard(
//                    headline = stringResource(R.string.PromoCardHeadline),
//                    body = stringResource(R.string.PromoCardBody),
//                    buttonText = stringResource(R.string.PromoCardBtn),
//                    onClick = { viewModel.setIntent(SettingsViewIntent.OnPromoClicked) }
//                )

                Spacer(Modifier.height(16.dp))


                ContainerItems {
                    SettingsItemRow(
                        item = SettingsItem(
                            title = stringResource(R.string.SavedProfilesLabel),
                            iconResId = R.drawable.ic_divo_saved_message_icon,
                            intent = SettingsViewIntent.OnSavedProfilesClicked
                        ),
                        viewModel = viewModel
                    )
                }

                Spacer(Modifier.height(16.dp))

                ContainerItems {
                    SettingsItemRow(
                        item = SettingsItem(
                            title = stringResource(R.string.NotificationsAndSoundsLabel),
                            iconResId = R.drawable.ic_divo_settings_notification,
                            intent = SettingsViewIntent.OnNotificationsClicked
                        ),
                        viewModel = viewModel
                    )
                    HorizontalDivider(modifier = Modifier.padding(start = 39.dp), color = dividerColor)
                    SettingsItemRow(
                        item = SettingsItem(
                            title = stringResource(R.string.PrivacyAndSecurityLabel),
                            iconResId = R.drawable.ic_divo_settings_privacy_and_security,
                            intent = SettingsViewIntent.OnPrivacyClicked
                        ),
                        viewModel = viewModel
                    )
                    HorizontalDivider(modifier = Modifier.padding(start = 39.dp), color = dividerColor)
                    SettingsItemRow(
                        item = SettingsItem(
                            title = stringResource(R.string.DivoBlockedUsers),
                            iconResId = R.drawable.ic_divo_block,
                            intent = SettingsViewIntent.OnBlockedUsersClicked
                        ),
                        viewModel = viewModel
                    )
                    HorizontalDivider(modifier = Modifier.padding(start = 39.dp), color = dividerColor)
                    SettingsItemRow(
                        item = SettingsItem(
                            title = stringResource(R.string.DataAndStorageLabel),
                            iconResId = R.drawable.ic_divo_settings_data_and_storage,
                            intent = SettingsViewIntent.OnDataStorageClicked
                        ),
                        viewModel = viewModel
                    )
                    HorizontalDivider(modifier = Modifier.padding(start = 39.dp), color = dividerColor)
                    SettingsItemRow(
                        item = SettingsItem(
                            title = stringResource(R.string.Language),
                            iconResId = R.drawable.msg_language,
                            intent = SettingsViewIntent.OnLanguageClicked
                        ),
                        viewModel = viewModel
                    )
                    HorizontalDivider(modifier = Modifier.padding(start = 39.dp), color = dividerColor)
                    SettingsItemRow(
                        item = SettingsItem(
                            title = stringResource(R.string.MeasuringSystemLabel),
                            iconResId = R.drawable.ic_divo_filter,
                            intent = SettingsViewIntent.OnMeasuringSystemClicked
                        ),
                        value = if (state.measuringSystem == DivoSettings.SYSTEM_METRIC) stringResource(R.string.MeasuringSystemMetric) else stringResource(R.string.MeasuringSystemImperial),
                        viewModel = viewModel,
                    )
//                    HorizontalDivider(modifier = Modifier.padding(start = 39.dp), color = dividerColor)
//                    SettingsItemRow(
//                        item = SettingsItem(
//                            title = stringResource(R.string.AppearanceLabel),
//                            iconResId = R.drawable.ic_divo_apperance,
//                            intent = SettingsViewIntent.OnAppearanceClicked
//                        ),
//                        viewModel = viewModel
//                    )
                }

                Spacer(Modifier.height(16.dp))

                ContainerItems {
                    SettingsItemRow(
                        item = SettingsItem(
                            title = stringResource(R.string.LogOutLabel),
                            iconResId = R.drawable.ic_divo_logout,
                            intent = SettingsViewIntent.OnLogoutClicked
                        ),
                        viewModel = viewModel
                    )
                }

                Spacer(Modifier.height(16.dp))
                AppVersionText()
                Spacer(Modifier.height(76.dp))
            }
        }
    }
}

/** "Divo 2.0.0 (build 133)" — the CI build number testers quote in bug reports; tap to copy. */
@Composable
private fun AppVersionText() {
    val buildNumber = org.telegram.messenger.BuildConfig.DIVO_BUILD_NUMBER
    val versionName = org.telegram.messenger.BuildVars.BUILD_VERSION_STRING
    val text = if (buildNumber > 0) {
        stringResource(R.string.DivoAppVersionBuild, versionName, buildNumber)
    } else {
        stringResource(R.string.DivoAppVersion, versionName)
    }
    androidx.compose.material3.Text(
        text = text,
        style = AppTheme.typography.helveticaNeueRegular,
        fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp),
        color = AppTheme.colors.textPrimary.copy(alpha = 0.5f),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                org.telegram.messenger.AndroidUtilities.addToClipboard(text)
            }
            .padding(vertical = 8.dp)
    )
}

@Preview
@Composable
fun SettingsScreenPreview() {
    SettingsScreen()
}