package com.example.project.chores.navigation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.project.R
import com.example.project.chores.Chore
import com.example.project.chores.ChoresEvent
import com.example.project.chores.ChoresUiState
import com.example.project.chores.ChoresViewModel
import com.example.project.chores.ui.CameraPermissionDeniedDialog
import com.example.project.chores.ui.ChoreCameraScreen
import com.example.project.chores.ui.ChoreDetailScreen
import com.example.project.chores.ui.ChoreListScreen
import com.example.project.chores.ui.ChoreNotFoundScreen
import com.example.project.people.Person
import com.example.project.people.ui.PeopleRoute
import com.example.project.settings.ui.SettingsRoute
import com.example.project.weather.WeatherViewModel
import com.example.project.weather.ui.WeatherRoute
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun ChoresApp(
    viewModel: ChoresViewModel,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    weatherViewModel: WeatherViewModel? = null,
    showChoresRequest: Int = 0,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val currentRoute = backStackEntry?.destination?.route
    val showBack = currentRoute in listOf(ChoreRoutes.DETAIL, ChoreRoutes.PHOTO, ChoreRoutes.SETTINGS)
    val resources = LocalResources.current
    val hapticFeedback = LocalHapticFeedback.current

    LaunchedEffect(showChoresRequest) {
        if (showChoresRequest > 0) navController.navigateToChoresRoot()
    }

    LaunchedEffect(viewModel, navController, resources, hapticFeedback) {
        var snackbarJob: Job? = null
        viewModel.events.collect { event ->
            val message = when (event) {
                ChoresEvent.WriteFailed -> resources.getString(R.string.chores_write_error)
                is ChoresEvent.Completed -> {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    resources.getString(R.string.chore_complete_feedback, event.nextPerson)
                }
                is ChoresEvent.Skipped -> resources.getString(R.string.chore_skip_feedback, event.nextPerson)
                is ChoresEvent.Deleted -> {
                    val currentEntry = navController.currentBackStackEntry
                    if (currentEntry?.destination?.route == ChoreRoutes.DETAIL &&
                        currentEntry.arguments?.getString(ChoreRoutes.TASK_ID) == event.choreId
                    ) {
                        navController.popBackStack(ChoreRoutes.LIST, inclusive = false)
                    }
                    null
                }
            }
            if (message != null) {
                snackbarJob?.cancel()
                snackbarJob = launch { snackbarHostState.showSnackbar(message) }
            }
        }
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    when (currentRoute) {
                        ChoreRoutes.DETAIL -> Text(stringResource(R.string.chore_detail_title))
                        ChoreRoutes.PHOTO -> Text(stringResource(R.string.chore_camera_title))
                        ChoreRoutes.SETTINGS -> Text(stringResource(R.string.settings_title))
                    }
                },
                navigationIcon = {
                    if (showBack) {
                        IconButton(onClick = { navController.navigateUp() }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_back),
                                contentDescription = stringResource(R.string.chore_navigate_back),
                            )
                        }
                    }
                },
                actions = {
                    if (!showBack) {
                        IconButton(onClick = {
                            navController.navigate(ChoreRoutes.SETTINGS) { launchSingleTop = true }
                        }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_settings),
                                contentDescription = stringResource(R.string.navigation_settings),
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (!showBack) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    listOf(
                        Triple(ChoreRoutes.LIST, R.drawable.ic_home, R.string.navigation_chores),
                        Triple(ChoreRoutes.PEOPLE, R.drawable.ic_people, R.string.navigation_people),
                        Triple(ChoreRoutes.WEATHER, R.drawable.ic_weather, R.string.navigation_weather),
                    ).forEach { (route, icon, label) ->
                        NavigationBarItem(
                            selected = currentRoute == route,
                            onClick = { navController.navigateToTab(route) },
                            icon = { Icon(painterResource(icon), contentDescription = null) },
                            label = { Text(stringResource(label)) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ChoreRoutes.LIST,
            modifier = Modifier.padding(innerPadding),
            enterTransition = { fadeIn(tween(200)) + slideInHorizontally(tween(200)) { it / 12 } },
            exitTransition = { fadeOut(tween(200)) + slideOutHorizontally(tween(200)) { -it / 12 } },
            popEnterTransition = { fadeIn(tween(200)) + slideInHorizontally(tween(200)) { -it / 12 } },
            popExitTransition = { fadeOut(tween(200)) + slideOutHorizontally(tween(200)) { it / 12 } },
        ) {
            composable(ChoreRoutes.LIST) {
                WithChores(state, viewModel::retry) { chores, people ->
                    ChoreListScreen(
                        chores = chores,
                        people = people,
                        onOpenChore = { taskId ->
                            navController.navigate(ChoreRoutes.detail(taskId)) {
                                launchSingleTop = true
                            }
                        },
                        onAdd = viewModel::add,
                        onComplete = viewModel::complete,
                        onAddPeople = { navController.navigateToTab(ChoreRoutes.PEOPLE) },
                    )
                }
            }
            composable(ChoreRoutes.PEOPLE) {
                PeopleRoute(snackbarHostState = snackbarHostState)
            }
            composable(ChoreRoutes.WEATHER) {
                if (weatherViewModel == null) WeatherRoute() else WeatherRoute(viewModel = weatherViewModel)
            }
            composable(ChoreRoutes.SETTINGS) {
                SettingsRoute()
            }
            composable(
                route = ChoreRoutes.DETAIL,
                arguments = listOf(navArgument(ChoreRoutes.TASK_ID) { type = NavType.StringType }),
            ) { entry ->
                WithChores(state, viewModel::retry) { chores, people ->
                    val taskId = entry.arguments?.getString(ChoreRoutes.TASK_ID)
                    val chore = chores.find { it.id == taskId }

                    if (chore != null) {
                        val context = LocalContext.current
                        var showPermissionDenied by rememberSaveable(chore.id) { mutableStateOf(false) }
                        val onCameraPermissionGranted: () -> Unit = {
                            if (navController.currentBackStackEntry == entry) {
                                navController.navigate(ChoreRoutes.photo(chore.id)) { launchSingleTop = true }
                            }
                        }
                        val cameraPermission = rememberLauncherForActivityResult(
                            ActivityResultContracts.RequestPermission(),
                        ) { granted ->
                            if (granted) onCameraPermissionGranted() else showPermissionDenied = true
                        }

                        ChoreDetailScreen(
                            chore = chore,
                            people = people,
                            onComplete = { viewModel.complete(chore.id) },
                            onCompleteWithPhoto = {
                                val permission = Manifest.permission.CAMERA
                                val access = ContextCompat.checkSelfPermission(context, permission)
                                if (access == PackageManager.PERMISSION_GRANTED) {
                                    onCameraPermissionGranted()
                                } else {
                                    cameraPermission.launch(permission)
                                }
                            },
                            onSkip = { viewModel.skip(chore.id) },
                            onEdit = { draft -> viewModel.update(chore.id, draft) },
                            onDelete = { viewModel.delete(chore.id) },
                        )

                        if (showPermissionDenied) {
                            CameraPermissionDeniedDialog(
                                onDismiss = { showPermissionDenied = false },
                                onOpenSettings = {
                                    showPermissionDenied = false
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.fromParts("package", context.packageName, null),
                                        ),
                                    )
                                },
                            )
                        }
                    } else {
                        ChoreNotFoundScreen(
                            onBackToList = { navController.popBackStack(ChoreRoutes.LIST, false) },
                        )
                    }
                }
            }
            composable(
                route = ChoreRoutes.PHOTO,
                arguments = listOf(navArgument(ChoreRoutes.TASK_ID) { type = NavType.StringType }),
            ) { entry ->
                WithChores(state, viewModel::retry) { chores, _ ->
                    val taskId = entry.arguments?.getString(ChoreRoutes.TASK_ID)
                    if (taskId != null && chores.any { it.id == taskId }) {
                        ChoreCameraScreen(
                            onConfirm = { draft -> viewModel.completeWithPhoto(taskId, draft) },
                            onSaved = {
                                if (navController.currentBackStackEntry == entry) navController.popBackStack()
                            },
                        )
                    } else {
                        ChoreNotFoundScreen(onBackToList = { navController.popBackStack(ChoreRoutes.LIST, false) })
                    }
                }
            }
        }
    }
}

private fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(ChoreRoutes.LIST) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun NavHostController.navigateToChoresRoot() {
    navigate(ChoreRoutes.LIST) {
        popUpTo(ChoreRoutes.LIST)
        launchSingleTop = true
    }
}

@Composable
private fun WithChores(
    state: ChoresUiState,
    onRetry: () -> Unit,
    content: @Composable (List<Chore>, List<Person>) -> Unit,
) {
    when (state) {
        is ChoresUiState.Ready -> content(state.chores, state.people)
        ChoresUiState.Loading -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator()
        }
        ChoresUiState.Error -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.chores_load_error))
                Button(onClick = onRetry) {
                    Text(stringResource(R.string.chores_retry))
                }
            }
        }
    }
}
