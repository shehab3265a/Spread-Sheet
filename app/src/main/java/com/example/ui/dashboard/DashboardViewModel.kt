package com.example.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.dao.SpreadsheetDao
import com.example.data.local.entity.WorkbookEntity
import com.example.data.repository.AppThemeMode
import com.example.data.repository.SheetTemplate
import com.example.data.repository.SpreadsheetRepository
import com.example.data.repository.ThemePreferences
import com.example.data.repository.ThemePreferencesRepository
import com.example.domain.CsvManager
import com.example.domain.FormulaEvaluator
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DashboardUiState(
  val allWorkbooks: List<WorkbookEntity> = emptyList(),
  val filteredWorkbooks: List<WorkbookEntity> = emptyList(),
  val searchQuery: String = "",
  val themePreferences: ThemePreferences = ThemePreferences(),
  val isLoaded: Boolean = false,
)

class DashboardViewModel(
  private val repository: SpreadsheetRepository,
  private val dao: SpreadsheetDao,
  private val themeRepo: ThemePreferencesRepository,
) : ViewModel() {

  private val searchQuery = MutableStateFlow("")

  val uiState: StateFlow<DashboardUiState> =
    combine(repository.workbooks, searchQuery, themeRepo.preferencesFlow) {
        workbooks,
        query,
        themePrefs ->
        val trimmed = query.trim()
        val filtered =
          if (trimmed.isEmpty()) {
            workbooks
          } else {
            workbooks.filter {
              it.title.contains(trimmed, ignoreCase = true) ||
                it.category.contains(trimmed, ignoreCase = true)
            }
          }
        DashboardUiState(
          allWorkbooks = workbooks,
          filteredWorkbooks = filtered,
          searchQuery = query,
          themePreferences = themePrefs,
          isLoaded = true,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState(),
      )

  fun updateSearchQuery(query: String) {
    searchQuery.value = query
  }

  fun createBlankWorkbook(
    title: String,
    category: String,
    rows: Int,
    cols: Int,
    onCreated: (Long) -> Unit,
  ) {
    viewModelScope.launch {
      val id = repository.createBlankWorkbook(title = title, category = category, rows = rows, cols = cols)
      onCreated(id)
    }
  }

  fun createFromTemplate(template: SheetTemplate, onCreated: (Long) -> Unit) {
    viewModelScope.launch {
      val id = repository.createFromTemplate(template)
      onCreated(id)
    }
  }

  fun renameWorkbook(workbookId: Long, newTitle: String) {
    viewModelScope.launch { repository.renameWorkbook(workbookId, newTitle) }
  }

  fun duplicateWorkbook(workbookId: Long) {
    viewModelScope.launch { repository.duplicateWorkbook(workbookId) }
  }

  fun deleteWorkbook(workbookId: Long) {
    viewModelScope.launch { repository.deleteWorkbook(workbookId) }
  }

  fun importCsv(title: String, inputStream: InputStream, onDone: (Boolean, Long?) -> Unit) {
    viewModelScope.launch {
      try {
        val parsed = withContext(Dispatchers.IO) { CsvManager.readCsvStream(inputStream) }
        val newId = repository.importCsvWorkbook(title, parsed)
        onDone(true, newId)
      } catch (_: Exception) {
        onDone(false, null)
      }
    }
  }

  fun exportWorkbookToStream(
    workbookId: Long,
    outputStream: OutputStream,
    onDone: (Boolean) -> Unit,
  ) {
    viewModelScope.launch {
      try {
        val wb = dao.getWorkbookOnce(workbookId) ?: return@launch onDone(false)
        val cols = dao.getColumnsOnce(workbookId)
        val cells = dao.getCellsOnce(workbookId)
        val rawMap = cells.associate { (it.rowIndex to it.colIndex) to it.rawValue }
        val evaluated = FormulaEvaluator.evaluateGrid(rawMap)
        val csv = CsvManager.exportToCsvString(cols, wb.rowCount, wb.colCount, evaluated)
        withContext(Dispatchers.IO) { CsvManager.writeCsvWithBom(outputStream, csv) }
        onDone(true)
      } catch (_: Exception) {
        onDone(false)
      }
    }
  }

  fun setThemeMode(mode: AppThemeMode) {
    viewModelScope.launch { themeRepo.setThemeMode(mode) }
  }

  fun setDynamicColor(enabled: Boolean) {
    viewModelScope.launch { themeRepo.setDynamicColor(enabled) }
  }
}

class DashboardViewModelFactory(
  private val repository: SpreadsheetRepository,
  private val dao: SpreadsheetDao,
  private val themeRepo: ThemePreferencesRepository,
) : ViewModelProvider.Factory {
  @Suppress("UNCHECKED_CAST")
  override fun <T : ViewModel> create(modelClass: Class<T>): T {
    return DashboardViewModel(repository, dao, themeRepo) as T
  }
}
