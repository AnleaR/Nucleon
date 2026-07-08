package org.nucleon.api.text

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/**
 * Текстовые утилиты: форматирование чисел, дат, длительностей и русская
 * плюрализация. Все функции чистые (без Bukkit и без состояния).
 */

private fun decimalSymbols(): DecimalFormatSymbols =
    DecimalFormatSymbols(Locale.ENGLISH).apply {
        // Российский формат: тысячи через точку, десятичная часть через запятую.
        decimalSeparator = ','
        groupingSeparator = '.'
    }

/**
 * Глобальный паттерн форматирования чисел по умолчанию.
 * Задаётся ядром Nucleon из `config.yml` при включении; его использует
 * [formatNumber] без явного паттерна.
 */
@Volatile
var defaultNumberPattern: String = "#,##0.##"

/**
 * Форматирует число **глобальным** паттерном из конфига Nucleon
 * ([defaultNumberPattern]).
 *
 * Пример (дефолт): `formatNumber(1234567.5)` → `"1.234.567,5"`.
 */
fun formatNumber(number: Number): String = formatNumber(number, defaultNumberPattern)

/**
 * Форматирует число заданным паттерном [DecimalFormat] в российском формате
 * (разделитель тысяч `.`, десятичный `,`). Целые типы — без дробной части.
 */
fun formatNumber(number: Number, pattern: String): String {
    val format = DecimalFormat(pattern, decimalSymbols())
    return when (number) {
        is Long, is Int, is Short, is Byte -> format.format(number.toLong())
        else -> format.format(number.toDouble())
    }
}

/**
 * Форматирует момент времени (в миллисекундах эпохи) по [pattern] и [zone].
 * Использует современный `java.time` (не легаси `SimpleDateFormat`).
 *
 * @param epochMillis миллисекунды с 1970-01-01T00:00:00Z
 * @param pattern паттерн [DateTimeFormatter], по умолчанию `HH:mm dd.MM.yyyy`
 * @param zone временная зона, по умолчанию системная
 */
fun formatDate(
    epochMillis: Long,
    pattern: String = "HH:mm dd.MM.yyyy",
    zone: ZoneId = ZoneId.systemDefault(),
): String = DateTimeFormatter.ofPattern(pattern).withZone(zone).format(Instant.ofEpochMilli(epochMillis))

/** Единицы длительности от больших к меньшим: (секунд в единице → подпись). */
private val durationUnits: List<Pair<Long, String>> = listOf(
    2592000L to "мес.",
    604800L to "нед.",
    86400L to "дн.",
    3600L to "ч.",
    60L to "мин.",
    1L to "сек.",
)

/**
 * Человекочитаемая длительность из секунд.
 *
 * - при [full] = `true` — все ненулевые единицы: `formatDuration(90061)` → `"1 дн. 1 ч. 1 мин. 1 сек."`;
 * - при [full] = `false` — только самая крупная: `formatDuration(90061, full = false)` → `"1 дн."`.
 *
 * Отрицательное значение (например сентинелы `-1`/`-2`) даёт `"∞"`.
 */
fun formatDuration(seconds: Long, full: Boolean = true): String {
    if (seconds < 0) return "∞"
    if (seconds == 0L) return "0 сек."

    if (!full) {
        val (unit, label) = durationUnits.first { seconds >= it.first }
        return "${seconds / unit} $label"
    }

    var remaining = seconds
    val parts = ArrayList<String>()
    for ((unit, label) in durationUnits) {
        if (remaining >= unit) {
            val value = remaining / unit
            parts += "$value $label"
            remaining -= value * unit
        }
    }
    return parts.joinToString(" ")
}

/**
 * Русская плюрализация: выбирает нужную форму слова по числу [number].
 *
 * Пример: `pluralize(n, "люм", "люма", "люмов")` →
 * 1 → «люм», 2–4 → «люма», 5–20/0 → «люмов» (по правилам русского языка).
 *
 * @param one форма для 1 (день, люм)
 * @param few форма для 2–4 (дня, люма)
 * @param many форма для 0, 5–20 и т.д. (дней, люмов)
 */
fun pluralize(number: Long, one: String, few: String, many: String): String {
    val n = abs(number)
    val mod100 = n % 100
    val mod10 = n % 10
    return when {
        mod100 in 11..14 -> many
        mod10 == 1L -> one
        mod10 in 2..4 -> few
        else -> many
    }
}

/**
 * Число вместе с правильной формой слова: `withPlural(5, "люм", "люма", "люмов")`
 * → `"5 люмов"`.
 */
fun withPlural(number: Long, one: String, few: String, many: String): String =
    "$number ${pluralize(number, one, few, many)}"
