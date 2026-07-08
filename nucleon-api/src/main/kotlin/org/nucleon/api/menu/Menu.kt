package org.nucleon.api.menu

import org.bukkit.entity.Player
import org.bukkit.event.inventory.ClickType
import org.bukkit.plugin.Plugin
import org.nucleon.api.Nucleon
import org.nucleon.api.item.ItemConfig

/**
 * Контекст клика по кнопке меню: кто кликнул, каким кликом, и что можно
 * сделать с самим меню (закрыть, обновить, листать страницы, открыть другое).
 */
interface MenuClick {

    /** Игрок, кликнувший по кнопке. */
    val player: Player

    /** Тип клика (левый/правый/шифт и т.п.). */
    val clickType: ClickType

    /** Закрыть текущее меню у игрока. */
    fun close()

    /** Перерисовать текущее меню (пересобрать содержимое). */
    fun refresh()

    /** Следующая страница (если меню страничное). */
    fun nextPage()

    /** Предыдущая страница (если меню страничное). */
    fun previousPage()

    /** Открыть у игрока другое меню по его шаблону. */
    fun open(template: MenuTemplate)
}

/**
 * Ингредиент меню — что стоит за символом в [MenuTemplate.structure].
 * Разбирается движком (InvUI под капотом) при открытии.
 */
sealed interface MenuIngredient

/**
 * Предмет без клика (рамка, иконка). [item] — поставщик, вызывается заново при
 * `refresh()`, поэтому иконка может быть динамической («Баланс: N»).
 */
class StaticIngredient(val item: () -> ItemConfig) : MenuIngredient

/** Кнопка: иконка-поставщик [icon] + обработчик клика [onClick]. */
class ButtonIngredient(
    val icon: () -> ItemConfig,
    val onClick: MenuClick.() -> Unit,
) : MenuIngredient

/**
 * Страничное содержимое: поставщик доменных объектов [items] (перечитывается при
 * `refresh()` — вот где настоящая реактивность), отрисовка каждого в [ItemConfig]
 * и обработчик клика по элементу.
 */
class ContentIngredient<T>(
    val items: () -> List<T>,
    val render: (T) -> ItemConfig,
    val onClick: (Player, T) -> Unit,
) : MenuIngredient

/**
 * Декларативный шаблон меню: имя (для реестра/refresh), заголовок, раскладка
 * и ингредиенты по символам. Собирается через DSL [menu]. Открывается на
 * игроке — движок материализует его в реальный GUI.
 */
class MenuTemplate internal constructor(
    val name: String,
    val title: String,
    val structure: List<String>,
    val ingredients: Map<Char, MenuIngredient>,
) {
    /** Открыть это меню у игрока. */
    fun open(player: Player): Menu = Nucleon.menus().open(this, player)
}

/** Открытый экземпляр меню у конкретного игрока. */
interface Menu {

    /** Имя меню (из шаблона). */
    val name: String

    /** Игрок, которому открыто меню. */
    val viewer: Player

    /** Закрыть меню. */
    fun close()

    /** Перерисовать меню. */
    fun refresh()
}

/**
 * Сервис меню: открытие по шаблону и групповые операции по имени меню
 * (обновить/закрыть у всех, кто его сейчас смотрит).
 */
interface MenuService {

    /**
     * Открывает меню [template] у [player] и возвращает его экземпляр.
     *
     * Если указан [owner], меню закроется автоматически при выключении этого
     * плагина (иначе останется открытым — используйте `NucleonPlugin.openMenu`).
     */
    fun open(template: MenuTemplate, player: Player, owner: Plugin? = null): Menu

    /** Перерисовать все открытые меню с именем [name]. */
    fun refresh(name: String)

    /** Закрыть все открытые меню с именем [name]. */
    fun close(name: String)
}
