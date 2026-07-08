package org.nucleon.api.menu

import org.bukkit.entity.Player
import org.nucleon.api.item.ItemConfig
import org.nucleon.api.item.item

/**
 * Билдер DSL [menu]. Накапливает заголовок, раскладку и ингредиенты,
 * в конце собирает [MenuTemplate]. Используется только через `menu { … }`.
 */
class MenuBuilder internal constructor(private val name: String) {

    private var title: String = ""
    private val structure = mutableListOf<String>()
    private val ingredients = linkedMapOf<Char, MenuIngredient>()

    /** Заголовок меню (MiniMessage). */
    fun title(value: String) {
        title = value
    }

    /**
     * Раскладка: строки из символов (пробелы игнорируются, для читаемости).
     * Каждый символ — ключ ингредиента; размер меню выводится из числа строк.
     */
    fun structure(vararg rows: String) {
        structure += rows
    }

    /** Статичный предмет под символом [char]. */
    fun item(char: Char, item: ItemConfig) {
        ingredients[char] = StaticIngredient { item }
    }

    /** Статичный предмет-поставщик под символом [char] (динамическая иконка при refresh). */
    fun item(char: Char, item: () -> ItemConfig) {
        ingredients[char] = StaticIngredient(item)
    }

    /** Кнопка под символом [char]: иконка [icon] + обработчик клика. */
    fun slot(char: Char, icon: ItemConfig, onClick: MenuClick.() -> Unit) {
        ingredients[char] = ButtonIngredient({ icon }, onClick)
    }

    /** Кнопка с иконкой-поставщиком (динамическая при refresh). */
    fun slot(char: Char, icon: () -> ItemConfig, onClick: MenuClick.() -> Unit) {
        ingredients[char] = ButtonIngredient(icon, onClick)
    }

    /** Кнопка «предыдущая страница» под символом [char] с иконкой [icon]. */
    fun previousPageButton(char: Char, icon: ItemConfig) = slot(char, icon) { previousPage() }

    /** Кнопка «следующая страница» под символом [char] с иконкой [icon]. */
    fun nextPageButton(char: Char, icon: ItemConfig) = slot(char, icon) { nextPage() }

    /** Кнопка «назад» под символом [char]: открывает меню [target]. */
    fun backButton(char: Char, icon: ItemConfig, target: MenuTemplate) = slot(char, icon) { open(target) }

    /**
     * Страничное содержимое под символом [char]: **поставщик** объектов [items]
     * (перечитывается при `refresh()`), их отрисовка [render] и клик [onClick].
     */
    fun <T> content(
        char: Char,
        items: () -> List<T>,
        render: (T) -> ItemConfig,
        onClick: (Player, T) -> Unit = { _, _ -> },
    ) {
        ingredients[char] = ContentIngredient(items, render, onClick)
    }

    /** Как выше, но со статичным списком (refresh перерисует те же элементы). */
    fun <T> content(
        char: Char,
        items: List<T>,
        render: (T) -> ItemConfig,
        onClick: (Player, T) -> Unit = { _, _ -> },
    ) = content(char, { items }, render, onClick)

    internal fun build(): MenuTemplate = MenuTemplate(name, title, structure.toList(), ingredients.toMap())
}

/**
 * DSL для описания меню:
 *
 * ```kotlin
 * val m = menu("clan_quests") {
 *     title("<gold>Квесты клана")
 *     structure(
 *         "# # # # # # # # #",
 *         "# q q q q q q q #",
 *         "# # < # b # > # #",
 *     )
 *     item('#', filler)
 *     slot('<', prevIcon) { previousPage() }
 *     slot('>', nextIcon) { nextPage() }
 *     slot('b', backIcon) { open(clanMenu) }
 *     content('q', questItems, render = { it.icon() }) { player, quest -> quest.track(player) }
 * }
 * m.open(player)
 * ```
 */
fun menu(name: String, block: MenuBuilder.() -> Unit): MenuTemplate =
    MenuBuilder(name).apply(block).build()

/**
 * Готовое меню подтверждения (да/нет). Кнопки по краям — стекло-рамка.
 *
 * @param onConfirm действие при подтверждении (меню закрывается после)
 * @param onCancel действие при отмене (по умолчанию просто закрыть)
 */
fun confirmationMenu(
    name: String = "confirmation",
    title: String,
    confirmIcon: ItemConfig = item("LIME_WOOL") { name("<green>Подтвердить") },
    cancelIcon: ItemConfig = item("RED_WOOL") { name("<red>Отмена") },
    onConfirm: (Player) -> Unit,
    onCancel: (Player) -> Unit = { it.closeInventory() },
): MenuTemplate = menu(name) {
    title(title)
    structure(
        "# # # # # # # # #",
        "# # # y # n # # #",
        "# # # # # # # # #",
    )
    item('#', item("GRAY_STAINED_GLASS_PANE") { name(" ") })
    slot('y', confirmIcon) {
        onConfirm(player)
        close()
    }
    slot('n', cancelIcon) {
        onCancel(player)
        close()
    }
}
