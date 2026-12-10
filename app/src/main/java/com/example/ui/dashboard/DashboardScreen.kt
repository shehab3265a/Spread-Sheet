package com.example.ui.dashboard

import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.entity.WorkbookEntity
import com.example.data.repository.AppThemeMode
import com.example.data.repository.SheetTemplate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
  viewModel: DashboardViewModel,
  onOpenWorkbook: (Long) -> Unit,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  var showNewDialog by remember { mutableStateOf(false) }
  var showThemeSheet by remember { mutableStateOf(false) }
  var renameTarget by remember { mutableStateOf<WorkbookEntity?>(null) }
  var deleteTarget by remember { mutableStateOf<WorkbookEntity?>(null) }
  var exportTargetId by remember { mutableStateOf<Long?>(null) }

  val msgImported = stringResource(R.string.msg_csv_imported)
  val msgExported = stringResource(R.string.msg_csv_exported)
  val msgCsvError = stringResource(R.string.msg_csv_error)

  val importCsvLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri != null) {
        val displayName = resolveDisplayName(context, uri).removeSuffix(".csv")
        val stream = context.contentResolver.openInputStream(uri)
        if (stream != null) {
          viewModel.importCsv(displayName, stream) { ok, newId ->
            stream.close()
            if (ok && newId != null) {
              scope.launch { snackbarHostState.showSnackbar(msgImported) }
              onOpenWorkbook(newId)
            } else {
              scope.launch { snackbarHostState.showSnackbar(msgCsvError) }
            }
          }
        } else {
          scope.launch { snackbarHostState.showSnackbar(msgCsvError) }
        }
      }
    }

  val exportCsvLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) {
      uri: Uri? ->
      val wbId = exportTargetId
      exportTargetId = null
      if (uri != null && wbId != null) {
        val out = context.contentResolver.openOutputStream(uri)
        if (out != null) {
          viewModel.exportWorkbookToStream(wbId, out) { ok ->
            out.close()
            scope.launch { snackbarHostState.showSnackbar(if (ok) msgExported else msgCsvError) }
          }
        } else {
          scope.launch { snackbarHostState.showSnackbar(msgCsvError) }
        }
      }
    }

  val headerBrush =
    Brush.verticalGradient(
      colors =
        listOf(
          MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
          MaterialTheme.colorScheme.surface,
        )
    )

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.surface,
    contentWindowInsets = WindowInsets.navigationBars,
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    floatingActionButton = {
      ExtendedFloatingActionButton(
        onClick = { showNewDialog = true },
        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
        text = { Text(stringResource(R.string.create_sheet_fab)) },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("create_sheet_fab"),
      )
    },
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .background(headerBrush)
          .windowInsetsPadding(WindowInsets.statusBars)
          .padding(innerPadding)
    ) {
      // Top Header Row
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.dashboard_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = stringResource(R.string.dashboard_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          IconButton(
            onClick = { importCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "*/*")) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("top_import_csv_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.FileUpload,
              contentDescription = stringResource(R.string.action_import_csv),
              tint = MaterialTheme.colorScheme.primary,
            )
          }
          IconButton(
            onClick = { showThemeSheet = true },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("theme_settings_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Palette,
              contentDescription = stringResource(R.string.theme_toggle_desc),
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }

      // Search Field
      OutlinedTextField(
        value = state.searchQuery,
        onValueChange = { viewModel.updateSearchQuery(it) },
        placeholder = { Text(stringResource(R.string.search_workbooks_hint)) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = {
          if (state.searchQuery.isNotEmpty()) {
            IconButton(onClick = { viewModel.updateSearchQuery("") }) {
              Icon(Icons.Outlined.Clear, contentDescription = null)
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
          ),
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 20.dp)
            .testTag("search_workbooks_input"),
      )

      Spacer(modifier = Modifier.height(14.dp))

      // Quick Actions / Templates Strip
      Text(
        text = stringResource(R.string.quick_actions_title),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp),
      )
      Spacer(modifier = Modifier.height(8.dp))
      LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        item {
          QuickActionChip(
            label = stringResource(R.string.action_new_blank),
            icon = Icons.Outlined.TableChart,
            tag = "quick_blank_sheet",
            onClick = { showNewDialog = true },
          )
        }
        item {
          QuickActionChip(
            label = stringResource(R.string.action_template_expenses),
            icon = Icons.Outlined.ReceiptLong,
            tag = "quick_expenses_template",
            onClick = { viewModel.createFromTemplate(SheetTemplate.EXPENSES, onOpenWorkbook) },
          )
        }
        item {
          QuickActionChip(
            label = stringResource(R.string.action_template_inventory),
            icon = Icons.Outlined.Inventory2,
            tag = "quick_inventory_template",
            onClick = { viewModel.createFromTemplate(SheetTemplate.INVENTORY, onOpenWorkbook) },
          )
        }
        item {
          QuickActionChip(
            label = stringResource(R.string.action_template_tasks),
            icon = Icons.Outlined.Checklist,
            tag = "quick_tasks_template",
            onClick = { viewModel.createFromTemplate(SheetTemplate.TASKS, onOpenWorkbook) },
          )
        }
        item {
          QuickActionChip(
            label = stringResource(R.string.action_import_csv),
            icon = Icons.Outlined.FileUpload,
            tag = "quick_import_csv",
            onClick = {
              importCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "*/*"))
            },
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Main Workbooks Grid or Empty State
      AnimatedVisibility(
        visible = state.isLoaded && state.filteredWorkbooks.isEmpty(),
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.weight(1f),
      ) {
        EmptyDashboardState(
          isSearchActive = state.searchQuery.isNotBlank(),
          onCreateBlank = { showNewDialog = true },
          onUseExpensesTemplate = {
            viewModel.createFromTemplate(SheetTemplate.EXPENSES, onOpenWorkbook)
          },
          onClearSearch = { viewModel.updateSearchQuery("") },
        )
      }

      if (state.filteredWorkbooks.isNotEmpty()) {
        LazyVerticalGrid(
          columns = GridCells.Adaptive(minSize = 300.dp),
          contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 96.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.weight(1f),
        ) {
          items(items = state.filteredWorkbooks, key = { it.id }) { workbook ->
            WorkbookCard(
              workbook = workbook,
              onClick = { onOpenWorkbook(workbook.id) },
              onRename = { renameTarget = workbook },
              onDuplicate = { viewModel.duplicateWorkbook(workbook.id) },
              onExport = {
                exportTargetId = workbook.id
                exportCsvLauncher.launch("${workbook.title}.csv")
              },
              onDelete = { deleteTarget = workbook },
            )
          }
        }
      }
    }
  }

  if (showNewDialog) {
    CreateWorkbookDialog(
      onDismiss = { showNewDialog = false },
      onCreate = { title, category, rows, cols ->
        showNewDialog = false
        viewModel.createBlankWorkbook(title, category, rows, cols, onOpenWorkbook)
      },
    )
  }

  renameTarget?.let { wb ->
    RenameWorkbookDialog(
      initialTitle = wb.title,
      onDismiss = { renameTarget = null },
      onConfirm = { newTitle ->
        viewModel.renameWorkbook(wb.id, newTitle)
        renameTarget = null
      },
    )
  }

  deleteTarget?.let { wb ->
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      title = { Text(stringResource(R.string.confirm_delete_title)) },
      text = { Text(stringResource(R.string.confirm_delete_msg, wb.title)) },
      confirmButton = {
        Button(
          onClick = {
            viewModel.deleteWorkbook(wb.id)
            deleteTarget = null
          },
          modifier = Modifier.testTag("confirm_delete_workbook_button"),
        ) {
          Text(stringResource(R.string.btn_delete))
        }
      },
      dismissButton = {
        TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.btn_cancel)) }
      },
    )
  }

  if (showThemeSheet) {
    ModalBottomSheet(onDismissRequest = { showThemeSheet = false }) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Text(
          text = stringResource(R.string.settings_sheet_title),
          style = MaterialTheme.typography.titleLarge,
        )
        Text(
          text = stringResource(R.string.theme_mode_label),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val modes = listOf(AppThemeMode.SYSTEM, AppThemeMode.LIGHT, AppThemeMode.DARK)
        val labels =
          listOf(
            stringResource(R.string.theme_system),
            stringResource(R.string.theme_light),
            stringResource(R.string.theme_dark),
          )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
          modes.forEachIndexed { index, mode ->
            SegmentedButton(
              selected = state.themePreferences.themeMode == mode,
              onClick = { viewModel.setThemeMode(mode) },
              shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
              modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}"),
            ) {
              Text(labels[index])
            }
          }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.dynamic_color_label),
              style = MaterialTheme.typography.bodyLarge,
            )
            Switch(
              checked = state.themePreferences.dynamicColor,
              onCheckedChange = { viewModel.setDynamicColor(it) },
              modifier = Modifier.testTag("dynamic_color_switch"),
            )
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}

@Composable
private fun QuickActionChip(
  label: String,
  icon: ImageVector,
  tag: String,
  onClick: () -> Unit,
) {
  AssistChip(
    onClick = onClick,
    label = { Text(label, style = MaterialTheme.typography.labelLarge) },
    leadingIcon = {
      Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    colors =
      AssistChipDefaults.assistChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
      ),
    modifier = Modifier.height(44.dp).testTag(tag),
  )
}

@Composable
private fun WorkbookCard(
  workbook: WorkbookEntity,
  onClick: () -> Unit,
  onRename: () -> Unit,
  onDuplicate: () -> Unit,
  onExport: () -> Unit,
  onDelete: () -> Unit,
) {
  var menuExpanded by remember { mutableStateOf(false) }
  val formattedDate =
    remember(workbook.updatedAt) {
      SimpleDateFormat("d MMM · HH:mm", Locale("ar")).format(Date(workbook.updatedAt))
    }

  ElevatedCard(
    modifier =
      Modifier.fillMaxWidth()
        .clip(MaterialTheme.shapes.large)
        .clickable(onClick = onClick)
        .testTag("workbook_card_${workbook.id}"),
    shape = MaterialTheme.shapes.large,
    colors =
      CardDefaults.elevatedCardColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
      ),
    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier.size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.TableView,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.size(26.dp),
        )
      }

      Spacer(modifier = Modifier.width(14.dp))

      Column(modifier = Modifier.weight(1f)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = workbook.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = CircleShape,
          ) {
            Text(
              text = workbook.category,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.rows_cols_format, workbook.rowCount, workbook.colCount),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "•",
            color = MaterialTheme.colorScheme.outline,
          )
          Text(
            text = formattedDate,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Box {
        IconButton(
          onClick = { menuExpanded = true },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("workbook_menu_${workbook.id}"),
        ) {
          Icon(
            imageVector = Icons.Rounded.MoreVert,
            contentDescription = stringResource(R.string.more_options_desc),
          )
        }
        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
          DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_rename)) },
            leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, null) },
            onClick = {
              menuExpanded = false
              onRename()
            },
          )
          DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_duplicate)) },
            leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
            onClick = {
              menuExpanded = false
              onDuplicate()
            },
          )
          DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_export)) },
            leadingIcon = { Icon(Icons.Outlined.FileDownload, null) },
            onClick = {
              menuExpanded = false
              onExport()
            },
          )
          DropdownMenuItem(
            text = { Text(stringResource(R.string.menu_delete), color = MaterialTheme.colorScheme.error) },
            leadingIcon = {
              Icon(Icons.Outlined.DeleteOutline, null, tint = MaterialTheme.colorScheme.error)
            },
            onClick = {
              menuExpanded = false
              onDelete()
            },
          )
        }
      }
    }
  }
}

@Composable
private fun EmptyDashboardState(
  isSearchActive: Boolean,
  onCreateBlank: () -> Unit,
  onUseExpensesTemplate: () -> Unit,
  onClearSearch: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_empty_sheets_1796867185543),
      contentDescription = stringResource(R.string.empty_state_title),
      contentScale = ContentScale.Fit,
      modifier = Modifier.size(180.dp).clip(RoundedCornerShape(24.dp)),
    )
    Spacer(modifier = Modifier.height(16.dp))
    Text(
      text =
        if (isSearchActive) stringResource(R.string.empty_search_title)
        else stringResource(R.string.empty_state_title),
      style = MaterialTheme.typography.titleLarge,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text =
        if (isSearchActive) stringResource(R.string.empty_search_desc)
        else stringResource(R.string.empty_state_desc),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(20.dp))
    if (isSearchActive) {
      OutlinedButton(onClick = onClearSearch) { Text(stringResource(R.string.btn_cancel)) }
    } else {
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = onCreateBlank, modifier = Modifier.testTag("empty_create_blank_button")) {
          Text(stringResource(R.string.action_new_blank))
        }
        OutlinedButton(
          onClick = onUseExpensesTemplate,
          modifier = Modifier.testTag("empty_expenses_template_button"),
        ) {
          Text(stringResource(R.string.action_template_expenses))
        }
      }
    }
  }
}

@Composable
private fun CreateWorkbookDialog(
  onDismiss: () -> Unit,
  onCreate: (title: String, category: String, rows: Int, cols: Int) -> Unit,
) {
  val defaultName = stringResource(R.string.default_sheet_name)
  var title by remember { mutableStateOf(defaultName) }
  val categories =
    listOf(
      stringResource(R.string.category_general),
      stringResource(R.string.category_expenses),
      stringResource(R.string.category_inventory),
      stringResource(R.string.category_tasks),
    )
  var selectedCategory by remember { mutableStateOf(categories.first()) }
  var rows by remember { mutableIntStateOf(12) }
  var cols by remember { mutableIntStateOf(5) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.dialog_new_sheet_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text(stringResource(R.string.dialog_sheet_name_label)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("new_sheet_name_input"),
        )
        Text(
          text = stringResource(R.string.dialog_sheet_category_label),
          style = MaterialTheme.typography.labelLarge,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(categories.size) { index ->
            val cat = categories[index]
            FilterChip(
              selected = selectedCategory == cat,
              onClick = { selectedCategory = cat },
              label = { Text(cat) },
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("${stringResource(R.string.dialog_rows_label)}: $rows")
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { if (rows > 4) rows -= 2 }) { Text("-") }
            OutlinedButton(onClick = { if (rows < 60) rows += 4 }) { Text("+") }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("${stringResource(R.string.dialog_cols_label)}: $cols")
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { if (cols > 2) cols -= 1 }) { Text("-") }
            OutlinedButton(onClick = { if (cols < 16) cols += 1 }) { Text("+") }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onCreate(title, selectedCategory, rows, cols) },
        modifier = Modifier.testTag("confirm_create_sheet_button"),
      ) {
        Text(stringResource(R.string.btn_create))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel)) }
    },
  )
}

@Composable
private fun RenameWorkbookDialog(
  initialTitle: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var title by remember { mutableStateOf(initialTitle) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.dialog_rename_title)) },
    text = {
      OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("rename_sheet_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(title) },
        modifier = Modifier.testTag("confirm_rename_sheet_button"),
      ) {
        Text(stringResource(R.string.btn_save))
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel)) } },
  )
}

private fun resolveDisplayName(context: android.content.Context, uri: Uri): String {
  context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
    if (nameIdx != -1 && cursor.moveToFirst()) {
      return cursor.getString(nameIdx) ?: "جدول مستورد"
    }
  }
  return uri.lastPathSegment?.substringAfterLast('/') ?: "جدول مستورد"
}
