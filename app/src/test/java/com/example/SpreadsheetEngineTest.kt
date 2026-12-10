package com.example

import com.example.data.local.entity.ColumnMetaEntity
import com.example.domain.CsvManager
import com.example.domain.FormulaEvaluator
import org.junit.Assert.assertEquals
import org.junit.Test

class SpreadsheetEngineTest {

  @Test
  fun evaluatesSumAvgMinMaxCountAndArithmetic() {
    val raw =
      mapOf(
        (0 to 0) to "10",
        (1 to 0) to "20",
        (2 to 0) to "30",
        (3 to 0) to "=SUM(A1:A3)",
        (4 to 0) to "=AVG(A1:A3)",
        (5 to 0) to "=MAX(A1:A3)-MIN(A1:A3)",
        (6 to 0) to "=COUNT(A1:A3)",
        (7 to 0) to "=(A1+A2)*2",
      )
    val evaluated = FormulaEvaluator.evaluateGrid(raw)

    assertEquals("60", evaluated[3 to 0])
    assertEquals("20", evaluated[4 to 0])
    assertEquals("20", evaluated[5 to 0])
    assertEquals("3", evaluated[6 to 0])
    assertEquals("60", evaluated[7 to 0])
  }

  @Test
  fun detectsCircularReferencesAndDivisionByZero() {
    val raw =
      mapOf(
        (0 to 0) to "=B1",
        (0 to 1) to "=A1",
        (1 to 0) to "10",
        (1 to 1) to "0",
        (1 to 2) to "=A2/B2",
      )
    val evaluated = FormulaEvaluator.evaluateGrid(raw)

    assertEquals(FormulaEvaluator.ERROR_CIRCULAR, evaluated[0 to 0])
    assertEquals(FormulaEvaluator.ERROR_DIV_ZERO, evaluated[1 to 2])
  }

  @Test
  fun normalizesArabicIndicDigitsInFormulas() {
    val raw =
      mapOf(
        (0 to 0) to "١٥٠",
        (1 to 0) to "٢٥٠",
        (2 to 0) to "=SUM(A1:A2)",
      )
    val evaluated = FormulaEvaluator.evaluateGrid(raw)
    assertEquals("400", evaluated[2 to 0])
  }

  @Test
  fun exportsAndParsesArabicCsvWithQuotedFields() {
    val cols =
      listOf(
        ColumnMetaEntity(workbookId = 1, colIndex = 0, headerTitle = "البند"),
        ColumnMetaEntity(workbookId = 1, colIndex = 1, headerTitle = "المبلغ"),
      )
    val values =
      mapOf(
        (0 to 0) to "فاتورة، كهرباء",
        (0 to 1) to "420",
        (1 to 0) to "ملاحظة \"مهمة\"",
        (1 to 1) to "180",
      )
    val csv = CsvManager.exportToCsvString(cols, rowCount = 4, colCount = 2, evaluatedValues = values)
    val parsed = CsvManager.parseCsv(csv)

    assertEquals(listOf("البند", "المبلغ"), parsed.headers)
    assertEquals(2, parsed.rows.size)
    assertEquals("فاتورة، كهرباء", parsed.rows[0][0])
    assertEquals("420", parsed.rows[0][1])
    assertEquals("ملاحظة \"مهمة\"", parsed.rows[1][0])
  }
}
