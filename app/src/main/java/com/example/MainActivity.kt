package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.AppDatabase
import com.example.data.repository.AppThemeMode
import com.example.data.repository.SpreadsheetRepository
import com.example.data.repository.ThemePreferences
import com.example.data.repository.ThemePreferencesRepository
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.dashboard.DashboardViewModel
import com.example.ui.dashboard.DashboardViewModelFactory
import com.example.ui.editor.EditorViewModel
import com.example.ui.editor.EditorViewModelFactory
import com.example.ui.editor.SpreadsheetEditorScreen
import com.example.ui.theme.SmartSheetsTheme

private const val ROUTE_DASHBOARD = "dashboard"
private const val ROUTE_EDITOR_PATTERN = "editor/{workbookId}"

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val database = AppDatabase.getInstance(applicationContext)
    val dao = database.spreadsheetDao()
    val repository = SpreadsheetRepository(dao)
    val themeRepository = ThemePreferencesRepository(applicationContext)

    setContent {
      val themePrefs by
        themeRepository.preferencesFlow.collectAsStateWithLifecycle(initialValue = ThemePreferences())
      val darkTheme =
        when (themePrefs.themeMode) {
          AppThemeMode.SYSTEM -> isSystemInDarkTheme()
          AppThemeMode.LIGHT -> false
          AppThemeMode.DARK -> true
        }

      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        SmartSheetsTheme(darkTheme = darkTheme, dynamicColor = themePrefs.dynamicColor) {
          val navController = rememberNavController()
          NavHost(navController = navController, startDestination = ROUTE_DASHBOARD) {
            composable(ROUTE_DASHBOARD) {
              val dashboardFactory =
                remember(repository, dao, themeRepository) {
                  DashboardViewModelFactory(repository, dao, themeRepository)
                }
              val dashboardViewModel: DashboardViewModel = viewModel(factory = dashboardFactory)
              DashboardScreen(
                viewModel = dashboardViewModel,
                onOpenWorkbook = { workbookId ->
                  navController.navigate("editor/$workbookId")
                },
              )
            }
            composable(
              route = ROUTE_EDITOR_PATTERN,
              arguments = listOf(navArgument("workbookId") { type = NavType.LongType }),
            ) { backStackEntry ->
              val workbookId = backStackEntry.arguments?.getLong("workbookId") ?: 0L
              val editorFactory =
                remember(workbookId, repository) {
                  EditorViewModelFactory(workbookId, repository)
                }
              val editorViewModel: EditorViewModel = viewModel(factory = editorFactory)
              SpreadsheetEditorScreen(
                viewModel = editorViewModel,
                onNavigateBack = { navController.popBackStack() },
              )
            }
          }
        }
      }
    }
  }
}
