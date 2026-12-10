package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "workbooks")
data class WorkbookEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val title: String,
  val category: String,
  val rowCount: Int,
  val colCount: Int,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "column_meta",
  foreignKeys =
    [
      ForeignKey(
        entity = WorkbookEntity::class,
        parentColumns = ["id"],
        childColumns = ["workbookId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index("workbookId")],
)
data class ColumnMetaEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val workbookId: Long,
  val colIndex: Int,
  val headerTitle: String = "",
  val widthDp: Int = 128,
)

@Entity(
  tableName = "cells",
  primaryKeys = ["workbookId", "rowIndex", "colIndex"],
  foreignKeys =
    [
      ForeignKey(
        entity = WorkbookEntity::class,
        parentColumns = ["id"],
        childColumns = ["workbookId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index("workbookId")],
)
data class CellEntity(
  val workbookId: Long,
  val rowIndex: Int,
  val colIndex: Int,
  val rawValue: String = "",
  val highlightColorKey: String? = null,
)
