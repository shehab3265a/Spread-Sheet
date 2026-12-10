package com.example.data.repository

import com.example.data.local.dao.SpreadsheetDao
import com.example.data.local.entity.CellEntity
import com.example.data.local.entity.ColumnMetaEntity
import com.example.data.local.entity.WorkbookEntity
import com.example.domain.FormulaEvaluator
import com.example.domain.ParsedCsvTable
import kotlinx.coroutines.flow.Flow

enum class SheetTemplate {
  BLANK,
  EXPENSES,
  INVENTORY,
  TASKS,
}

class SpreadsheetRepository(private val dao: SpreadsheetDao) {
  val workbooks: Flow<List<WorkbookEntity>> = dao.observeWorkbooks()

  fun observeWorkbook(workbookId: Long): Flow<WorkbookEntity?> = dao.observeWorkbook(workbookId)

  fun observeColumns(workbookId: Long): Flow<List<ColumnMetaEntity>> =
    dao.observeColumns(workbookId)

  fun observeCells(workbookId: Long): Flow<List<CellEntity>> = dao.observeCells(workbookId)

  suspend fun createBlankWorkbook(
    title: String,
    category: String = "عام",
    rows: Int = 12,
    cols: Int = 5,
  ): Long {
    val safeRows = rows.coerceIn(1, 200)
    val safeCols = cols.coerceIn(1, 26)
    val columns =
      (0 until safeCols).map { idx ->
        ColumnMetaEntity(workbookId = 0L, colIndex = idx, headerTitle = "", widthDp = 124)
      }
    val workbook =
      WorkbookEntity(
        title = title.ifBlank { "جدول بيانات جديد" },
        category = category.ifBlank { "عام" },
        rowCount = safeRows,
        colCount = safeCols,
      )
    return dao.createWorkbookWithData(workbook, columns, emptyList())
  }

  suspend fun createFromTemplate(template: SheetTemplate): Long {
    return when (template) {
      SheetTemplate.BLANK -> createBlankWorkbook("جدول بيانات جديد")
      SheetTemplate.EXPENSES -> {
        val headers = listOf("التاريخ", "البند", "الفئة", "المبلغ")
        val columns =
          headers.mapIndexed { idx, name ->
            ColumnMetaEntity(
              workbookId = 0L,
              colIndex = idx,
              headerTitle = name,
              widthDp = if (idx == 1) 160 else 118,
            )
          }
        val starterCells =
          listOf(
            CellEntity(0L, 0, 0, "01/12"),
            CellEntity(0L, 0, 1, "مشتريات السوبرماركت"),
            CellEntity(0L, 0, 2, "منزل"),
            CellEntity(0L, 0, 3, "650"),
            CellEntity(0L, 1, 0, "03/12"),
            CellEntity(0L, 1, 1, "فاتورة الكهرباء"),
            CellEntity(0L, 1, 2, "فواتير"),
            CellEntity(0L, 1, 3, "420"),
            CellEntity(0L, 2, 0, "05/12"),
            CellEntity(0L, 2, 1, "مواصلات"),
            CellEntity(0L, 2, 2, "تنقل"),
            CellEntity(0L, 2, 3, "180"),
            CellEntity(0L, 4, 1, "الإجمالي", highlightColorKey = "mint"),
            CellEntity(0L, 4, 3, "=SUM(D1:D4)", highlightColorKey = "mint"),
          )
        dao.createWorkbookWithData(
          WorkbookEntity(
            title = "مصاريف الشهر",
            category = "مصاريف",
            rowCount = 12,
            colCount = headers.size,
          ),
          columns,
          starterCells,
        )
      }
      SheetTemplate.INVENTORY -> {
        val headers = listOf("الكود", "الصنف", "الكمية", "السعر", "الإجمالي")
        val columns =
          headers.mapIndexed { idx, name ->
            ColumnMetaEntity(
              workbookId = 0L,
              colIndex = idx,
              headerTitle = name,
              widthDp = if (idx == 1) 160 else 112,
            )
          }
        val starterCells =
          listOf(
            CellEntity(0L, 0, 0, "P-101"),
            CellEntity(0L, 0, 1, "شاحن سريع"),
            CellEntity(0L, 0, 2, "12"),
            CellEntity(0L, 0, 3, "150"),
            CellEntity(0L, 0, 4, "=C1*D1"),
            CellEntity(0L, 1, 0, "P-102"),
            CellEntity(0L, 1, 1, "سماعة بلوتوث"),
            CellEntity(0L, 1, 2, "8"),
            CellEntity(0L, 1, 3, "320"),
            CellEntity(0L, 1, 4, "=C2*D2"),
            CellEntity(0L, 3, 1, "قيمة المخزون", highlightColorKey = "sky"),
            CellEntity(0L, 3, 4, "=SUM(E1:E3)", highlightColorKey = "sky"),
          )
        dao.createWorkbookWithData(
          WorkbookEntity(
            title = "جرد المخزون",
            category = "مخزون",
            rowCount = 12,
            colCount = headers.size,
          ),
          columns,
          starterCells,
        )
      }
      SheetTemplate.TASKS -> {
        val headers = listOf("المهمة", "الأولوية", "الحالة", "الساعات")
        val columns =
          headers.mapIndexed { idx, name ->
            ColumnMetaEntity(
              workbookId = 0L,
              colIndex = idx,
              headerTitle = name,
              widthDp = if (idx == 0) 180 else 116,
            )
          }
        val starterCells =
          listOf(
            CellEntity(0L, 0, 0, "مراجعة الحسابات"),
            CellEntity(0L, 0, 1, "عالية", highlightColorKey = "rose"),
            CellEntity(0L, 0, 2, "قيد التنفيذ"),
            CellEntity(0L, 0, 3, "3"),
            CellEntity(0L, 1, 0, "تحديث قائمة الموردين"),
            CellEntity(0L, 1, 1, "متوسطة", highlightColorKey = "amber"),
            CellEntity(0L, 1, 2, "مكتمل", highlightColorKey = "mint"),
            CellEntity(0L, 1, 3, "2"),
            CellEntity(0L, 3, 0, "مجموع الساعات", highlightColorKey = "mint"),
            CellEntity(0L, 3, 3, "=SUM(D1:D3)", highlightColorKey = "mint"),
          )
        dao.createWorkbookWithData(
          WorkbookEntity(
            title = "جدول المهام",
            category = "مهام",
            rowCount = 12,
            colCount = headers.size,
          ),
          columns,
          starterCells,
        )
      }
    }
  }

  suspend fun importCsvWorkbook(title: String, parsed: ParsedCsvTable): Long {
    val colCount = parsed.headers.size.coerceAtLeast(1)
    val rowCount = parsed.rows.size.coerceAtLeast(8)
    val columns =
      (0 until colCount).map { idx ->
        ColumnMetaEntity(
          workbookId = 0L,
          colIndex = idx,
          headerTitle = parsed.headers.getOrElse(idx) { "" },
          widthDp = 132,
        )
      }
    val cells = mutableListOf<CellEntity>()
    parsed.rows.forEachIndexed { rIdx, row ->
      row.forEachIndexed { cIdx, value ->
        if (value.isNotEmpty()) {
          cells.add(CellEntity(0L, rIdx, cIdx, value))
        }
      }
    }
    return dao.createWorkbookWithData(
      WorkbookEntity(
        title = title.ifBlank { "جدول مستورد" },
        category = "مستورد",
        rowCount = rowCount,
        colCount = colCount,
      ),
      columns,
      cells,
    )
  }

  suspend fun renameWorkbook(workbookId: Long, newTitle: String) {
    val current = dao.getWorkbookOnce(workbookId) ?: return
    val trimmed = newTitle.trim()
    if (trimmed.isEmpty()) return
    dao.updateWorkbook(current.copy(title = trimmed, updatedAt = System.currentTimeMillis()))
  }

  suspend fun duplicateWorkbook(workbookId: Long): Long? {
    val current = dao.getWorkbookOnce(workbookId) ?: return null
    val cols = dao.getColumnsOnce(workbookId)
    val cells = dao.getCellsOnce(workbookId)
    val now = System.currentTimeMillis()
    return dao.createWorkbookWithData(
      current.copy(
        id = 0L,
        title = "${current.title} (نسخة)",
        createdAt = now,
        updatedAt = now,
      ),
      cols.map { it.copy(id = 0L, workbookId = 0L) },
      cells.map { it.copy(workbookId = 0L) },
    )
  }

  suspend fun deleteWorkbook(workbookId: Long) {
    dao.deleteWorkbookById(workbookId)
  }

  suspend fun updateCell(
    workbookId: Long,
    rowIndex: Int,
    colIndex: Int,
    rawValue: String,
    highlightColorKey: String? = null,
    preserveColor: Boolean = true,
  ) {
    val existing =
      dao.getCellsOnce(workbookId).firstOrNull { it.rowIndex == rowIndex && it.colIndex == colIndex }
    val finalColor = if (preserveColor) existing?.highlightColorKey else highlightColorKey
    if (rawValue.isEmpty() && finalColor == null) {
      dao.deleteCell(workbookId, rowIndex, colIndex)
    } else {
      dao.upsertCell(
        CellEntity(
          workbookId = workbookId,
          rowIndex = rowIndex,
          colIndex = colIndex,
          rawValue = rawValue,
          highlightColorKey = finalColor,
        )
      )
    }
    dao.touchWorkbook(workbookId)
  }

  suspend fun updateCellColor(
    workbookId: Long,
    rowIndex: Int,
    colIndex: Int,
    colorKey: String?,
  ) {
    val existing =
      dao.getCellsOnce(workbookId).firstOrNull { it.rowIndex == rowIndex && it.colIndex == colIndex }
    val raw = existing?.rawValue.orEmpty()
    if (raw.isEmpty() && colorKey == null) {
      dao.deleteCell(workbookId, rowIndex, colIndex)
    } else {
      dao.upsertCell(
        CellEntity(
          workbookId = workbookId,
          rowIndex = rowIndex,
          colIndex = colIndex,
          rawValue = raw,
          highlightColorKey = colorKey,
        )
      )
    }
    dao.touchWorkbook(workbookId)
  }

  suspend fun addRow(workbookId: Long) {
    val wb = dao.getWorkbookOnce(workbookId) ?: return
    dao.updateWorkbook(
      wb.copy(rowCount = wb.rowCount + 1, updatedAt = System.currentTimeMillis())
    )
  }

  suspend fun deleteRow(workbookId: Long, rowIndex: Int): Boolean {
    val wb = dao.getWorkbookOnce(workbookId) ?: return false
    if (wb.rowCount <= 1) return false
    val cells = dao.getCellsOnce(workbookId)
    val shifted =
      cells.mapNotNull { cell ->
        when {
          cell.rowIndex == rowIndex -> null
          cell.rowIndex > rowIndex -> cell.copy(rowIndex = cell.rowIndex - 1)
          else -> cell
        }
      }
    val cols = dao.getColumnsOnce(workbookId)
    dao.replaceWorkbookColumnsAndCells(
      wb.copy(rowCount = wb.rowCount - 1, updatedAt = System.currentTimeMillis()),
      cols,
      shifted,
    )
    return true
  }

  suspend fun addColumn(workbookId: Long) {
    val wb = dao.getWorkbookOnce(workbookId) ?: return
    val newIdx = wb.colCount
    dao.upsertColumn(
      ColumnMetaEntity(workbookId = workbookId, colIndex = newIdx, headerTitle = "", widthDp = 124)
    )
    dao.updateWorkbook(
      wb.copy(colCount = wb.colCount + 1, updatedAt = System.currentTimeMillis())
    )
  }

  suspend fun deleteColumn(workbookId: Long, colIndex: Int): Boolean {
    val wb = dao.getWorkbookOnce(workbookId) ?: return false
    if (wb.colCount <= 1) return false
    val cols =
      dao.getColumnsOnce(workbookId)
        .filter { it.colIndex != colIndex }
        .sortedBy { it.colIndex }
        .mapIndexed { idx, col -> col.copy(colIndex = idx) }
    val cells =
      dao.getCellsOnce(workbookId).mapNotNull { cell ->
        when {
          cell.colIndex == colIndex -> null
          cell.colIndex > colIndex -> cell.copy(colIndex = cell.colIndex - 1)
          else -> cell
        }
      }
    dao.replaceWorkbookColumnsAndCells(
      wb.copy(colCount = wb.colCount - 1, updatedAt = System.currentTimeMillis()),
      cols,
      cells,
    )
    return true
  }

  suspend fun updateColumnMeta(
    workbookId: Long,
    colIndex: Int,
    headerTitle: String,
    widthDp: Int,
  ) {
    val cols = dao.getColumnsOnce(workbookId)
    val existing = cols.firstOrNull { it.colIndex == colIndex }
    val updated =
      existing?.copy(headerTitle = headerTitle.trim(), widthDp = widthDp.coerceIn(84, 260))
        ?: ColumnMetaEntity(
          workbookId = workbookId,
          colIndex = colIndex,
          headerTitle = headerTitle.trim(),
          widthDp = widthDp.coerceIn(84, 260),
        )
    dao.upsertColumn(updated)
    dao.touchWorkbook(workbookId)
  }

  suspend fun sortByColumn(
    workbookId: Long,
    colIndex: Int,
    ascending: Boolean,
  ) {
    val wb = dao.getWorkbookOnce(workbookId) ?: return
    val cells = dao.getCellsOnce(workbookId)
    val rawMap = cells.associate { (it.rowIndex to it.colIndex) to it.rawValue }
    val evaluated = FormulaEvaluator.evaluateGrid(rawMap)

    val cellsByRow = cells.groupBy { it.rowIndex }
    val nonEmptyRows = (0 until wb.rowCount).filter { r ->
      cellsByRow[r]?.any { it.rawValue.isNotBlank() || it.highlightColorKey != null } == true
    }
    if (nonEmptyRows.size <= 1) return

    val sortedRowIndices =
      nonEmptyRows.sortedWith { r1, r2 ->
        val v1 = FormulaEvaluator.normalizeDigits(evaluated[r1 to colIndex].orEmpty().trim())
        val v2 = FormulaEvaluator.normalizeDigits(evaluated[r2 to colIndex].orEmpty().trim())
        val n1 = v1.toDoubleOrNull()
        val n2 = v2.toDoubleOrNull()
        val cmp =
          when {
            v1.isEmpty() && v2.isEmpty() -> 0
            v1.isEmpty() -> 1
            v2.isEmpty() -> -1
            n1 != null && n2 != null -> n1.compareTo(n2)
            else -> v1.compareTo(v2, ignoreCase = true)
          }
        if (ascending) cmp else -cmp
      }

    // Keep trailing empty rows after sorted non-empty rows
    val newCells = mutableListOf<CellEntity>()
    sortedRowIndices.forEachIndexed { targetRowIdx, sourceRowIdx ->
      cellsByRow[sourceRowIdx]?.forEach { cell ->
        newCells.add(cell.copy(rowIndex = targetRowIdx))
      }
    }
    dao.replaceWorkbookCells(workbookId, newCells)
  }
}
