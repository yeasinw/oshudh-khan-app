package com.yeasinx.oshudhkhan.navigation

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.yeasinx.oshudhkhan.ui.auth.AuthViewModel
import com.yeasinx.oshudhkhan.ui.auth.SignInScreen
import com.yeasinx.oshudhkhan.ui.home.HomeViewModel
import com.yeasinx.oshudhkhan.ui.medicine.MedicineViewModel
import com.yeasinx.oshudhkhan.ui.profile.ProfileViewModel
import com.yeasinx.oshudhkhan.ui.medicine.AddMedicineScreen
import com.yeasinx.oshudhkhan.ui.medicine.MedicineListScreen

import com.yeasinx.oshudhkhan.ui.home.HomeScreen
import com.yeasinx.oshudhkhan.ui.home.CompletedDosesScreen
import com.yeasinx.oshudhkhan.ui.home.ScheduledDosesScreen
import com.yeasinx.oshudhkhan.ui.home.TodayDosesScreen
import com.yeasinx.oshudhkhan.ui.home.rememberMarkTaken
import com.yeasinx.oshudhkhan.ui.profile.ProfileScreen
import com.yeasinx.oshudhkhan.update.AppUpdateViewModel
import com.yeasinx.oshudhkhan.update.AppUpdatesScreen

sealed class Screen(val route: String) {
    object Home : Screen("home")
    object TodayDoses : Screen("today_doses")
    object ScheduledDoses : Screen("scheduled_doses")
    object CompletedDoses : Screen("completed_doses")
    object MedicineList : Screen("medicine_list")
    object AddMedicine : Screen("add_medicine?medicineId={medicineId}") {
        const val ADD = "add_medicine"
        fun editRoute(id: Int) = "add_medicine?medicineId=$id"
    }
    object Profile : Screen("profile")
    object AppUpdates : Screen("app_updates")
    object SignIn : Screen("sign_in")
}

@Composable
internal fun MedicineNavGraph(
    navController: NavHostController,
    viewModel: MedicineViewModel,
    homeViewModel: HomeViewModel,
    profileViewModel: ProfileViewModel,
    authViewModel: AuthViewModel,
    appUpdates: AppUpdateViewModel,
    bottomPadding: Dp
) {
    val updateState by appUpdates.state.collectAsState()
    val openUpdates: () -> Unit = {
        navController.navigate(Screen.AppUpdates.route) { launchSingleTop = true }
    }
    val doseSnackbar = remember { SnackbarHostState() }
    val markTaken = rememberMarkTaken(homeViewModel, doseSnackbar)
    NavHost(
        navController = navController,
        startDestination = Screen.Home.route
    ) {
        composable(Screen.Home.route) {
            HomeScreen(
                viewModel = homeViewModel,
                bottomPadding = bottomPadding,
                snackbar = doseSnackbar,
                onMarkTaken = markTaken,
                onSetUpProfile = {
                    navController.navigate(Screen.Profile.route) {
                        popUpTo(Screen.Home.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onAddMedicine = { navController.navigate(Screen.AddMedicine.ADD) },
                updateVersion = updateState.release?.version?.takeIf { updateState.showBanner },
                onViewUpdate = openUpdates,
                onLaterUpdate = appUpdates::later,
                onToday = { navController.navigate(Screen.TodayDoses.route) { launchSingleTop = true } },
                onScheduled = { navController.navigate(Screen.ScheduledDoses.route) { launchSingleTop = true } },
                onCompleted = { navController.navigate(Screen.CompletedDoses.route) { launchSingleTop = true } }
            )
        }
        composable(Screen.TodayDoses.route) {
            TodayDosesScreen(homeViewModel, doseSnackbar, markTaken, onBack = { navController.popBackStack() })
        }
        composable(Screen.ScheduledDoses.route) {
            ScheduledDosesScreen(homeViewModel, doseSnackbar, onBack = { navController.popBackStack() })
        }
        composable(Screen.CompletedDoses.route) {
            CompletedDosesScreen(homeViewModel, doseSnackbar, onBack = { navController.popBackStack() })
        }
        composable(Screen.MedicineList.route) {
            MedicineListScreen(
                viewModel = viewModel,
                bottomPadding = bottomPadding,
                onEditMedicine = { navController.navigate(Screen.AddMedicine.editRoute(it.id)) }
            )
        }
        composable(
            Screen.AddMedicine.route,
            arguments = listOf(navArgument("medicineId") {
                type = NavType.IntType
                defaultValue = -1
            })
        ) { backStackEntry ->
            AddMedicineScreen(
                viewModel = viewModel,
                medicineId = backStackEntry.arguments?.getInt("medicineId")?.takeIf { it > 0 },
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable(Screen.Profile.route) {
            ProfileScreen(
                viewModel = profileViewModel,
                authViewModel = authViewModel,
                bottomPadding = bottomPadding,
                onSignIn = { navController.navigate(Screen.SignIn.route) },
                hasAvailableUpdate = updateState.release != null,
                onAppUpdates = openUpdates
            )
        }
        composable(Screen.AppUpdates.route) {
            AppUpdatesScreen(appUpdates, onBack = { navController.popBackStack() })
        }
        composable(Screen.SignIn.route) {
            SignInScreen(viewModel = authViewModel, onNavigateBack = { navController.popBackStack() })
        }
    }
}