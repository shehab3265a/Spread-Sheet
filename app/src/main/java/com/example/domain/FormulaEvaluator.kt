package com.example.domain

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/**
 * Pure Kotlin local spreadsheet formula evaluator.
 * Supports cell references (e.g. A1, B12), ranges (e.g. C1:C6),
 * functions SUM, AVG/AVERAGE, COUNT, MIN, MAX, and arithmetic (+, -, *, /, parentheses).
 * Row 1 in formulas maps to 0-based rowIndex 0; column A maps to colIndex 0.
 */
object FormulaEvaluator {
  const val ERROR_SYNTAX = "#خطأ!"
  const val ERROR_CIRCULAR = "#دائري!"
  const val ERROR_DIV_ZERO = "#قسمة/0!"

  fun columnIndexToLetters(index: Int): String {
    if (index < 0) return ""
    var n = index
    val sb = StringBuilder()
    while (n >= 0) {
      sb.append(('A' + (n % 26)))
      n = (n / 26) - 1
    }
    return sb.reverse().toString()
  }

  fun lettersToColumnIndex(letters: String): Int? {
    if (letters.isBlank()) return null
    var result = 0
    for (ch in letters.uppercase()) {
      if (ch !in 'A'..'Z') return null
      result = result * 26 + (ch - 'A' + 1)
    }
    return result - 1
  }

  fun formatCellRef(rowIndex: Int, colIndex: Int): String =
    "${columnIndexToLetters(colIndex)}${rowIndex + 1}"

  fun parseCellRef(token: String): Pair<Int, Int>? {
    val clean = normalizeDigits(token.trim()).uppercase()
    val match = Regex("^([A-Z]+)([1-9][0-9]*)$").matchEntire(clean) ?: return null
    val colIdx = lettersToColumnIndex(match.groupValues[1]) ?: return null
    val rowIdx = match.groupValues[2].toIntOrNull()?.minus(1) ?: return null
    if (rowIdx < 0 || colIdx < 0) return null
    return rowIdx to colIdx
  }

  fun normalizeDigits(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input) {
      when (ch) {
        in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - 0x0660)).toChar())
        in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - 0x06F0)).toChar())
        '\u066B' -> sb.append('.')
        '\u060C' -> sb.append(',')
        else -> sb.append(ch)
      }
    }
    return sb.toString()
  }

  fun evaluateGrid(rawGrid: Map<Pair<Int, Int>, String>): Map<Pair<Int, Int>, String> {
    val cache = mutableMapOf<Pair<Int, Int>, String>()
    for (coord in rawGrid.keys) {
      evaluateCell(coord, rawGrid, cache, mutableSetOf())
    }
    return cache
  }

  fun evaluateSingle(
    coord: Pair<Int, Int>,
    rawGrid: Map<Pair<Int, Int>, String>,
  ): String {
    val cache = mutableMapOf<Pair<Int, Int>, String>()
    return evaluateCell(coord, rawGrid, cache, mutableSetOf())
  }

  private fun evaluateCell(
    coord: Pair<Int, Int>,
    rawGrid: Map<Pair<Int, Int>, String>,
    cache: MutableMap<Pair<Int, Int>, String>,
    visiting: MutableSet<Pair<Int, Int>>,
  ): String {
    cache[coord]?.let { return it }
    val raw = rawGrid[coord]?.trim().orEmpty()
    if (raw.isEmpty()) {
      cache[coord] = ""
      return ""
    }
    if (!raw.startsWith("=")) {
      cache[coord] = raw
      return raw
    }
    if (!visiting.add(coord)) {
      return ERROR_CIRCULAR
    }
    val expr = normalizeDigits(raw.drop(1).trim())
    val result =
      try {
        val value = evalExpression(expr, rawGrid, cache, visiting)
        formatNumber(value)
      } catch (e: FormulaException) {
        e.errorCode
      } catch (_: Exception) {
        ERROR_SYNTAX
      } finally {
        visiting.remove(coord)
      }
    cache[coord] = result
    return result
  }

  fun formatNumber(value: Double): String {
    if (value.isNaN() || value.isInfinite()) return ERROR_SYNTAX
    val roundedLong = value.toLong()
    return if (abs(value - roundedLong.toDouble()) < 1e-9 && abs(value) < 1e14) {
      roundedLong.toString()
    } else {
      BigDecimal.valueOf(value)
        .setScale(4, RoundingMode.HALF_UP)
        .stripTrailingZeros()
        .toPlainString()
    }
  }

  private class FormulaException(val errorCode: String) : RuntimeException(errorCode)

  private fun evalExpression(
    expr: String,
    rawGrid: Map<Pair<Int, Int>, String>,
    cache: MutableMap<Pair<Int, Int>, String>,
    visiting: MutableSet<Pair<Int, Int>>,
  ): Double {
    val parser = Parser(expr, rawGrid, cache, visiting)
    val value = parser.parseExpression()
    parser.skipWhitespace()
    if (!parser.isAtEnd()) throw FormulaException(ERROR_SYNTAX)
    return value
  }

  private class Parser(
    private val input: String,
    private val rawGrid: Map<Pair<Int, Int>, String>,
    private val cache: MutableMap<Pair<Int, Int>, String>,
    private val visiting: MutableSet<Pair<Int, Int>>,
  ) {
    private var pos = 0

    fun isAtEnd(): Boolean = pos >= input.length

    fun skipWhitespace() {
      while (pos < input.length && input[pos].isWhitespace()) pos++
    }

    fun parseExpression(): Double {
      var left = parseTerm()
      while (true) {
        skipWhitespace()
        when {
          match('+') -> left += parseTerm()
          match('-') -> left -= parseTerm()
          else -> return left
        }
      }
    }

    private fun parseTerm(): Double {
      var left = parseFactor()
      while (true) {
        skipWhitespace()
        when {
          match('*') -> left *= parseFactor()
          match('/') -> {
            val divisor = parseFactor()
            if (abs(divisor) < 1e-12) throw FormulaException(ERROR_DIV_ZERO)
            left /= divisor
          }
          else -> return left
        }
      }
    }

    private fun parseFactor(): Double {
      skipWhitespace()
      if (match('+')) return parseFactor()
      if (match('-')) return -parseFactor()
      if (match('(')) {
        val inner = parseExpression()
        skipWhitespace()
        if (!match(')')) throw FormulaException(ERROR_SYNTAX)
        return inner
      }
      if (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) {
        return parseNumber()
      }
      if (pos < input.length && input[pos].isLetter()) {
        val ident = parseIdentifier()
        skipWhitespace()
        if (match('(')) {
          val args = parseFunctionArgs()
          return evaluateFunction(ident.uppercase(), args)
        } else {
          val coord = parseCellRef(ident) ?: throw FormulaException(ERROR_SYNTAX)
          return resolveCellNumeric(coord)
        }
      }
      throw FormulaException(ERROR_SYNTAX)
    }

    private fun parseNumber(): Double {
      val start = pos
      while (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) {
        pos++
      }
      return input.substring(start, pos).toDoubleOrNull() ?: throw FormulaException(ERROR_SYNTAX)
    }

    private fun parseIdentifier(): String {
      val start = pos
      while (pos < input.length && (input[pos].isLetterOrDigit())) {
        pos++
      }
      return input.substring(start, pos)
    }

    private fun parseFunctionArgs(): List<Double> {
      val values = mutableListOf<Double>()
      skipWhitespace()
      if (match(')')) return values

      while (true) {
        skipWhitespace()
        val argText = readBalancedArg()
        val trimmed = argText.trim()
        if (trimmed.contains(':')) {
          val parts = trimmed.split(':')
          if (parts.size != 2) throw FormulaException(ERROR_SYNTAX)
          val startCoord = parseCellRef(parts[0]) ?: throw FormulaException(ERROR_SYNTAX)
          val endCoord = parseCellRef(parts[1]) ?: throw FormulaException(ERROR_SYNTAX)
          val rMin = minOf(startCoord.first, endCoord.first)
          val rMax = maxOf(startCoord.first, endCoord.first)
          val cMin = minOf(startCoord.second, endCoord.second)
          val cMax = maxOf(startCoord.second, endCoord.second)
          for (r in rMin..rMax) {
            for (c in cMin..cMax) {
              val num = resolveRangeCellNumeric(r to c)
              if (num != null) values.add(num)
            }
          }
        } else if (trimmed.isNotEmpty()) {
          val cellRef = parseCellRef(trimmed)
          if (cellRef != null) {
            val num = resolveRangeCellNumeric(cellRef)
            if (num != null) values.add(num)
          } else {
            values.add(evalExpression(trimmed, rawGrid, cache, visiting))
          }
        }
        skipWhitespace()
        if (match(')')) break
        if (!match(',') && !match(';')) throw FormulaException(ERROR_SYNTAX)
      }
      return values
    }

    private fun readBalancedArg(): String {
      val start = pos
      var depth = 0
      while (pos < input.length) {
        val ch = input[pos]
        if (ch == '(') depth++
        else if (ch == ')') {
          if (depth == 0) break
          depth--
        } else if ((ch == ',' || ch == ';') && depth == 0) {
          break
        }
        pos++
      }
      return input.substring(start, pos)
    }

    private fun evaluateFunction(name: String, args: List<Double>): Double {
      return when (name) {
        "SUM" -> args.sum()
        "AVG", "AVERAGE" -> if (args.isEmpty()) 0.0 else args.sum() / args.size
        "COUNT" -> args.size.toDouble()
        "MIN" -> args.minOrNull() ?: 0.0
        "MAX" -> args.maxOrNull() ?: 0.0
        else -> throw FormulaException(ERROR_SYNTAX)
      }
    }

    private fun resolveCellNumeric(coord: Pair<Int, Int>): Double {
      val str = evaluateCell(coord, rawGrid, cache, visiting)
      if (str.startsWith("#")) throw FormulaException(str)
      if (str.isBlank()) return 0.0
      return normalizeDigits(str).toDoubleOrNull() ?: 0.0
    }

    private fun resolveRangeCellNumeric(coord: Pair<Int, Int>): Double? {
      val str = evaluateCell(coord, rawGrid, cache, visiting)
      if (str.startsWith("#")) throw FormulaException(str)
      if (str.isBlank()) return null
      return normalizeDigits(str).toDoubleOrNull()
    }

    private fun match(expected: Char): Boolean {
      if (pos < input.length && input[pos] == expected) {
        pos++
        return true
      }
      return false
    }
  }
}
