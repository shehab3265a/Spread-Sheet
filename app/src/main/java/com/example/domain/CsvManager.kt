package com.example.domain

import com.example.data.local.entity.ColumnMetaEntity
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets

data class ParsedCsvTable(
  val headers: List<String>,
  val rows: List<List<String>>,
)

object CsvManager {
  private val UTF8_BOM = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())

  fun exportToCsvString(
    columns: List<ColumnMetaEntity>,
    rowCount: Int,
    colCount: Int,
    evaluatedValues: Map<Pair<Int, Int>, String>,
  ): String {
    val sb = StringBuilder()
    val hasAnyHeader = columns.any { it.headerTitle.isNotBlank() }
    if (hasAnyHeader) {
      val headerRow =
        (0 until colCount).map { colIdx ->
          val title = columns.firstOrNull { it.colIndex == colIdx }?.headerTitle.orEmpty()
          title.ifBlank { FormulaEvaluator.columnIndexToLetters(colIdx) }
        }
      sb.append(headerRow.joinToString(",") { escapeCsvField(it) })
      sb.append("\r\n")
    }

    // Trim trailing completely empty rows for clean export, keeping at least 1 row
    var lastNonEmptyRow = 0
    for (r in 0 until rowCount) {
      for (c in 0 until colCount) {
        if (!evaluatedValues[r to c].isNullOrBlank()) {
          lastNonEmptyRow = r
        }
      }
    }

    for (r in 0..lastNonEmptyRow) {
      val rowValues = (0 until colCount).map { c -> evaluatedValues[r to c].orEmpty() }
      sb.append(rowValues.joinToString(",") { escapeCsvField(it) })
      if (r < lastNonEmptyRow) sb.append("\r\n")
    }
    return sb.toString()
  }

  fun writeCsvWithBom(outputStream: OutputStream, csvContent: String) {
    outputStream.write(UTF8_BOM)
    outputStream.write(csvContent.toByteArray(StandardCharsets.UTF_8))
    outputStream.flush()
  }

  fun readCsvStream(inputStream: InputStream): ParsedCsvTable {
    val text = inputStream.readBytes().toString(StandardCharsets.UTF_8).removePrefix("\uFEFF")
    return parseCsv(text)
  }

  fun parseCsv(input: String): ParsedCsvTable {
    val clean = input.removePrefix("\uFEFF")
    if (clean.isBlank()) {
      return ParsedCsvTable(headers = listOf("العمود 1"), rows = listOf(listOf("")))
    }

    val allRows = mutableListOf<List<String>>()
    val currentRow = mutableListOf<String>()
    val field = StringBuilder()
    var inQuotes = false
    var i = 0

    while (i < clean.length) {
      val ch = clean[i]
      if (inQuotes) {
        if (ch == '"') {
          if (i + 1 < clean.length && clean[i + 1] == '"') {
            field.append('"')
            i++
          } else {
            inQuotes = false
          }
        } else {
          field.append(ch)
        }
      } else {
        when (ch) {
          '"' -> inQuotes = true
          ',' -> {
            currentRow.add(field.toString())
            field.clear()
          }
          '\r' -> {
            if (i + 1 < clean.length && clean[i + 1] == '\n') i++
            currentRow.add(field.toString())
            field.clear()
            allRows.add(currentRow.toList())
            currentRow.clear()
          }
          '\n' -> {
            currentRow.add(field.toString())
            field.clear()
            allRows.add(currentRow.toList())
            currentRow.clear()
          }
          else -> field.append(ch)
        }
      }
      i++
    }

    if (field.isNotEmpty() || currentRow.isNotEmpty()) {
      currentRow.add(field.toString())
      allRows.add(currentRow.toList())
    }

    val nonEmptyRows = allRows.filter { row -> row.any { it.isNotEmpty() } }
    if (nonEmptyRows.isEmpty()) {
      return ParsedCsvTable(headers = listOf("العمود 1"), rows = listOf(listOf("")))
    }

    val maxCols = nonEmptyRows.maxOf { it.size }.coerceAtLeast(1)
    val firstRow = nonEmptyRows.first()
    val looksLikeHeader = firstRow.all { it.trim().toDoubleOrNull() == null } && nonEmptyRows.size > 1
    val headers =
      if (looksLikeHeader) {
        List(maxCols) { idx -> firstRow.getOrElse(idx) { "" }.trim() }
      } else {
        List(maxCols) { "" }
      }
    val dataRows =
      (if (looksLikeHeader) nonEmptyRows.drop(1) else nonEmptyRows).map { row ->
        List(maxCols) { idx -> row.getOrElse(idx) { "" } }
      }

    return ParsedCsvTable(
      headers = headers,
      rows = dataRows.ifEmpty { listOf(List(maxCols) { "" }) },
    )
  }

  private fun escapeCsvField(value: String): String {
    val needsQuotes =
      value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
    return if (needsQuotes) {
      "\"${value.replace("\"", "\"\"")}\""
    } else {
      value
    }
  }
}
