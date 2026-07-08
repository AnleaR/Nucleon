package org.nucleon.api.util

import kotlin.random.Random

/**
 * Помощники по вероятностям.
 *
 * Простые диапазоны в Kotlin уже есть из коробки — свои обёртки не нужны:
 * ```
 * (0..100).random()     // Int 0..100 включительно
 * (1..6).random()       // бросок кубика
 * Random.nextDouble()   // Double [0.0, 1.0)
 * Random.nextBoolean()  // 50/50
 * list.random()         // случайный элемент
 * ```
 * Здесь — то, чего в stdlib нет: «сработал ли шанс» и взвешенный выбор
 * из набора (рандом с шансами, где сумма шансов не обязана быть 100).
 */

/**
 * `true` с вероятностью [percent] процентов, где [percent] в диапазоне 0..100.
 *
 * Пример: `percentChance(30.0)` — сработает примерно в 30% случаев.
 * Значения ≤ 0 всегда дают `false`, ≥ 100 — всегда `true`.
 */
fun percentChance(percent: Double): Boolean {
    if (percent <= 0.0) return false
    if (percent >= 100.0) return true
    return Random.nextDouble(0.0, 100.0) < percent
}

/**
 * `true` с вероятностью [probability] из диапазона 0.0..1.0.
 *
 * Пример: `chance(0.3)` — сработает примерно в 30% случаев.
 * Значения ≤ 0 всегда дают `false`, ≥ 1 — всегда `true`.
 */
fun chance(probability: Double): Boolean {
    if (probability <= 0.0) return false
    if (probability >= 1.0) return true
    return Random.nextDouble() < probability
}

/**
 * Взвешенный выбор **ровно одного** элемента из набора.
 *
 * На вход — карта `элемент → шанс`, где шанс работает как **относительный вес**:
 * сумма шансов не обязана быть 100. Например для `{меч→50, яблоко→10, алмаз→1}`
 * меч выпадает с вероятностью 50/61, а алмаз — 1/61, но что-то одно выпадет всегда.
 *
 * Элементы с шансом ≤ 0 игнорируются (никогда не выпадут).
 *
 * @throws IllegalArgumentException если набор пуст или все шансы ≤ 0
 *         (не из чего выбирать). Нужен мягкий вариант — см. [weightedPickOrNull].
 */
fun <T> weightedPick(chances: Map<T, Double>): T =
    weightedPickOrNull(chances)
        ?: throw IllegalArgumentException(
            "Не из чего выбирать: набор пуст или все шансы ≤ 0 ($chances)",
        )

/**
 * То же, что [weightedPick], но вернёт `null`, если набор пуст или все шансы ≤ 0,
 * вместо исключения.
 */
fun <T> weightedPickOrNull(chances: Map<T, Double>): T? {
    var total = 0.0
    for (weight in chances.values) {
        if (weight > 0.0) total += weight
    }
    if (total <= 0.0) return null

    val target = Random.nextDouble(0.0, total)
    var accumulated = 0.0
    var lastPositive: T? = null
    for ((element, weight) in chances) {
        if (weight <= 0.0) continue
        lastPositive = element
        accumulated += weight
        if (target < accumulated) return element
    }
    // Подстраховка от накопленной погрешности double (target ≈ total):
    // вернём последний элемент с положительным весом.
    return lastPositive
}

/**
 * Независимый прокат **каждого** элемента набора по его личному шансу.
 *
 * На вход — карта `элемент → шанс` в процентах `0..100`. Каждый элемент
 * попадает в результат независимо от остальных, поэтому вернуться может
 * сколько угодно элементов — от нуля (не повезло совсем) до всех.
 * Сумма шансов роли не играет (может быть и больше 100).
 *
 * Пример: `{меч→50.0, яблоко→10.0, алмаз→1.0}` может дать `[меч, яблоко]`,
 * просто `[меч]`, пустой список и т.д.
 *
 * Порядок элементов в результате повторяет порядок обхода карты
 * (для `LinkedHashMap`/литерала `mapOf` — порядок вставки).
 */
fun <T> rollEach(chances: Map<T, Double>): List<T> {
    val result = ArrayList<T>()
    for ((element, percent) in chances) {
        if (percentChance(percent)) result += element
    }
    return result
}
