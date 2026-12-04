package com.bookmyturf.app

import com.bookmyturf.app.ui.theme.TextPrimary
import com.bookmyturf.app.ui.theme.PulsePurpleDark
import com.bookmyturf.app.ui.theme.PulsePurple
import com.bookmyturf.app.ui.theme.PulseLavender
import com.bookmyturf.app.ui.theme.Steel
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.Icons
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.bookmyturf.app.ui.*
import com.bookmyturf.app.ui.screens.*
import com.bookmyturf.app.ui.theme.BookMyTurfTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { BookMyTurfTheme { BookMyTurfRoot() } }
    }
}

object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val USER = "user"
    const val EXPLORE = "explore"
    const val TURF = "turf/{id}"
    const val TOURNAMENT = "tournament/{id}"
    const val SLOTS = "slots/{id}"
    const val SUMMARY = "summary"
    const val PAYMENT = "payment"
    const val CONFIRMATION = "confirmation"
    const val BOOKINGS = "bookings"
    const val FAVORITES = "favorites"
    const val PAYMENTS = "payments"
    const val NOTIFICATIONS = "notifications"
    const val PROFILE = "profile"
    const val ADMIN = "admin"
    fun turf(id: String) = "turf/$id"
    fun tournament(id: String) = "tournament/$id"
    fun slots(id: String) = "slots/$id"
}

private val mainTabs = listOf(Routes.USER, Routes.EXPLORE, Routes.BOOKINGS, Routes.PROFILE)
private fun tabDirection(from: String?, to: String?): Int {
    val fromIndex = mainTabs.indexOf(from)
    val toIndex = mainTabs.indexOf(to)
    return if (fromIndex >= 0 && toIndex >= 0 && toIndex < fromIndex) -1 else 1
}

@Composable
fun BookMyTurfRoot() {
    val context = LocalContext.current
    val app = context.applicationContext as BookMyTurfApplication
    val factory = remember(app) { AppViewModelFactory(app.repository) }
    val vm: AppViewModel = viewModel(factory = factory)
    LifecycleResumeEffect(vm) { vm.refresh(); onPauseOrDispose { } }
    val nav = rememberNavController()
    val currentRoute = nav.currentBackStackEntryAsState().value?.destination?.route
    val snackbar = remember { SnackbarHostState() }
    val message by vm.snackbar
    val sessionReady by vm.sessionReady
    val restoredRole by vm.authRole
    val bottomBarScrollState = rememberBottomBarScrollState()
    LaunchedEffect(currentRoute) {
        bottomBarScrollState.expand()
    }
    // A session can end without the logout button: disabled account or rejected refresh token.
    var wasSignedIn by remember { mutableStateOf(false) }
    LaunchedEffect(restoredRole) {
        if (restoredRole == null && wasSignedIn && nav.currentDestination?.route != Routes.LOGIN) nav.navigate(Routes.LOGIN) { popUpTo(0) }
        wasSignedIn = restoredRole != null
    }
    LaunchedEffect(message) {
        if (message != null) { snackbar.showSnackbar(message!!); vm.clearSnackbar() }
    }
    Scaffold(snackbarHost = { SnackbarHost(snackbar) { AppMessage(it.visuals.message) } }) { _ ->
        Box(
            Modifier
                .fillMaxSize()
                .nestedScroll(bottomBarScrollState.nestedScrollConnection)
        ) {
            NavHost(
                navController = nav,
                startDestination = Routes.SPLASH,
            enterTransition = {
                val from = initialState.destination.route
                val to = targetState.destination.route
                if (from in mainTabs && to in mainTabs) {
                    fadeIn(tween(180, easing = FastOutSlowInEasing))
                } else {
                    val direction = tabDirection(from, to)
                    fadeIn(tween(220)) + slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { direction * it / 5 }
                }
            },
            exitTransition = {
                val from = initialState.destination.route
                val to = targetState.destination.route
                if (from in mainTabs && to in mainTabs) {
                    fadeOut(tween(130, easing = FastOutSlowInEasing))
                } else {
                    val direction = tabDirection(from, to)
                    fadeOut(tween(190)) + slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { -direction * it / 8 }
                }
            },
            popEnterTransition = {
                val from = initialState.destination.route
                val to = targetState.destination.route
                if (from in mainTabs && to in mainTabs) {
                    fadeIn(tween(180, easing = FastOutSlowInEasing))
                } else {
                    val direction = tabDirection(from, to)
                    fadeIn(tween(220)) + slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { direction * it / 5 }
                }
            },
            popExitTransition = {
                val from = initialState.destination.route
                val to = targetState.destination.route
                if (from in mainTabs && to in mainTabs) {
                    fadeOut(tween(130, easing = FastOutSlowInEasing))
                } else {
                    val direction = tabDirection(from, to)
                    fadeOut(tween(190)) + slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { -direction * it / 8 }
                }
            }
            ) {
            composable(Routes.SPLASH) { SplashScreen(sessionReady) {
                val destination = when (restoredRole) {
                    AuthRole.ADMIN -> Routes.ADMIN
                    AuthRole.USER -> Routes.USER
                    null -> Routes.LOGIN
                }
                nav.navigate(destination) { popUpTo(Routes.SPLASH) { inclusive = true } }
            } }
            composable(Routes.ONBOARDING) { OnboardingScreen(onDone = { nav.navigate(Routes.LOGIN) { popUpTo(Routes.ONBOARDING) { inclusive = true } } }) }
            composable(Routes.LOGIN) { LoginScreen(vm, onUser = { nav.navigate(Routes.USER) { popUpTo(Routes.LOGIN) { inclusive = true } } }, onAdmin = { nav.navigate(Routes.ADMIN) { popUpTo(Routes.LOGIN) { inclusive = true } } }) }
            composable(Routes.REGISTER) { RegistrationScreen(vm, onBack = nav::popBackStack, onComplete = { nav.navigate(Routes.USER) { popUpTo(Routes.LOGIN) { inclusive = true } } }) }
            composable(Routes.USER) { UserHomeScreen(vm, nav) }
            composable(Routes.EXPLORE) { ExploreScreen(vm, nav) }
            composable(Routes.TURF, arguments = listOf(navArgument("id") { type = NavType.StringType })) { TurfDetailsScreen(vm, it.arguments?.getString("id").orEmpty(), nav) }
            composable(Routes.TOURNAMENT, arguments = listOf(navArgument("id") { type = NavType.StringType })) { TournamentDetailsScreen(vm, it.arguments?.getString("id").orEmpty(), nav) }
            composable(Routes.SLOTS, arguments = listOf(navArgument("id") { type = NavType.StringType })) { SlotBookingScreen(vm, it.arguments?.getString("id").orEmpty(), nav) }
            composable(Routes.SUMMARY) { BookingSummaryScreen(vm, nav) }
            composable(Routes.PAYMENT) { PaymentScreen(vm, nav) }
            composable(Routes.CONFIRMATION) { ConfirmationScreen(vm, nav) }
            composable(Routes.BOOKINGS) { MyBookingsScreen(vm, nav) }
            composable(Routes.FAVORITES) { FavoritesScreen(vm, nav) }
            composable(Routes.PAYMENTS) { PaymentHistoryScreen(vm, nav) }
            composable(Routes.NOTIFICATIONS) { NotificationsScreen(vm, nav) }
            composable(Routes.PROFILE) { ProfileScreen(vm, nav, onLogout = { vm.logout(); nav.navigate(Routes.LOGIN) { popUpTo(0) } }) }
            composable(Routes.ADMIN) { com.bookmyturf.app.ui.theme.AdminAppearance { AdminDashboardScreen(vm, nav, onLogout = { vm.logout(); nav.navigate(Routes.LOGIN) { popUpTo(0) } }) } }
            }
            if (currentRoute in mainTabs) {
                UserBottomBar(
                    current = currentRoute!!,
                    nav = nav,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    scrollState = bottomBarScrollState
                )
            }
        }
    }
}

/** The short message shown after an action, in the app's own colours. Sits above the bottom bar. */
@Composable
private fun AppMessage(text: String) {
    Surface(
        modifier = Modifier.navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 92.dp).fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Steel,
        border = BorderStroke(1.dp, PulseLavender.copy(alpha = .35f)),
        shadowElevation = 10.dp
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).background(Brush.linearGradient(listOf(PulsePurple, PulsePurpleDark)), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Notifications, null, Modifier.size(18.dp), tint = Color.White)
            }
            Spacer(Modifier.width(12.dp))
            Text(text, color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
