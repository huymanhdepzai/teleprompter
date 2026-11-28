package com.teleppapp.teleprompter.ui.nav

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.core.util.Consumer
import androidx.compose.runtime.remember
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.navDeepLink
import com.teleppapp.teleprompter.BuildConfig
import com.teleppapp.teleprompter.ui.ai.AiCreateScreen
import com.teleppapp.teleprompter.ui.ai.AiViewModel
import com.teleppapp.teleprompter.ui.editor.EditorScreen
import com.teleppapp.teleprompter.ui.main.MainScreen
import com.teleppapp.teleprompter.ui.onboarding.OnboardingScreen
import com.teleppapp.teleprompter.ui.onboarding.OnboardingViewModel
import com.teleppapp.teleprompter.ui.onboarding.SetupLoadingScreen
import com.teleppapp.teleprompter.ui.onboarding.SurveyScreen
import com.teleppapp.teleprompter.ui.overlaysetup.OverlaySetupScreen
import com.teleppapp.teleprompter.ui.permission.PermissionScreen
import com.teleppapp.teleprompter.ui.settings.SettingsScreen
import com.teleppapp.teleprompter.ui.webpair.WebPairScreen

object Routes {
    const val ONBOARDING_GRAPH = "onboarding_graph"
    const val ONBOARDING = "onboarding"          // S01
    const val SURVEY = "survey"                  // S02
    const val SETUP = "setup"                    // S03
    const val MAIN = "main"                      // S07 (+ S08 bottom sheet)
    const val SETTINGS = "settings"              // S09
    const val AI_GRAPH = "ai"
    const val AI_CREATE = "ai/create"            // S10
    const val EDITOR = "editor/{id}"             // S12 (+ S13 bottom sheet)
    const val OVERLAY_SETUP = "overlay-setup?scriptId={scriptId}" // S14
    const val PERMISSION = "permission?scriptId={scriptId}"       // S17
    const val WEB_PAIR = "web-pair?sid={sid}&scan={scan}"    // S18 (sid: từ App Link https://<host>/p/<sid>)
    const val WEB_PAIR_PLAIN = "web-pair"
    const val WEB_PAIR_SCAN = "web-pair?scan=true"         // nút quét QR ở trang chủ: mở trình quét ngay

    fun editor(id: String) = "editor/$id"
    fun overlaySetup(scriptId: String?) = if (scriptId == null) "overlay-setup" else "overlay-setup?scriptId=$scriptId"
    fun permission(scriptId: String?) = if (scriptId == null) "permission" else "permission?scriptId=$scriptId"
}

@Composable
fun TeleNavHost(startOnboarding: Boolean) {
    val nav = rememberNavController()
    // Chỉ quyết định màn bắt đầu một lần; sau onboarding cờ đổi nhưng đồ thị giữ nguyên.
    val start = remember { if (startOnboarding) Routes.ONBOARDING_GRAPH else Routes.MAIN }

    // App Link tới khi app đang mở (launchMode singleTask → onNewIntent).
    val activity = LocalActivity.current as? ComponentActivity
    DisposableEffect(activity, nav) {
        val listener = Consumer<Intent> { intent -> nav.handleDeepLink(intent) }
        activity?.addOnNewIntentListener(listener)
        onDispose { activity?.removeOnNewIntentListener(listener) }
    }

    NavHost(
        navController = nav,
        startDestination = start,
        enterTransition = { slideInHorizontally { it / 6 } + fadeIn() },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = { slideOutHorizontally { it / 6 } + fadeOut() },
    ) {
        navigation(startDestination = Routes.ONBOARDING, route = Routes.ONBOARDING_GRAPH) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(onContinue = { nav.navigate(Routes.SURVEY) })
            }
            composable(Routes.SURVEY) { entry ->
                val parent = remember(entry) { nav.getBackStackEntry(Routes.ONBOARDING_GRAPH) }
                val vm: OnboardingViewModel = hiltViewModel(parent)
                SurveyScreen(vm, onBackToWelcome = { nav.popBackStack() }, onDone = { nav.navigate(Routes.SETUP) })
            }
            composable(Routes.SETUP) { entry ->
                val parent = remember(entry) { nav.getBackStackEntry(Routes.ONBOARDING_GRAPH) }
                val vm: OnboardingViewModel = hiltViewModel(parent)
                SetupLoadingScreen(vm, onEnter = {
                    nav.navigate(Routes.MAIN) { popUpTo(Routes.ONBOARDING_GRAPH) { inclusive = true } }
                })
            }
        }

        composable(Routes.MAIN) {
            MainScreen(
                onOpenScript = { nav.navigate(Routes.editor(it)) },
                onSettings = { nav.navigate(Routes.SETTINGS) },
                onAiCreate = { nav.navigate(Routes.AI_GRAPH) },
                onWebPair = { nav.navigate(Routes.WEB_PAIR_PLAIN) },
                onScanQr = { nav.navigate(Routes.WEB_PAIR_SCAN) },
                onNeedPermission = { nav.navigate(Routes.permission(it)) },
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { nav.popBackStack() },
                onOverlayDefaults = { nav.navigate(Routes.overlaySetup(null)) },
                onOverlayPermission = { nav.navigate(Routes.permission(null)) },
            )
        }

        navigation(startDestination = Routes.AI_CREATE, route = Routes.AI_GRAPH) {
            composable(Routes.AI_CREATE) { entry ->
                val vm = aiViewModel(nav, entry)
                // AI viết xong: kịch bản đã lưu, mở thẳng S12 Soạn kịch bản (quay lại thì về trang chủ).
                AiCreateScreen(vm, onBack = { nav.popBackStack() }, onResult = { id ->
                    nav.navigate(Routes.editor(id)) { popUpTo(Routes.AI_GRAPH) { inclusive = true } }
                })
            }
        }

        composable(Routes.EDITOR, arguments = listOf(navArgument("id") { type = NavType.StringType })) {
            EditorScreen(
                onBack = { nav.popBackStack() },
                onOverlaySetup = { id -> nav.navigate(Routes.overlaySetup(id)) },
                onNeedPermission = { id -> nav.navigate(Routes.permission(id)) },
            )
        }

        composable(
            Routes.OVERLAY_SETUP,
            arguments = listOf(navArgument("scriptId") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) {
            OverlaySetupScreen(
                onBack = { nav.popBackStack() },
                onNeedPermission = { id -> nav.navigate(Routes.permission(id)) },
                onPlayed = { nav.popBackStack() },
            )
        }

        composable(
            Routes.PERMISSION,
            arguments = listOf(navArgument("scriptId") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) {
            PermissionScreen(onLater = { nav.popBackStack() }, onDone = { nav.popBackStack() })
        }

        composable(
            Routes.WEB_PAIR,
            arguments = listOf(
                navArgument("sid") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("scan") { type = NavType.BoolType; defaultValue = false },
            ),
            deepLinks = listOf(navDeepLink { uriPattern = "https://${BuildConfig.WEB_HOST}/p/{sid}" }),
        ) { entry ->
            WebPairScreen(
                autoScan = entry.arguments?.getBoolean("scan") == true,
                onBack = { nav.popBackStack() },
                onUseScript = { id -> nav.navigate(Routes.editor(id)) { popUpTo(Routes.WEB_PAIR) { inclusive = true } } },
            )
        }
    }
}

@Composable
private fun aiViewModel(nav: NavHostController, entry: androidx.navigation.NavBackStackEntry): AiViewModel {
    val parent = remember(entry) { nav.getBackStackEntry(Routes.AI_GRAPH) }
    return hiltViewModel(parent)
}
