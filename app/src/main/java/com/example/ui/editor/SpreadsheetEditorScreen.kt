package com.example.ui.editor

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.entity.ColumnMetaEntity
import com.example.domain.FormulaEvaluator
import com.example.ui.theme.FormulaMonoStyle
import com.example.ui.theme.LocalCellHighlightPalette
import com.example.ui.theme.TabularNumberStyle
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpreadsheetEditorScreen(
  viewModel: EditorViewModel,
  onNavigateBack: () -> Unit,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val horizontalScroll = rememberScrollState()

  var activeColumnSheetIndex by remember { mutableStateOf<Int?>(null) }
  var showFormulaSheet by remember { mutableStateOf(false) }
  var showColorSheet by remember { mutableStateOf(false) }
  var showSortPickerSheet by remember { mutableStateOf(false) }
  var showRenameDialog by remember { mutableStateOf(false) }

  val msgExported = stringResource(R.string.msg_csv_exported)
  val msgCsvError = stringResource(R.string.msg_csv_error)
  val msgUndoDone = stringResource(R.string.msg_undo_done)
  val msgSorted = stringResource(R.string.msg_sorted)
  val msgCannotDelRow = stringResource(R.string.msg_cannot_delete_last_row)
  val msgCannotDelCol = stringResource(R.string.msg_cannot_delete_last_col)

  val exportCsvLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) {
      uri: Uri? ->
      if (uri != null) {
        val out = context.contentResolver.openOutputStream(uri)
        if (out != null) {
          viewModel.exportToStream(out) { ok ->
            out.close()
            scope.launch { snackbarHostState.showSnackbar(if (ok) msgExported else msgCsvError) }
          }
        } else {
          scope.launch { snackbarHostState.showSnackbar(msgCsvError) }
        }
      }
    }

  val workbook = state.workbook

  Scaffold(
    modifier = Modifier.fillMaxSize().imePadding(),
    containerColor = MaterialTheme.colorScheme.surface,
    contentWindowInsets = WindowInsets.navigationBars,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    bottomBar = {
      EditorBottomToolbar(
        canUndo = state.canUndo,
        onAddRow = { viewModel.addRow() },
        onAddColumn = { viewModel.addColumn() },
        onOpenFormulas = { showFormulaSheet = true },
        onOpenColor = { showColorSheet = true },
        onUndo = {
          viewModel.undoLastEdit { ok ->
            if (ok) scope.launch { snackbarHostState.showSnackbar(msgUndoDone) }
          }
        },
        onDeleteRow = {
          viewModel.deleteSelectedRow { ok ->
            if (!ok) scope.launch { snackbarHostState.showSnackbar(msgCannotDelRow) }
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .windowInsetsPadding(WindowInsets.statusBars)
          .padding(innerPadding)
    ) {
      // Top Toolbar
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
      ) {
        Column {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = {
                viewModel.commitFormulaInput()
                onNavigateBack()
              },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.editor_back_desc),
              )
            }

            Column(
              modifier =
                Modifier.weight(1f)
                  .clip(RoundedCornerShape(8.dp))
                  .clickable { showRenameDialog = true }
                  .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
              Text(
                text = workbook?.title ?: stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (workbook != null) {
                Text(
                  text =
                    stringResource(R.string.rows_cols_format, workbook.rowCount, workbook.colCount),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            IconButton(
              onClick = { viewModel.toggleSearch() },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_search_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = stringResource(R.string.editor_search_desc),
                tint =
                  if (state.isSearchVisible) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            IconButton(
              onClick = { showSortPickerSheet = true },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_sort_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Sort,
                contentDescription = stringResource(R.string.editor_sort_desc),
              )
            }

            IconButton(
              onClick = { exportCsvLauncher.launch("${workbook?.title ?: "جدول"}.csv") },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_export_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.FileDownload,
                contentDescription = stringResource(R.string.editor_export_desc),
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }

          AnimatedVisibility(visible = state.isSearchVisible) {
            OutlinedTextField(
              value = state.searchQuery,
              onValueChange = { viewModel.updateSearchQuery(it) },
              placeholder = { Text(stringResource(R.string.editor_search_hint)) },
              leadingIcon = { Icon(Icons.Outlined.Search, null) },
              trailingIcon = {
                if (state.searchQuery.isNotEmpty()) {
                  IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                    Icon(Icons.Outlined.Clear, null)
                  }
                }
              },
              singleLine = true,
              shape = RoundedCornerShape(16.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 6.dp)
                  .testTag("editor_search_input"),
            )
          }

          // Interactive Formula Bar (fx)
          FormulaBar(
            selectedCellRef =
              FormulaEvaluator.formatCellRef(
                state.selectedCell.first,
                state.selectedCell.second,
              ),
            formulaInput = state.formulaInput,
            onFormulaChange = { viewModel.updateFormulaInput(it) },
            onApply = { viewModel.commitAndMoveDown() },
          )

          // Live Column Summary Strip
          if (state.columnSummary.count > 0) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                val colLabel =
                  FormulaEvaluator.columnIndexToLetters(state.selectedCell.second)
                Text(
                  text = "${stringResource(R.string.summary_bar_label)} ($colLabel):",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                  text = "المجموع: ${FormulaEvaluator.formatNumber(state.columnSummary.sum)}",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "المتوسط: ${FormulaEvaluator.formatNumber(state.columnSummary.average)}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = "العدد: ${state.columnSummary.count}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
      }

      // Spreadsheet Grid Area
      if (workbook != null) {
        val rowNumWidth = 46.dp
        val colMetaMap = remember(state.columns) { state.columns.associateBy { it.colIndex } }

        // Sticky Column Header Row
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(MaterialTheme.colorScheme.surfaceContainer)
              .height(44.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          // Corner cell
          Box(
            modifier =
              Modifier.width(rowNumWidth)
                .fillMaxHeight()
                .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "#",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Row(modifier = Modifier.weight(1f).horizontalScroll(horizontalScroll)) {
            for (c in 0 until workbook.colCount) {
              val meta = colMetaMap[c]
              val colWidth = (meta?.widthDp ?: 124).dp
              val letter = FormulaEvaluator.columnIndexToLetters(c)
              val customName = meta?.headerTitle.orEmpty()
              val isColSelected = state.selectedCell.second == c

              Box(
                modifier =
                  Modifier.width(colWidth)
                    .fillMaxHeight()
                    .background(
                      if (isColSelected)
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                      else Color.Transparent
                    )
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                    .clickable { activeColumnSheetIndex = c }
                    .padding(horizontal = 8.dp)
                    .testTag("column_header_$c"),
                contentAlignment = Alignment.Center,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  Surface(
                    color =
                      if (isColSelected) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(4.dp),
                  ) {
                    Text(
                      text = letter,
                      style = MaterialTheme.typography.labelSmall,
                      color =
                        if (isColSelected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                  }
                  if (customName.isNotBlank()) {
                    Text(
                      text = customName,
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Scrollable Data Rows
        LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
          items(count = workbook.rowCount, key = { it }) { rowIndex ->
            val isRowSelected = state.selectedCell.first == rowIndex
            Row(
              modifier = Modifier.fillMaxWidth().height(46.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              // Sticky Row Number
              Box(
                modifier =
                  Modifier.width(rowNumWidth)
                    .fillMaxHeight()
                    .background(
                      if (isRowSelected)
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                      else MaterialTheme.colorScheme.surfaceContainerLow
                    )
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                    .clickable { viewModel.selectCell(rowIndex, state.selectedCell.second) },
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = "${rowIndex + 1}",
                  style = TabularNumberStyle,
                  color =
                    if (isRowSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }

              // Cells Row synchronized with header horizontal scroll
              Row(modifier = Modifier.weight(1f).horizontalScroll(horizontalScroll)) {
                for (colIndex in 0 until workbook.colCount) {
                  val meta = colMetaMap[colIndex]
                  val colWidth: Dp = (meta?.widthDp ?: 124).dp
                  val coord = rowIndex to colIndex
                  val cellEntity = state.rawCells[coord]
                  val displayText = state.evaluatedValues[coord].orEmpty()
                  val isSelected = state.selectedCell == coord
                  val isSearchMatch =
                    state.searchQuery.isNotBlank() &&
                      (displayText.contains(state.searchQuery, ignoreCase = true) ||
                        cellEntity?.rawValue?.contains(state.searchQuery, ignoreCase = true) == true)

                  SpreadsheetGridCell(
                    displayText = displayText,
                    width = colWidth,
                    isSelected = isSelected,
                    isSearchMatch = isSearchMatch,
                    highlightColorKey = cellEntity?.highlightColorKey,
                    isFormulaError = displayText.startsWith("#"),
                    onClick = { viewModel.selectCell(rowIndex, colIndex) },
                    testTag = "cell_${rowIndex}_${colIndex}",
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  // Column Options Sheet
  activeColumnSheetIndex?.let { colIdx ->
    val meta = state.columns.firstOrNull { it.colIndex == colIdx }
    ColumnOptionsSheet(
      colIndex = colIdx,
      initialMeta = meta,
      onDismiss = { activeColumnSheetIndex = null },
      onSaveMeta = { name, widthDp ->
        viewModel.updateColumnMeta(colIdx, name, widthDp)
        activeColumnSheetIndex = null
      },
      onSort = { ascending ->
        activeColumnSheetIndex = null
        viewModel.sortByColumn(colIdx, ascending) {
          scope.launch { snackbarHostState.showSnackbar(msgSorted) }
        }
      },
      onDeleteColumn = {
        activeColumnSheetIndex = null
        viewModel.deleteColumn(colIdx) { ok ->
          if (!ok) scope.launch { snackbarHostState.showSnackbar(msgCannotDelCol) }
        }
      },
    )
  }

  // Sort Column Picker Sheet (from top toolbar)
  if (showSortPickerSheet && workbook != null) {
    ModalBottomSheet(onDismissRequest = { showSortPickerSheet = false }) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        val currentCol = state.selectedCell.second
        val colLetter = FormulaEvaluator.columnIndexToLetters(currentCol)
        val colTitle = state.columns.firstOrNull { it.colIndex == currentCol }?.headerTitle.orEmpty()
        val displayCol = if (colTitle.isNotBlank()) "$colLetter ($colTitle)" else colLetter
        Text(
          text = stringResource(R.string.column_options_title, displayCol),
          style = MaterialTheme.typography.titleLarge,
        )
        OutlinedButton(
          onClick = {
            showSortPickerSheet = false
            viewModel.sortByColumn(currentCol, ascending = true) {
              scope.launch { snackbarHostState.showSnackbar(msgSorted) }
            }
          },
          modifier = Modifier.fillMaxWidth().testTag("sort_asc_button"),
        ) {
          Icon(Icons.Rounded.ArrowUpward, null)
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.sort_ascending))
        }
        OutlinedButton(
          onClick = {
            showSortPickerSheet = false
            viewModel.sortByColumn(currentCol, ascending = false) {
              scope.launch { snackbarHostState.showSnackbar(msgSorted) }
            }
          },
          modifier = Modifier.fillMaxWidth().testTag("sort_desc_button"),
        ) {
          Icon(Icons.Rounded.ArrowDownward, null)
          Spacer(Modifier.width(8.dp))
          Text(stringResource(R.string.sort_descending))
        }
        Spacer(Modifier.height(16.dp))
      }
    }
  }

  // Quick Formula Picker Sheet
  if (showFormulaSheet) {
    ModalBottomSheet(onDismissRequest = { showFormulaSheet = false }) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = stringResource(R.string.formula_sheet_title),
          style = MaterialTheme.typography.titleLarge,
        )
        val formulas =
          listOf(
            "SUM" to "مجموع العمود تلقائياً (SUM)",
            "AVG" to "المتوسط الحسابي (AVG)",
            "COUNT" to "عدد القيم الرقمية (COUNT)",
            "MAX" to "أكبر قيمة (MAX)",
            "MIN" to "أصغر قيمة (MIN)",
          )
        formulas.forEach { (fn, label) ->
          OutlinedButton(
            onClick = {
              showFormulaSheet = false
              viewModel.insertFormulaSnippet(fn)
            },
            modifier = Modifier.fillMaxWidth().testTag("formula_pick_${fn.lowercase()}"),
          ) {
            Text(label, modifier = Modifier.weight(1f))
            Text("=$fn(...)", style = FormulaMonoStyle, color = MaterialTheme.colorScheme.primary)
          }
        }
        Spacer(Modifier.height(16.dp))
      }
    }
  }

  // Cell Highlight Color Picker Sheet
  if (showColorSheet) {
    val palette = LocalCellHighlightPalette.current
    ModalBottomSheet(onDismissRequest = { showColorSheet = false }) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = stringResource(R.string.color_sheet_title),
          style = MaterialTheme.typography.titleLarge,
        )
        val options =
          listOf(
            Triple(null, stringResource(R.string.color_none), MaterialTheme.colorScheme.surfaceContainerLow),
            Triple("mint", stringResource(R.string.color_mint), palette.mint),
            Triple("amber", stringResource(R.string.color_amber), palette.amber),
            Triple("sky", stringResource(R.string.color_sky), palette.sky),
            Triple("rose", stringResource(R.string.color_rose), palette.rose),
          )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          options.forEach { (key, label, swatch) ->
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier =
                Modifier.clip(RoundedCornerShape(12.dp))
                  .clickable {
                    viewModel.setSelectedCellColor(key)
                    showColorSheet = false
                  }
                  .padding(8.dp)
                  .testTag("color_option_${key ?: "none"}"),
            ) {
              Box(
                modifier =
                  Modifier.size(44.dp)
                    .clip(CircleShape)
                    .background(swatch)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
              )
              Spacer(Modifier.height(6.dp))
              Text(label, style = MaterialTheme.typography.labelSmall)
            }
          }
        }
        Spacer(Modifier.height(16.dp))
      }
    }
  }

  if (showRenameDialog && workbook != null) {
    var name by remember(workbook.title) { mutableStateOf(workbook.title) }
    AlertDialog(
      onDismissRequest = { showRenameDialog = false },
      title = { Text(stringResource(R.string.dialog_rename_title)) },
      text = {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.renameWorkbook(name)
            showRenameDialog = false
          }
        ) {
          Text(stringResource(R.string.btn_save))
        }
      },
      dismissButton = {
        TextButton(onClick = { showRenameDialog = false }) { Text(stringResource(R.string.btn_cancel)) }
      },
    )
  }
}

@Composable
private fun FormulaBar(
  selectedCellRef: String,
  formulaInput: String,
  onFormulaChange: (String) -> Unit,
  onApply: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Surface(
      color = MaterialTheme.colorScheme.primaryContainer,
      shape = RoundedCornerShape(10.dp),
    ) {
      Text(
        text = selectedCellRef,
        style = FormulaMonoStyle,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      )
    }

    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      modifier = Modifier.weight(1f),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.Functions,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        CompositionLocalProvider(
          LocalLayoutDirection provides
            if (formulaInput.startsWith("=")) LayoutDirection.Ltr else LocalLayoutDirection.current
        ) {
          BasicTextField(
            value = formulaInput,
            onValueChange = onFormulaChange,
            singleLine = true,
            textStyle =
              (if (formulaInput.startsWith("=")) FormulaMonoStyle else MaterialTheme.typography.bodyMedium)
                .copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onApply() }),
            decorationBox = { inner ->
              if (formulaInput.isEmpty()) {
                Text(
                  text = stringResource(R.string.editor_formula_placeholder),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              inner()
            },
            modifier = Modifier.fillMaxWidth().testTag("formula_bar_input"),
          )
        }
      }
    }

    Surface(
      color = MaterialTheme.colorScheme.primary,
      shape = RoundedCornerShape(12.dp),
    ) {
      IconButton(
        onClick = onApply,
        modifier = Modifier.size(40.dp).testTag("apply_formula_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.Check,
          contentDescription = stringResource(R.string.editor_formula_apply_desc),
          tint = MaterialTheme.colorScheme.onPrimary,
        )
      }
    }
  }
}

@Composable
private fun SpreadsheetGridCell(
  displayText: String,
  width: Dp,
  isSelected: Boolean,
  isSearchMatch: Boolean,
  highlightColorKey: String?,
  isFormulaError: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  val palette = LocalCellHighlightPalette.current
  val customTint = palette.resolve(highlightColorKey)
  val bgColor =
    when {
      isSearchMatch -> MaterialTheme.colorScheme.tertiaryContainer
      customTint != null -> customTint
      isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
      else -> MaterialTheme.colorScheme.surface
    }
  val isNumeric =
    remember(displayText) {
      displayText.isNotBlank() &&
        FormulaEvaluator.normalizeDigits(displayText).toDoubleOrNull() != null
    }

  Box(
    modifier =
      Modifier.width(width)
        .fillMaxHeight()
        .background(bgColor)
        .border(
          width = if (isSelected) 2.dp else 0.5.dp,
          color =
            if (isSelected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.outlineVariant,
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp)
        .testTag(testTag),
    contentAlignment = if (isNumeric) Alignment.CenterEnd else Alignment.CenterStart,
  ) {
    Text(
      text = displayText,
      style = if (isNumeric) TabularNumberStyle else MaterialTheme.typography.bodyMedium,
      color =
        if (isFormulaError) MaterialTheme.colorScheme.error
        else MaterialTheme.colorScheme.onSurface,
      textAlign = if (isNumeric) TextAlign.End else TextAlign.Start,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun EditorBottomToolbar(
  canUndo: Boolean,
  onAddRow: () -> Unit,
  onAddColumn: () -> Unit,
  onOpenFormulas: () -> Unit,
  onOpenColor: () -> Unit,
  onUndo: () -> Unit,
  onDeleteRow: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    tonalElevation = 4.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ToolbarPillButton(
        icon = Icons.Outlined.Add,
        label = stringResource(R.string.toolbar_add_row),
        onClick = onAddRow,
        tag = "add_row_button",
      )
      ToolbarPillButton(
        icon = Icons.Outlined.ViewColumn,
        label = stringResource(R.string.toolbar_add_col),
        onClick = onAddColumn,
        tag = "add_col_button",
      )
      ToolbarPillButton(
        icon = Icons.Outlined.Functions,
        label = stringResource(R.string.toolbar_formulas),
        onClick = onOpenFormulas,
        tag = "formula_picker_button",
      )
      ToolbarPillButton(
        icon = Icons.Outlined.Palette,
        label = stringResource(R.string.toolbar_color),
        onClick = onOpenColor,
        tag = "cell_color_button",
      )
      ToolbarPillButton(
        icon = Icons.AutoMirrored.Rounded.Undo,
        label = stringResource(R.string.toolbar_undo),
        enabled = canUndo,
        onClick = onUndo,
        tag = "undo_button",
      )
      ToolbarPillButton(
        icon = Icons.Outlined.DeleteOutline,
        label = stringResource(R.string.toolbar_delete_row),
        onClick = onDeleteRow,
        tag = "delete_row_button",
      )
    }
  }
}

@Composable
private fun ToolbarPillButton(
  icon: ImageVector,
  label: String,
  enabled: Boolean = true,
  onClick: () -> Unit,
  tag: String,
) {
  Surface(
    shape = CircleShape,
    color =
      if (enabled) MaterialTheme.colorScheme.surface
      else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier =
      Modifier.height(42.dp)
        .clip(CircleShape)
        .clickable(enabled = enabled, onClick = onClick)
        .testTag(tag),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
        tint =
          if (enabled) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color =
          if (enabled) MaterialTheme.colorScheme.onSurface
          else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColumnOptionsSheet(
  colIndex: Int,
  initialMeta: ColumnMetaEntity?,
  onDismiss: () -> Unit,
  onSaveMeta: (name: String, widthDp: Int) -> Unit,
  onSort: (ascending: Boolean) -> Unit,
  onDeleteColumn: () -> Unit,
) {
  val letter = FormulaEvaluator.columnIndexToLetters(colIndex)
  var name by remember(colIndex) { mutableStateOf(initialMeta?.headerTitle.orEmpty()) }
  var widthDp by remember(colIndex) { mutableIntStateOf(initialMeta?.widthDp ?: 124) }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = stringResource(R.string.column_options_title, letter),
        style = MaterialTheme.typography.titleLarge,
      )
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text(stringResource(R.string.column_name_label)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("column_name_input"),
      )
      Column {
        Text(
          text = "${stringResource(R.string.column_width_label)}: ${widthDp}dp",
          style = MaterialTheme.typography.labelLarge,
        )
        Slider(
          value = widthDp.toFloat(),
          onValueChange = { widthDp = it.roundToInt() },
          valueRange = 84f..240f,
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
          onClick = { onSort(true) },
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Rounded.ArrowUpward, null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text("تصاعدي")
        }
        OutlinedButton(
          onClick = { onSort(false) },
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Rounded.ArrowDownward, null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text("تنازلي")
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        TextButton(onClick = onDeleteColumn) {
          Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error)
          Spacer(Modifier.width(4.dp))
          Text(
            stringResource(R.string.delete_column_action),
            color = MaterialTheme.colorScheme.error,
          )
        }
        Button(
          onClick = { onSaveMeta(name, widthDp) },
          modifier = Modifier.testTag("save_column_meta_button"),
        ) {
          Text(stringResource(R.string.btn_save))
        }
      }
      Spacer(Modifier.height(14.dp))
    }
  }
}
