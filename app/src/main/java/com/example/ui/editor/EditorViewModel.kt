package com.example.ui.editor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.CellEntity
import com.example.data.local.entity.ColumnMetaEntity
import com.example.data.local.entity.WorkbookEntity
import com.example.data.repository.SpreadsheetRepository
import com.example.domain.CsvManager
import com.example.domain.FormulaEvaluator
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class CellUndoEntry(
  val rowIndex: Int,
  val colIndex: Int,
  val previousRawValue: String,
  val previousColorKey: String?,
)

data class ColumnSummary(
  val count: Int = 0,
  val sum: Double = 0.0,
  val average: Double = 0.0,
)

data class EditorUiState(
  val workbook: WorkbookEntity? = null,
  val columns: List<ColumnMetaEntity> = emptyList(),
  val rawCells: Map<Pair<Int, Int>, CellEntity> = emptyMap(),
  val evaluatedValues: Map<Pair<Int, Int>, String> = emptyMap(),
  val selectedCell: Pair<Int, Int> = 0 to 0,
  val formulaInput: String = "",
  val isSearchVisible: Boolean = false,
  val searchQuery: String = "",
  val canUndo: Boolean = false,
  val columnSummary: ColumnSummary = ColumnSummary(),
)

private data class EditorLocalState(
  val selectedCell: Pair<Int, Int> = 0 to 0,
  val formulaInput: String = "",
  val isSearchVisible: Boolean = false,
  val searchQuery: String = "",
  val undoStack: List<CellUndoEntry> = emptyList(),
)

class EditorViewModel(
  private val workbookId: Long,
  private val repository: SpreadsheetRepository,
) : ViewModel() {

  private val localState = MutableStateFlow(EditorLocalState())
  private var initializedInitialCell = false

  val uiState: StateFlow<EditorUiState> =
    combine(
        repository.observeWorkbook(workbookId),
        repository.observeColumns(workbookId),
        repository.observeCells(workbookId),
        localState,
      ) { workbook, columns, cells, local ->
        val cellMap = cells.associateBy { it.rowIndex to it.colIndex }
        val rawGrid = cells.associate { (it.rowIndex to it.colIndex) to it.rawValue }
        val evaluated = FormulaEvaluator.evaluateGrid(rawGrid)

        val safeRow =
          if (workbook != null) local.selectedCell.first.coerceIn(0, (workbook.rowCount - 1).coerceAtLeast(0))
          else local.selectedCell.first
        val safeCol =
          if (workbook != null) local.selectedCell.second.coerceIn(0, (workbook.colCount - 1).coerceAtLeast(0))
          else local.selectedCell.second
        val safeSelected = safeRow to safeCol

        val initialFormula =
          if (!initializedInitialCell && cells.isNotEmpty()) {
            initializedInitialCell = true
            cellMap[safeSelected]?.rawValue.orEmpty()
          } else {
            local.formulaInput
          }

        val colNumbers =
          (0 until (workbook?.rowCount ?: 0)).mapNotNull { r ->
            if (r == safeSelected.first && cellMap[r to safeSelected.second]?.rawValue?.startsWith("=") == true) {
              null
            } else {
              val v = evaluated[r to safeSelected.second].orEmpty()
              FormulaEvaluator.normalizeDigits(v).toDoubleOrNull()
            }
          }
        val summary =
          if (colNumbers.isNotEmpty()) {
            val s = colNumbers.sum()
            ColumnSummary(count = colNumbers.size, sum = s, average = s / colNumbers.size)
          } else {
            ColumnSummary()
          }

        EditorUiState(
          workbook = workbook,
          columns = columns,
          rawCells = cellMap,
          evaluatedValues = evaluated,
          selectedCell = safeSelected,
          formulaInput = initialFormula,
          isSearchVisible = local.isSearchVisible,
          searchQuery = local.searchQuery,
          canUndo = local.undoStack.isNotEmpty(),
          columnSummary = summary,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = EditorUiState(),
      )

  fun selectCell(rowIndex: Int, colIndex: Int) {
    val current = uiState.value
    val prev = current.selectedCell
    val prevExisting = current.rawCells[prev]?.rawValue.orEmpty()
    if (localState.value.formulaInput != prevExisting) {
      persistCellChange(prev.first, prev.second, localState.value.formulaInput)
    }
    initializedInitialCell = true
    val nextRaw = current.rawCells[rowIndex to colIndex]?.rawValue.orEmpty()
    localState.update {
      it.copy(selectedCell = rowIndex to colIndex, formulaInput = nextRaw)
    }
  }

  fun updateFormulaInput(text: String) {
    initializedInitialCell = true
    localState.update { it.copy(formulaInput = text) }
  }

  fun commitFormulaInput() {
    val current = uiState.value
    val coord = current.selectedCell
    persistCellChange(coord.first, coord.second, localState.value.formulaInput)
  }

  fun commitAndMoveDown() {
    val current = uiState.value
    val coord = current.selectedCell
    persistCellChange(coord.first, coord.second, localState.value.formulaInput)
    val maxRow = (current.workbook?.rowCount ?: 1) - 1
    val nextRow = (coord.first + 1).coerceAtMost(maxRow)
    val nextRaw = current.rawCells[nextRow to coord.second]?.rawValue.orEmpty()
    localState.update { it.copy(selectedCell = nextRow to coord.second, formulaInput = nextRaw) }
  }

  private fun persistCellChange(rowIndex: Int, colIndex: Int, newValue: String) {
    val current = uiState.value
    val existing = current.rawCells[rowIndex to colIndex]
    val oldValue = existing?.rawValue.orEmpty()
    if (oldValue == newValue) return

    val undoEntry =
      CellUndoEntry(
        rowIndex = rowIndex,
        colIndex = colIndex,
        previousRawValue = oldValue,
        previousColorKey = existing?.highlightColorKey,
      )
    localState.update {
      it.copy(undoStack = (it.undoStack + undoEntry).takeLast(30))
    }
    viewModelScope.launch {
      repository.updateCell(workbookId, rowIndex, colIndex, newValue)
    }
  }

  fun insertFormulaSnippet(funcName: String) {
    val current = uiState.value
    val (row, col) = current.selectedCell
    val colLetter = FormulaEvaluator.columnIndexToLetters(col)
    val endRow = if (row > 0) row else (current.workbook?.rowCount ?: 2).coerceAtLeast(2)
    val snippet = "=$funcName(${colLetter}1:${colLetter}$endRow)"
    initializedInitialCell = true
    localState.update { it.copy(formulaInput = snippet) }
    persistCellChange(row, col, snippet)
  }

  fun setSelectedCellColor(colorKey: String?) {
    val current = uiState.value
    val (row, col) = current.selectedCell
    val existing = current.rawCells[row to col]
    val undoEntry =
      CellUndoEntry(
        rowIndex = row,
        colIndex = col,
        previousRawValue = existing?.rawValue.orEmpty(),
        previousColorKey = existing?.highlightColorKey,
      )
    localState.update {
      it.copy(undoStack = (it.undoStack + undoEntry).takeLast(30))
    }
    viewModelScope.launch {
      repository.updateCellColor(workbookId, row, col, colorKey)
    }
  }

  fun undoLastEdit(onResult: (Boolean) -> Unit) {
    val stack = localState.value.undoStack
    if (stack.isEmpty()) {
      onResult(false)
      return
    }
    val entry = stack.last()
    localState.update { state ->
      val updatedFormula =
        if (state.selectedCell == (entry.rowIndex to entry.colIndex)) entry.previousRawValue
        else state.formulaInput
      state.copy(undoStack = stack.dropLast(1), formulaInput = updatedFormula)
    }
    viewModelScope.launch {
      repository.updateCell(
        workbookId = workbookId,
        rowIndex = entry.rowIndex,
        colIndex = entry.colIndex,
        rawValue = entry.previousRawValue,
        highlightColorKey = entry.previousColorKey,
        preserveColor = false,
      )
      onResult(true)
    }
  }

  fun addRow() {
    viewModelScope.launch { repository.addRow(workbookId) }
  }

  fun deleteSelectedRow(onResult: (Boolean) -> Unit) {
    val row = uiState.value.selectedCell.first
    viewModelScope.launch {
      val ok = repository.deleteRow(workbookId, row)
      if (ok) {
        val nextRow = (row - 1).coerceAtLeast(0)
        localState.update { it.copy(selectedCell = nextRow to it.selectedCell.second) }
      }
      onResult(ok)
    }
  }

  fun addColumn() {
    viewModelScope.launch { repository.addColumn(workbookId) }
  }

  fun deleteColumn(colIndex: Int, onResult: (Boolean) -> Unit) {
    viewModelScope.launch {
      val ok = repository.deleteColumn(workbookId, colIndex)
      if (ok) {
        localState.update {
          it.copy(selectedCell = it.selectedCell.first to (colIndex - 1).coerceAtLeast(0))
        }
      }
      onResult(ok)
    }
  }

  fun updateColumnMeta(colIndex: Int, headerTitle: String, widthDp: Int) {
    viewModelScope.launch {
      repository.updateColumnMeta(workbookId, colIndex, headerTitle, widthDp)
    }
  }

  fun sortByColumn(colIndex: Int, ascending: Boolean, onDone: () -> Unit) {
    viewModelScope.launch {
      repository.sortByColumn(workbookId, colIndex, ascending)
      val updatedCell = uiState.value.rawCells[uiState.value.selectedCell]?.rawValue.orEmpty()
      localState.update { it.copy(formulaInput = updatedCell) }
      onDone()
    }
  }

  fun toggleSearch() {
    localState.update {
      if (it.isSearchVisible) it.copy(isSearchVisible = false, searchQuery = "")
      else it.copy(isSearchVisible = true)
    }
  }

  fun updateSearchQuery(query: String) {
    localState.update { it.copy(searchQuery = query) }
  }

  fun renameWorkbook(newTitle: String) {
    viewModelScope.launch { repository.renameWorkbook(workbookId, newTitle) }
  }

  fun exportToStream(outputStream: OutputStream, onDone: (Boolean) -> Unit) {
    val current = uiState.value
    val wb = current.workbook ?: return onDone(false)
    viewModelScope.launch {
      try {
        val csv =
          CsvManager.exportToCsvString(
            columns = current.columns,
            rowCount = wb.rowCount,
            colCount = wb.colCount,
            evaluatedValues = current.evaluatedValues,
          )
        withContext(Dispatchers.IO) { CsvManager.writeCsvWithBom(outputStream, csv) }
        onDone(true)
      } catch (_: Exception) {
        onDone(false)
      }
    }
  }
}

class EditorViewModelFactory(
  private val workbookId: Long,
  private val repository: SpreadsheetRepository,
) : ViewModelProvider.Factory {
  @Suppress("UNCHECKED_CAST")
  override fun <T : ViewModel> create(modelClass: Class<T>): T {
    return EditorViewModel(workbookId, repository) as T
  }
}
