package org.nucleon.core.menu

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.MiniMessage
import org.bukkit.entity.Player
import org.bukkit.event.inventory.ClickType
import org.bukkit.plugin.Plugin
import org.nucleon.api.item.ItemConfig
import org.nucleon.api.item.ItemService
import org.nucleon.api.menu.ButtonIngredient
import org.nucleon.api.menu.ContentIngredient
import org.nucleon.api.menu.Menu
import org.nucleon.api.menu.MenuClick
import org.nucleon.api.menu.MenuService
import org.nucleon.api.menu.MenuTemplate
import org.nucleon.api.menu.StaticIngredient
import xyz.xenondevs.invui.Click
import xyz.xenondevs.invui.gui.Gui
import xyz.xenondevs.invui.gui.Markers
import xyz.xenondevs.invui.gui.PagedGui
import xyz.xenondevs.invui.item.Item
import xyz.xenondevs.invui.window.Window
import java.util.concurrent.ConcurrentHashMap

/**
 * Реализация [MenuService] на InvUI. Материализует декларативный [MenuTemplate]
 * в живой GUI и ведёт реестр открытых меню по имени (для refresh/close у всех).
 */
internal class MenuServiceImpl(internal val itemService: ItemService) : MenuService {

    private val miniMessage = MiniMessage.miniMessage()
    private val openMenus = ConcurrentHashMap<String, MutableSet<MenuInstance>>()
    private val byOwner = ConcurrentHashMap<Plugin, MutableSet<MenuInstance>>()

    override fun open(template: MenuTemplate, player: Player, owner: Plugin?): Menu =
        MenuInstance(template, player, this, owner).also { it.buildAndOpen() }

    /** Закрывает все меню, открытые выключаемым плагином. */
    fun cleanup(plugin: Plugin) {
        byOwner[plugin]?.toList()?.forEach(MenuInstance::close)
        byOwner.remove(plugin)
    }

    override fun refresh(name: String) {
        openMenus[name]?.toList()?.forEach(MenuInstance::refresh)
    }

    override fun close(name: String) {
        openMenus[name]?.toList()?.forEach(MenuInstance::close)
    }

    internal fun register(instance: MenuInstance) {
        openMenus.getOrPut(instance.name) { ConcurrentHashMap.newKeySet() }.add(instance)
        instance.owner?.let { byOwner.getOrPut(it) { ConcurrentHashMap.newKeySet() }.add(instance) }
    }

    internal fun unregister(instance: MenuInstance) {
        openMenus[instance.name]?.remove(instance)
        instance.owner?.let { byOwner[it]?.remove(instance) }
    }

    internal fun render(mini: String): Component = miniMessage.deserialize(mini)
}

/**
 * Открытый экземпляр меню у конкретного игрока. Держит InvUI-окно и текущий GUI.
 */
internal class MenuInstance(
    private val template: MenuTemplate,
    override val viewer: Player,
    private val service: MenuServiceImpl,
    val owner: Plugin?,
) : Menu {

    override val name: String get() = template.name

    private var window: Window? = null

    /** Текущий GUI (для навигации по страницам из контекста клика). */
    var gui: Gui? = null
        private set

    /** Собирает GUI и открывает окно у игрока. */
    fun buildAndOpen() {
        val builtGui = buildGui()
        gui = builtGui
        window = Window.builder()
            .setUpperGui(builtGui)
            .setTitle(service.render(template.title))
            .setViewer(viewer)
            .addCloseHandler { service.unregister(this) }
            .build()
        service.register(this)
        window?.open()
    }

    override fun close() {
        window?.close()
    }

    /**
     * Реактивно перерисовывает открытое меню **на месте**: пере-материализует
     * ингредиенты в существующий GUI (`setItem`/`setContent`). Окно не
     * переоткрывается — не мигает и сохраняет текущую страницу.
     */
    override fun refresh() {
        val currentGui = gui ?: return
        for ((char, ingredient) in template.ingredients) {
            when (ingredient) {
                is StaticIngredient -> currentGui.setItem(char, Item.simple(service.itemService.build(ingredient.item())))
                is ButtonIngredient -> currentGui.setItem(char, buttonItem(ingredient))
                is ContentIngredient<*> -> Unit // страничное содержимое — ниже
            }
        }
        if (currentGui is PagedGui<*>) {
            template.ingredients.values.filterIsInstance<ContentIngredient<*>>().firstOrNull()?.let { content ->
                @Suppress("UNCHECKED_CAST")
                (currentGui as PagedGui<Item>).setContent(buildContentItems(content))
            }
        }
    }

    private fun buildGui(): Gui {
        val paged = template.ingredients.values.any { it is ContentIngredient<*> }
        return if (paged) buildPagedGui() else buildNormalGui()
    }

    private fun buildNormalGui(): Gui {
        val builder = Gui.builder().setStructure(*template.structure.toTypedArray())
        applyIngredients(builder)
        return builder.build()
    }

    private fun buildPagedGui(): Gui {
        val builder = PagedGui.itemsBuilder().setStructure(*template.structure.toTypedArray())
        applyIngredients(builder)
        val content = template.ingredients.values.filterIsInstance<ContentIngredient<*>>().first()
        builder.setContent(buildContentItems(content))
        return builder.build()
    }

    private fun applyIngredients(builder: Gui.Builder<*, *>) {
        for ((char, ingredient) in template.ingredients) {
            when (ingredient) {
                is StaticIngredient -> builder.addIngredient(char, service.itemService.build(ingredient.item()))
                is ButtonIngredient -> builder.addIngredient(char, buttonItem(ingredient))
                is ContentIngredient<*> -> builder.addIngredient(char, Markers.CONTENT_LIST_SLOT_HORIZONTAL)
            }
        }
    }

    private fun buttonItem(ingredient: ButtonIngredient): Item =
        Item.builder()
            .setItemProvider(service.itemService.build(ingredient.icon()))
            .addClickHandler { click -> ingredient.onClick(context(click)) }
            .build()

    @Suppress("UNCHECKED_CAST")
    private fun buildContentItems(content: ContentIngredient<*>): List<Item> {
        val items = (content.items as () -> List<Any?>)()
        val render = content.render as (Any?) -> ItemConfig
        val onClick = content.onClick as (Player, Any?) -> Unit
        return items.map { element ->
            Item.builder()
                .setItemProvider(service.itemService.build(render(element)))
                .addClickHandler { click -> onClick(click.player(), element) }
                .build()
        }
    }

    private fun context(click: Click): MenuClick =
        MenuClickContext(click.player(), click.clickType(), this, service)
}

/** Реализация [MenuClick] поверх живого экземпляра меню. */
internal class MenuClickContext(
    override val player: Player,
    override val clickType: ClickType,
    private val instance: MenuInstance,
    private val service: MenuServiceImpl,
) : MenuClick {

    override fun close() = instance.close()

    override fun refresh() = instance.refresh()

    override fun nextPage() {
        (instance.gui as? PagedGui<*>)?.let { it.page = (it.page + 1).coerceAtMost((it.pageCount - 1).coerceAtLeast(0)) }
    }

    override fun previousPage() {
        (instance.gui as? PagedGui<*>)?.let { it.page = (it.page - 1).coerceAtLeast(0) }
    }

    override fun open(template: MenuTemplate) {
        service.open(template, player, instance.owner)
    }
}
