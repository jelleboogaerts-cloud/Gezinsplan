package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.RecipeModel
import com.example.ui.GezinsplanViewModel
import com.example.ui.screens.GroceriesScreen
import com.example.ui.screens.RecipeDetailDialog
import com.example.ui.screens.RecipesScreen
import com.example.ui.screens.SportsScreen
import com.example.ui.screens.WeekplannerScreen
import com.example.ui.theme.GezinsplanTheme

private enum class GezinsTab(
    val routeId: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    WEEK(
        routeId = "weekplanner",
        labelRes = R.string.tab_weekplanner,
        selectedIcon = Icons.Rounded.CalendarMonth,
        unselectedIcon = Icons.Outlined.CalendarMonth
    ),
    RECIPES(
        routeId = "recepten",
        labelRes = R.string.tab_recipes,
        selectedIcon = Icons.Rounded.MenuBook,
        unselectedIcon = Icons.Outlined.MenuBook
    ),
    GROCERIES(
        routeId = "boodschappen",
        labelRes = R.string.tab_groceries,
        selectedIcon = Icons.Rounded.ShoppingBasket,
        unselectedIcon = Icons.Outlined.ShoppingBasket
    ),
    SPORTS(
        routeId = "sport",
        labelRes = R.string.tab_sports,
        selectedIcon = Icons.Rounded.DirectionsRun,
        unselectedIcon = Icons.Outlined.DirectionsRun
    )
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            GezinsplanTheme {
                GezinsplanApp()
            }
        }
    }
}

@Composable
private fun GezinsplanApp(
    viewModel: GezinsplanViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTabName by rememberSaveable { mutableStateOf(GezinsTab.WEEK.name) }
    val currentTab = GezinsTab.valueOf(currentTabName)
    var selectedRecipeForDetail by remember { mutableStateOf<RecipeModel?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (currentTab != GezinsTab.WEEK) {
        BackHandler {
            currentTabName = GezinsTab.WEEK.name
        }
    }

    val uncheckedGroceries = state.totalGroceryCount - state.checkedGroceryCount

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        GezinsTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            val label = stringResource(tab.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTabName = tab.name },
                                modifier = Modifier.testTag("nav_${tab.routeId}"),
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (tab == GezinsTab.GROCERIES && uncheckedGroceries > 0) {
                                                Badge(
                                                    containerColor = MaterialTheme.colorScheme.secondary,
                                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                                ) {
                                                    Text(uncheckedGroceries.toString())
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = label
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        GezinsTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            val label = stringResource(tab.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTabName = tab.name },
                                modifier = Modifier.testTag("rail_${tab.routeId}"),
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (tab == GezinsTab.GROCERIES && uncheckedGroceries > 0) {
                                                Badge(
                                                    containerColor = MaterialTheme.colorScheme.secondary,
                                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                                ) {
                                                    Text(uncheckedGroceries.toString())
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = label
                                        )
                                    }
                                },
                                label = { Text(label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Crossfade(
                            targetState = currentTab,
                            animationSpec = tween(durationMillis = 180),
                            label = "tab_crossfade"
                        ) { tab ->
                            when (tab) {
                                GezinsTab.WEEK -> WeekplannerScreen(
                                    state = state,
                                    onPortionTargetChange = viewModel::setPortionTarget,
                                    onSpinAll = viewModel::spinFullWeek,
                                    onSpinDay = viewModel::spinSingleDay,
                                    onToggleMode = viewModel::toggleDayMode,
                                    onOpenRecipe = { selectedRecipeForDetail = it },
                                    onAssignRecipe = viewModel::assignRecipeToDay
                                )
                                GezinsTab.RECIPES -> RecipesScreen(
                                    state = state,
                                    onPortionTargetChange = viewModel::setPortionTarget,
                                    onImportFromUrl = viewModel::importRecipeFromUrl,
                                    onImportFromImage = viewModel::importRecipeFromImage,
                                    onAddRecipe = viewModel::addRecipe,
                                    onDeleteRecipe = viewModel::deleteRecipe,
                                    onOpenRecipe = { selectedRecipeForDetail = it }
                                )
                                GezinsTab.GROCERIES -> GroceriesScreen(
                                    state = state,
                                    onPortionTargetChange = viewModel::setPortionTarget,
                                    onToggleGrocery = viewModel::toggleGrocery,
                                    onAddCustomGrocery = viewModel::addCustomGrocery,
                                    onDeleteCustomGrocery = viewModel::deleteCustomGrocery,
                                    onClearChecked = viewModel::clearCheckedGroceries
                                )
                                GezinsTab.SPORTS -> SportsScreen(
                                    state = state,
                                    onSaveSport = viewModel::saveSportEvent,
                                    onToggleCompleted = viewModel::toggleSportCompleted,
                                    onDeleteSport = viewModel::deleteSportEvent,
                                    onResetWeek = viewModel::resetWeeklySports,
                                    onCalendarFeedback = viewModel::showMessage
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedRecipeForDetail?.let { recipe ->
        RecipeDetailDialog(
            recipe = recipe,
            portionTarget = state.portionTarget,
            onDismiss = { selectedRecipeForDetail = null },
            onAssignToDay = { day ->
                viewModel.assignRecipeToDay(day, recipe)
            },
            onDelete = {
                viewModel.deleteRecipe(recipe)
            }
        )
    }
}
