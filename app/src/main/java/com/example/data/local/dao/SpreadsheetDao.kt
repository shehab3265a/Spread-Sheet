package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.CellEntity
import com.example.data.local.entity.ColumnMetaEntity
import com.example.data.local.entity.WorkbookEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SpreadsheetDao {
  @Query("SELECT * FROM workbooks ORDER BY updatedAt DESC")
  fun observeWorkbooks(): Flow<List<WorkbookEntity>>

  @Query("SELECT * FROM workbooks WHERE id = :workbookId")
  fun observeWorkbook(workbookId: Long): Flow<WorkbookEntity?>

  @Query("SELECT * FROM column_meta WHERE workbookId = :workbookId ORDER BY colIndex ASC")
  fun observeColumns(workbookId: Long): Flow<List<ColumnMetaEntity>>

  @Query("SELECT * FROM cells WHERE workbookId = :workbookId")
  fun observeCells(workbookId: Long): Flow<List<CellEntity>>

  @Query("SELECT * FROM workbooks WHERE id = :workbookId")
  suspend fun getWorkbookOnce(workbookId: Long): WorkbookEntity?

  @Query("SELECT * FROM column_meta WHERE workbookId = :workbookId ORDER BY colIndex ASC")
  suspend fun getColumnsOnce(workbookId: Long): List<ColumnMetaEntity>

  @Query("SELECT * FROM cells WHERE workbookId = :workbookId")
  suspend fun getCellsOnce(workbookId: Long): List<CellEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertWorkbook(workbook: WorkbookEntity): Long

  @Update suspend fun updateWorkbook(workbook: WorkbookEntity)

  @Query("UPDATE workbooks SET updatedAt = :updatedAt WHERE id = :workbookId")
  suspend fun touchWorkbook(workbookId: Long, updatedAt: Long = System.currentTimeMillis())

  @Query("DELETE FROM workbooks WHERE id = :workbookId")
  suspend fun deleteWorkbookById(workbookId: Long)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertColumns(columns: List<ColumnMetaEntity>)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertColumn(column: ColumnMetaEntity)

  @Query("DELETE FROM column_meta WHERE workbookId = :workbookId")
  suspend fun deleteColumnsForWorkbook(workbookId: Long)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCell(cell: CellEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCells(cells: List<CellEntity>)

  @Query(
    "DELETE FROM cells WHERE workbookId = :workbookId AND rowIndex = :rowIndex AND colIndex = :colIndex"
  )
  suspend fun deleteCell(workbookId: Long, rowIndex: Int, colIndex: Int)

  @Query("DELETE FROM cells WHERE workbookId = :workbookId")
  suspend fun deleteCellsForWorkbook(workbookId: Long)

  @Transaction
  suspend fun replaceWorkbookCells(workbookId: Long, newCells: List<CellEntity>) {
    deleteCellsForWorkbook(workbookId)
    if (newCells.isNotEmpty()) {
      upsertCells(newCells)
    }
    touchWorkbook(workbookId)
  }

  @Transaction
  suspend fun replaceWorkbookColumnsAndCells(
    workbook: WorkbookEntity,
    columns: List<ColumnMetaEntity>,
    cells: List<CellEntity>,
  ) {
    updateWorkbook(workbook)
    deleteColumnsForWorkbook(workbook.id)
    if (columns.isNotEmpty()) {
      insertColumns(columns)
    }
    deleteCellsForWorkbook(workbook.id)
    if (cells.isNotEmpty()) {
      upsertCells(cells)
    }
  }

  @Transaction
  suspend fun createWorkbookWithData(
    workbook: WorkbookEntity,
    columns: List<ColumnMetaEntity>,
    cells: List<CellEntity>,
  ): Long {
    val newId = insertWorkbook(workbook)
    if (columns.isNotEmpty()) {
      insertColumns(columns.map { it.copy(workbookId = newId) })
    }
    if (cells.isNotEmpty()) {
      upsertCells(cells.map { it.copy(workbookId = newId) })
    }
    return newId
  }
}
