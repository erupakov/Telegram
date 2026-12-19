package org.telegram.divo.screen.profile

import org.telegram.divo.common.compose.popBackStackOrElse
import org.telegram.divo.common.featureflags.DivoFeatureFlags
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import org.telegram.divo.screen.edit_my_profile.EditMyProfileScreen
import org.telegram.divo.screen.event_create.CreateEventScreen
import org.telegram.divo.screen.event_create.CreateEventViewModel
import org.telegram.divo.screen.event_create.components.EventPreviewScreen
import org.telegram.divo.screen.event_details.EventDetailsNavGraph
import org.telegram.divo.screen.face_search.FaceSearchScreen
import org.telegram.divo.screen.gallery.GallerySource
import org.telegram.divo.screen.gallery.GalleryViewerScreen
import org.telegram.divo.screen.profile.components.AppearanceScreen
import org.telegram.divo.screen.profile_social_links.ProfileSocialLinksScreen
import org.telegram.divo.screen.search_agency.SearchAgencyScreen
import org.telegram.divo.screen.similar_profiles.SimilarProfilesScreen
import org.telegram.divo.screen.work_create_edit.CreateWorkHistoryScreen
import org.telegram.divo.screen.work_history.WorkHistoryScreen
import org.telegram.divo.screen.your_parameters.YourParametersScreen

object ParamsHolder {
    var params: PhysicalParams? = null
}

sealed class ProfileRoute(val route: String) {
    data object YourParameters : ProfileRoute("profile_your_parameters")
    data object EditLinks : ProfileRoute("profile_edit_links")
    data object Appearance : ProfileRoute("profile_appearance")
    data object CreateEvent : ProfileRoute("create_event?eventId={eventId}") {
        const val BASE_ROUTE = "create_event"
        fun createRoute(eventId: Int? = null): String =
            if (eventId != null) "$BASE_ROUTE?eventId=$eventId" else BASE_ROUTE
    }
    data object CreateWorkHistory : ProfileRoute("create_work_history?id={id}") {
        fun create(id: Int? = null) = if (id != null) "create_work_history?id=$id" else "create_work_history?id=-1"
    }
    data object WorkHistory : ProfileRoute("profile_work_history/{userId}") {
        fun create(userId: Int) = "profile_work_history/$userId"
    }

    data object Profile : ProfileRoute("profile/{userId}") {
        fun createRoute(userId: Int) = "profile/$userId"
    }

    data object Event : ProfileRoute("event/{eventId}") {
        fun createRoute(eventId: Int) = "event/$eventId"
    }

    data object ApplyConfirmation : ProfileRoute("apply_confirmation/{eventId}") {
        fun createRoute(eventId: Int) = "apply_confirmation/$eventId"
    }

    data object Edit : ProfileRoute("profile_edit?isModel={isModel}&initialPage={initialPage}") {

        fun createRoute(isModel: Boolean, initialPage: Int): String {
            return "profile_edit?isModel=$isModel&initialPage=$initialPage"
        }
    }

    data object Search : ProfileRoute("search_agency")

    object Gallery : ProfileRoute("gallery/{sourceType}/{userId}/{initialIndex}") {
        const val ROUTE = "gallery/{sourceType}/{userId}/{initialIndex}"

        fun portfolio(userId: Int, initialIndex: Int) =
            "gallery/portfolio/$userId/$initialIndex"

        fun video(userId: Int, initialIndex: Int) =
            "gallery/video/$userId/$initialIndex"
    }

    data object SimilarProfiles : ProfileRoute("similar_profiles/{uri}?fx={fx}&fy={fy}&filters={filters}&results={results}") {
        fun createRoute(
            uri: String,
            fx: Float? = null,
            fy: Float? = null,
            filtersJson: String? = null,
            resultsJson: String? = null
        ): String {
            val base = "similar_profiles/${Uri.encode(uri)}"
            val query = buildList {
                if (fx != null && fy != null) {
                    add("fx=$fx")
                    add("fy=$fy")
                }
                if (!filtersJson.isNullOrBlank()) {
                    add("filters=${Uri.encode(filtersJson)}")
                }
                if (!resultsJson.isNullOrBlank()) {
                    add("results=${Uri.encode(resultsJson)}")
                }
            }
            return if (query.isEmpty()) base else "$base?${query.joinToString("&")}"
        }
    }

    data object FaceSearch : ProfileRoute("face_search/{uri}?profileId={profileId}") {
        fun createRoute(uri: String, profileId: Int? = null): String {
            val encodedUri = Uri.encode(uri)
            return if (profileId != null) "face_search/$encodedUri?profileId=$profileId" else "face_search/$encodedUri"
        }
    }
    data object EventPreview : ProfileRoute("event_preview")
}

@Composable
fun ProfileNavGraph(
    userId: Int,
    isOwnProfile: Boolean = false,
    hasBottomBar: Boolean = false,
    showRootBackButton: Boolean = true,
    onNavControllerReady: (NavController) -> Unit = {},
    onNavigateToChat: (tgId: Long, tgHash: Long?, tgUsername: String?) -> Unit = { _, _, _ -> },
    onNavigateToCreateChannel: () -> Unit = {},
    onNavigateBack: () -> Unit = {},
    onNavigateToModels: () -> Unit = { onNavigateBack() }
) {
    val nav = rememberNavController()

    LaunchedEffect(nav) { onNavControllerReady(nav) }

    NavHost(
        navController = nav,
        startDestination = ProfileRoute.Profile.createRoute(userId)
    ) {
        composable(
            route = ProfileRoute.Profile.route,
            arguments = listOf(navArgument("userId") { type = NavType.IntType })
        ) { backStackEntry ->
            val currentUserId = backStackEntry.arguments
                ?.getInt("userId", -1)
                ?.takeIf { it != -1 }
                ?: userId

            val currentIsOwnProfile = isOwnProfile && (currentUserId == userId)

            val needsRefresh = backStackEntry.savedStateHandle.get<Boolean>("needsRefresh") == true
            if (needsRefresh) {
                backStackEntry.savedStateHandle.remove<Boolean>("needsRefresh")
            }

            val profileViewModel: ProfileViewModel = viewModel(
                key = "profile_$currentUserId",
                factory = ProfileViewModel.factory(currentUserId, currentIsOwnProfile)
            )

            LaunchedEffect(needsRefresh) {
                if (needsRefresh) {
                    profileViewModel.setIntent(ProfileIntent.OnLoad)
                }
            }

            val bottomBarPadding = if (nav.previousBackStackEntry == null && currentIsOwnProfile && hasBottomBar) 74.dp else 0.dp

            ProfileScreen(
                viewModel = profileViewModel,
                userId = currentUserId,
                isOwnProfile = currentIsOwnProfile,
                bottomBarPadding = bottomBarPadding,
                showBackButton = if (nav.previousBackStackEntry == null) showRootBackButton else true,
                onEditClicked = { isModel, initialPage ->
                    nav.navigate(ProfileRoute.Edit.createRoute(isModel, initialPage)) },
                onEditLinksClicked = { nav.navigate(ProfileRoute.EditLinks.route) },
                onNavigateBack = { nav.popBackStackOrElse(onNavigateBack) },
                showWorkHistory = { nav.navigate(ProfileRoute.WorkHistory.create(it)) },
                onGalleryClicked = { index, isVideo ->
                    if (isVideo) {
                        nav.navigate(ProfileRoute.Gallery.video(currentUserId, index))
                    } else {
                        nav.navigate(ProfileRoute.Gallery.portfolio(currentUserId, index))
                    }
                },
                onProfileClicked = { anotherUserId ->
                    nav.navigate(ProfileRoute.Profile.createRoute(anotherUserId))
                },
                onEventClicked = {
                    nav.navigate(ProfileRoute.Event.createRoute(it))
                },
                onEventCreateClicked = {
                    nav.navigate(ProfileRoute.CreateEvent.route)
                },
                onFindSimilarProfiles = { uri, profileId ->
                    if (DivoFeatureFlags.isEnabled(DivoFeatureFlags.FACE_RECOGNITION)) {
                        nav.navigate(ProfileRoute.FaceSearch.createRoute(uri, profileId))
                    }
                },
                onNavigateToApplyConfirmation = {
                    nav.navigate(ProfileRoute.ApplyConfirmation.createRoute(it))
                },
                onNavigateToAppearances = {
                    ParamsHolder.params = it
                    nav.navigate(ProfileRoute.Appearance.route)
                },
                onNavigateToChat = onNavigateToChat,
                onNavigateToCreateChannel = onNavigateToCreateChannel
            )
        }

        composable(
            route = ProfileRoute.Edit.route,
            arguments = listOf(
                navArgument("isModel") { type = NavType.BoolType },
                navArgument("initialPage") { type = NavType.IntType }
            )
        ) {
            val isModel = it.arguments?.getBoolean("isModel") ?: false
            val initialPage = it.arguments?.getInt("initialPage") ?: 0

            EditMyProfileScreen(
                isModel = isModel,
                initialPage = initialPage,
                onCreateWorkHistoryClicked = { nav.navigate(ProfileRoute.CreateWorkHistory.create(it)) },
                onCloseScreen = { nav.popBackStackOrElse(onNavigateBack) }
            )
        }

        composable(ProfileRoute.EditLinks.route) {
            ProfileSocialLinksScreen(
                onCloseScreen = { nav.popBackStackOrElse(onNavigateBack) }
            )
        }

        composable(
            route = ProfileRoute.WorkHistory.route,
            arguments = listOf(navArgument("userId") { type = NavType.IntType })
        ) { backStackEntry ->
            val workUserId = backStackEntry.arguments?.getInt("userId") ?: userId

            WorkHistoryScreen(
                userId = workUserId,
                isOwnProfile = isOwnProfile,
                onCreateClicked = { id ->
                    nav.navigate(ProfileRoute.CreateWorkHistory.create(id))
                },
                onBack = { nav.popBackStackOrElse(onNavigateBack) }
            )
        }

        composable(
            route = ProfileRoute.CreateWorkHistory.route,
            arguments = listOf(navArgument("id") { type = NavType.IntType; defaultValue = -1 })
        ) { backStackEntry ->
            val editId = backStackEntry.arguments?.getInt("id")?.takeIf { it != -1 }

            CreateWorkHistoryScreen(
                editId = editId,
                onNavigateToSearch = { nav.navigate(ProfileRoute.Search.route) },
                onBack = { nav.popBackStackOrElse(onNavigateBack) }
            )
        }

        composable(
            route = ProfileRoute.Gallery.ROUTE,
            arguments = listOf(
                navArgument("sourceType") { type = NavType.StringType },
                navArgument("userId") { type = NavType.IntType },
                navArgument("initialIndex") { type = NavType.IntType },
            )
        ) { backStackEntry ->
            val sourceType = backStackEntry.arguments?.getString("sourceType") ?: return@composable
            val sourceUserId = backStackEntry.arguments?.getInt("userId") ?: return@composable
            val initialIndex = backStackEntry.arguments?.getInt("initialIndex") ?: 0

            val source = when (sourceType) {
                "portfolio" -> GallerySource.Portfolio(sourceUserId, initialIndex, "profile")
                "video" -> GallerySource.Video(sourceUserId, initialIndex, "profile")
                else -> return@composable
            }

            GalleryViewerScreen(
                source = source,
                isOwnProfile = isOwnProfile,
                onBack = { nav.popBackStackOrElse(onNavigateBack) },
            )
        }

        composable(
            route = ProfileRoute.Search.route,
        ) {
            SearchAgencyScreen(
                onBack = { nav.popBackStackOrElse(onNavigateBack) }
            )
        }

        composable(ProfileRoute.YourParameters.route) {
            YourParametersScreen(
                showTitle = false,
                showTopBar = true,
                onBack = { nav.popBackStackOrElse(onNavigateBack) }
            )
        }
        composable(
            route = ProfileRoute.Event.route,
            arguments = listOf(navArgument("eventId") { type = NavType.IntType; defaultValue = -1 })
        ) { backStackEntry ->
            val eventId = backStackEntry.arguments?.getInt("eventId")?.takeIf { it != -1 } ?: -1

            EventDetailsNavGraph(
                eventId = eventId,
                isOwnProfile = isOwnProfile,
                screenName = "Profile",
                onNavigateToEditEvent = { nav.navigate(ProfileRoute.CreateEvent.createRoute(it)) },
                onNavigateToOrganizerProfile = { nav.navigate(ProfileRoute.Profile.createRoute(it)) },
                onEventDeleted = {
                    nav.previousBackStackEntry?.savedStateHandle?.set("needsRefresh", true)
                    nav.popBackStackOrElse(onNavigateBack)
                },
                onNavigateBack = { nav.popBackStackOrElse(onNavigateBack) }
            )
        }
        composable(
            route = ProfileRoute.SimilarProfiles.route,
            arguments = listOf(
                navArgument("uri") { type = NavType.StringType },
                navArgument("fx") { type = NavType.StringType; nullable = true },
                navArgument("fy") { type = NavType.StringType; nullable = true },
                navArgument("filters") { type = NavType.StringType; nullable = true },
                navArgument("results") { type = NavType.StringType; nullable = true }
            )
        ) { backStackEntry ->
            val uri = Uri.decode(backStackEntry.arguments?.getString("uri")).orEmpty()
            val fx = backStackEntry.arguments?.getString("fx")?.toFloatOrNull()
            val fy = backStackEntry.arguments?.getString("fy")?.toFloatOrNull()
            val filtersJson = backStackEntry.arguments?.getString("filters")?.let { Uri.decode(it) }
            val resultsJson = backStackEntry.arguments?.getString("results")?.let { Uri.decode(it) }

            SimilarProfilesScreen(
                url = uri,
                initialFiltersJson = filtersJson,
                resultsJson = resultsJson,
                fx = fx,
                fy = fy,
                onProfileClicked = { nav.navigate(ProfileRoute.Profile.createRoute(it)) },
                onBack = { nav.popBackStackOrElse() },
                onClose = { onNavigateToModels() }
            )
        }
        composable(
            route = ProfileRoute.FaceSearch.route,
            arguments = listOf(
                navArgument("uri") { type = NavType.StringType },
                navArgument("profileId") { type = NavType.IntType; defaultValue = -1 }
            )
        ) {
            val uri = Uri.decode(it.arguments?.getString("uri")).orEmpty()
            val profileId = it.arguments?.getInt("profileId")?.takeIf { id -> id != -1 }
            FaceSearchScreen(
                uri = uri,
                profileId = profileId,
                onNavigateSimilarProfiles = { url, fx, fy, resultsJson ->
                    nav.navigate(ProfileRoute.SimilarProfiles.createRoute(url, fx, fy, resultsJson = resultsJson)) {
                        popUpTo(ProfileRoute.FaceSearch.route) { inclusive = true }
                    }
                },
                onNavigateToSearch = {  },
                onBack = { nav.popBackStackOrElse() }
            )
        }
        composable(
            route = ProfileRoute.Appearance.route
        ) {
            DisposableEffect(Unit) {
                onDispose {
                    ParamsHolder.params = null
                }
            }

            AppearanceScreen(
                params = ParamsHolder.params,
                onBack = { nav.popBackStackOrElse(onNavigateBack) }
            )
        }
        composable(
            route = ProfileRoute.CreateEvent.route,
            arguments = listOf(navArgument("eventId") {
                type = NavType.IntType
                defaultValue = -1
            })
        ) { backStackEntry ->
            val editingEventId = backStackEntry.arguments?.getInt("eventId")?.takeIf { it > 0 }
            CreateEventScreen(
                editingEventId = editingEventId,
                onPreviewClicked = {
                    nav.navigate(ProfileRoute.EventPreview.route)
                },
                onBack = { nav.popBackStackOrElse() },
                onEventPublished = {
                    nav.popBackStack(ProfileRoute.Profile.route, inclusive = false)
                }
            )
        }
        composable(
            route = ProfileRoute.EventPreview.route
        ) {
            val createEventEntry = remember(it) {
                nav.getBackStackEntry(ProfileRoute.CreateEvent.BASE_ROUTE)
            }
            val sharedViewModel: CreateEventViewModel = viewModel(createEventEntry)
            EventPreviewScreen(
                viewModel = sharedViewModel,
                onPublish = {
                    nav.popBackStack(ProfileRoute.Profile.route, inclusive = false)
                },
                onBack = { nav.popBackStackOrElse() }
            )
        }
        composable(
            route = ProfileRoute.ApplyConfirmation.route,
            arguments = listOf(navArgument("eventId") { type = NavType.IntType })
        ) { backStackEntry ->
            val eventId = backStackEntry.arguments?.getInt("eventId") ?: return@composable
            org.telegram.divo.screen.apply_confirmation.ApplyConfirmationScreen(
                eventId = eventId,
                onSuccessDismiss = { nav.popBackStackOrElse() },
                onBack = { nav.popBackStackOrElse() }
            )
        }
    }
}