package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToLong

data class IndianState(val code: String, val name: String)

object IndianFormatters {

    val INDIAN_STATES: List<IndianState> = listOf(
        IndianState("01", "Jammu & Kashmir"),
        IndianState("02", "Himachal Pradesh"),
        IndianState("03", "Punjab"),
        IndianState("04", "Chandigarh"),
        IndianState("05", "Uttarakhand"),
        IndianState("06", "Haryana"),
        IndianState("07", "Delhi"),
        IndianState("08", "Rajasthan"),
        IndianState("09", "Uttar Pradesh"),
        IndianState("10", "Bihar"),
        IndianState("11", "Sikkim"),
        IndianState("12", "Arunachal Pradesh"),
        IndianState("13", "Nagaland"),
        IndianState("14", "Manipur"),
        IndianState("15", "Mizoram"),
        IndianState("16", "Tripura"),
        IndianState("17", "Meghalaya"),
        IndianState("18", "Assam"),
        IndianState("19", "West Bengal"),
        IndianState("20", "Jharkhand"),
        IndianState("21", "Odisha"),
        IndianState("22", "Chhattisgarh"),
        IndianState("23", "Madhya Pradesh"),
        IndianState("24", "Gujarat"),
        IndianState("26", "Dadra & Nagar Haveli and Daman & Diu"),
        IndianState("27", "Maharashtra"),
        IndianState("29", "Karnataka"),
        IndianState("30", "Goa"),
        IndianState("31", "Lakshadweep"),
        IndianState("32", "Kerala"),
        IndianState("33", "Tamil Nadu"),
        IndianState("34", "Puducherry"),
        IndianState("35", "Andaman & Nicobar Islands"),
        IndianState("36", "Telangana"),
        IndianState("37", "Andhra Pradesh"),
        IndianState("38", "Ladakh")
    )

    fun stateCodeFor(stateName: String): String {
        return INDIAN_STATES.firstOrNull {
            it.name.equals(stateName.trim(), ignoreCase = true)
        }?.code ?: "08"
    }

    /** Round monetary values cleanly to 2 decimal places (paise). */
    fun round2(value: Double): Double {
        if (value.isNaN() || value.isInfinite()) return 0.0
        return (value * 100.0).roundToLong() / 100.0
    }

    /** Formats a number using the Indian numbering system: 12,34,567.89 */
    fun formatIndianNumber(value: Double, decimals: Int = 2): String {
        val safe = if (value.isNaN() || value.isInfinite()) 0.0 else value
        val negative = safe < -0.0001
        val absVal = abs(safe)
        val formatted = String.format(Locale.US, "%.${decimals}f", absVal)
        val parts = formatted.split(".")
        val intPart = parts[0]
        val decPart = if (parts.size > 1 && decimals > 0) ".${parts[1]}" else ""

        val grouped = if (intPart.length <= 3) {
            intPart
        } else {
            val last3 = intPart.takeLast(3)
            val remaining = intPart.dropLast(3)
            val sb = StringBuilder()
            var count = 0
            for (i in remaining.length - 1 downTo 0) {
                sb.append(remaining[i])
                count++
                if (count == 2 && i != 0) {
                    sb.append(',')
                    count = 0
                }
            }
            sb.reverse().append(',').append(last3).toString()
        }
        return (if (negative) "-" else "") + grouped + decPart
    }

    /** Formats amount as Indian Rupees: ₹1,25,450.00 or -₹4,200.00 */
    fun formatInr(value: Double, decimals: Int = 2): String {
        val safe = if (value.isNaN() || value.isInfinite()) 0.0 else value
        val negative = safe < -0.004
        val prefix = if (negative) "-₹" else "₹"
        return prefix + formatIndianNumber(abs(safe), decimals)
    }

    /** Compact Indian currency for charts/small chips (e.g. ₹1.45L, ₹24.5K). */
    fun formatInrCompact(value: Double): String {
        val safe = if (value.isNaN() || value.isInfinite()) 0.0 else value
        val sign = if (safe < -0.004) "-" else ""
        val a = abs(safe)
        return when {
            a >= 10_000_000.0 -> "${sign}₹${String.format(Locale.US, "%.2f", a / 10_000_000.0)}Cr"
            a >= 100_000.0 -> "${sign}₹${String.format(Locale.US, "%.2f", a / 100_000.0)}L"
            a >= 1_000.0 -> "${sign}₹${String.format(Locale.US, "%.1f", a / 1_000.0)}K"
            else -> "${sign}₹${String.format(Locale.US, "%.0f", a)}"
        }
    }

    /** Formats decimal quantity without ugly trailing zeros (e.g. 12.5 or 10). */
    fun formatQty(qty: Double): String {
        val rounded = (qty * 1000.0).roundToLong() / 1000.0
        return if (rounded == rounded.toLong().toDouble()) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.US, "%.3f", rounded).trimEnd('0').trimEnd('.')
        }
    }

    // ---- Date helpers (minSdk 24 safe, ISO YYYY-MM-DD internal <-> DD-MM-YYYY display) ----

    fun todayIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    fun isoToDisplay(iso: String): String {
        val parts = iso.trim().split("-")
        return if (parts.size == 3 && parts[0].length == 4) {
            "${parts[2]}-${parts[1]}-${parts[0]}"
        } else {
            iso
        }
    }

    fun displayToIso(display: String): String? {
        val clean = display.trim().replace("/", "-")
        val parts = clean.split("-")
        if (parts.size != 3) return null
        return if (parts[0].length == 4) {
            // Already ISO YYYY-MM-DD
            val y = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val d = parts[2].toIntOrNull() ?: return null
            if (isValidYmd(y, m, d)) String.format(Locale.US, "%04d-%02d-%02d", y, m, d) else null
        } else {
            // DD-MM-YYYY
            val d = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val y = parts[2].toIntOrNull() ?: return null
            if (isValidYmd(y, m, d)) String.format(Locale.US, "%04d-%02d-%02d", y, m, d) else null
        }
    }

    private fun isValidYmd(year: Int, month: Int, day: Int): Boolean {
        if (year !in 1990..2100 || month !in 1..12) return false
        val maxDay = daysInMonth(year, month)
        return day in 1..maxDay
    }

    fun daysInMonth(year: Int, month: Int): Int {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        cal.clear()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, month - 1)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun daysInMonthFromKey(monthKey: String): Int {
        val parts = monthKey.split("-")
        if (parts.size != 2) return 30
        val y = parts[0].toIntOrNull() ?: return 30
        val m = parts[1].toIntOrNull() ?: return 30
        return daysInMonth(y, m)
    }

    fun monthKeyOf(iso: String): String = if (iso.length >= 7) iso.substring(0, 7) else ""

    fun monthLabelOf(monthKey: String): String {
        val parts = monthKey.split("-")
        if (parts.size != 2) return monthKey
        val y = parts[0]
        val m = parts[1].toIntOrNull() ?: return monthKey
        val names = listOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
        )
        return if (m in 1..12) "${names[m - 1]} $y" else monthKey
    }

    fun daysBetweenIso(fromIso: String, toIso: String): Int {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return try {
            val d1 = sdf.parse(fromIso)?.time ?: return 0
            val d2 = sdf.parse(toIso)?.time ?: return 0
            ((d2 - d1) / 86_400_000L).toInt()
        } catch (_: Exception) {
            0
        }
    }

    fun addDaysToIso(baseIso: String, deltaDays: Int): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return try {
            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            cal.time = sdf.parse(baseIso) ?: Date()
            cal.add(Calendar.DAY_OF_MONTH, deltaDays)
            sdf.format(cal.time)
        } catch (_: Exception) {
            baseIso
        }
    }

    /** Indian Financial Year runs April 1 to March 31, e.g., 2026-27 */
    fun financialYearForIso(iso: String): String {
        val parts = iso.split("-")
        if (parts.size < 2) return "2026-27"
        val year = parts[0].toIntOrNull() ?: 2026
        val month = parts[1].toIntOrNull() ?: 4
        return if (month >= 4) {
            "$year-${(year + 1).toString().takeLast(2)}"
        } else {
            "${year - 1}-${year.toString().takeLast(2)}"
        }
    }
}
