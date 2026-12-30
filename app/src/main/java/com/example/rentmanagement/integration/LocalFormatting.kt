package com.example.rentmanagement.integration

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale

object LocalFormatting {
    private val indianLocale = Locale("en", "IN")
    private val dateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", indianLocale)

    fun rupees(minorUnits: Long): String {
        val formatter = NumberFormat.getCurrencyInstance(indianLocale).apply {
            currency = Currency.getInstance("INR")
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return formatter.format(BigDecimal.valueOf(minorUnits, 2))
    }

    fun parseRupees(value: String): Long =
        BigDecimal(value.replace(",", "").trim())
            .setScale(2, RoundingMode.UNNECESSARY)
            .movePointRight(2)
            .longValueExact()

    fun rupeeInput(minorUnits: Long): String = BigDecimal.valueOf(minorUnits, 2).toPlainString()

    fun date(value: LocalDate): String = value.format(dateFormatter)

    fun parseCsvCell(value: String): String =
        "\"${value.replace("\"", "\"\"")}\""

    fun csvRow(values: Iterable<Any?>): String =
        values.joinToString(",") { parseCsvCell(it?.toString().orEmpty()) }
}
