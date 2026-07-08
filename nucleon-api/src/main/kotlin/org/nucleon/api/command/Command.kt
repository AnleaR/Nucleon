package org.nucleon.api.command

import com.mojang.brigadier.arguments.ArgumentType
import com.mojang.brigadier.builder.ArgumentBuilder
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.command.brigadier.Commands
import io.papermc.paper.command.brigadier.argument.ArgumentTypes
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Bukkit
import org.bukkit.command.CommandSender
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin
import org.nucleon.api.Nucleon
import java.util.logging.Level

/**
 * Контекст выполнения команды: отправитель, исполнитель и доступ к аргументам.
 */
class CommandContextScope internal constructor(
    @PublishedApi internal val context: CommandContext<CommandSourceStack>,
) {
    /** Кто выполнил команду (игрок или консоль). */
    val sender: CommandSender get() = context.source.sender

    /** Сущность-исполнитель (напр. игрок), либо `null` для консоли. */
    val executor: Entity? get() = context.source.executor

    /** Первый игрок из аргумента-селектора [name] (тип `player`). */
    fun player(name: String): Player =
        context.getArgument(name, PlayerSelectorArgumentResolver::class.java).resolve(context.source).first()

    /** Все игроки из аргумента-селектора [name] (тип `players`). */
    fun players(name: String): List<Player> =
        context.getArgument(name, PlayerSelectorArgumentResolver::class.java).resolve(context.source)
}

/**
 * Значение аргумента по имени и типу: `val name: String = arg("name")`.
 */
inline fun <reified T> CommandContextScope.arg(name: String): T =
    context.getArgument(name, T::class.java)

/**
 * Узел дерева команды: вложенные литералы/аргументы, ограничения и действие.
 */
open class CommandNode internal constructor(
    @PublishedApi internal val builder: ArgumentBuilder<CommandSourceStack, *>,
) {
    /** Подкоманда-литерал: `literal("create") { … }`. */
    fun literal(name: String, block: CommandNode.() -> Unit) {
        val child = Commands.literal(name)
        CommandNode(child).apply(block)
        builder.then(child)
    }

    /** Аргумент Brigadier: `argument("name", StringArgumentType.word()) { … }`. */
    fun <T : Any> argument(name: String, type: ArgumentType<T>, block: CommandNode.() -> Unit) {
        val child = Commands.argument(name, type)
        CommandNode(child).apply(block)
        builder.then(child)
    }

    /**
     * Аргумент-игрок с готовым автодополнением по никам. Значение доступно
     * в [runs] через `player("name")`.
     */
    fun player(name: String, block: CommandNode.() -> Unit) =
        argument(name, ArgumentTypes.player(), block)

    /**
     * Аргумент-игроки (селектор, напр. `@a`) с автодополнением. Значение —
     * через `players("name")`.
     */
    fun players(name: String, block: CommandNode.() -> Unit) =
        argument(name, ArgumentTypes.players(), block)

    /** Ограничение по произвольному условию источника команды. */
    fun requires(predicate: (CommandSourceStack) -> Boolean) {
        builder.requires(predicate)
    }

    /** Ограничение по праву. */
    fun permission(node: String) {
        builder.requires { it.sender.hasPermission(node) }
    }

    /** Синхронное действие при выполнении узла (ошибки перехватываются). */
    fun runs(action: CommandContextScope.() -> Unit) {
        builder.executes { context ->
            val scope = CommandContextScope(context)
            try {
                scope.action()
            } catch (error: Exception) {
                reportCommandError(scope, error)
            }
            com.mojang.brigadier.Command.SINGLE_SUCCESS
        }
    }

    /**
     * `suspend`-действие: запускается на игровом потоке через планировщик Nucleon.
     * Удобно для команд с БД/IO — не нужно вручную оборачивать в `scheduler.runAsync`.
     * Ошибки перехватываются и не уходят голым Brigadier-сообщением.
     */
    fun runsSuspend(action: suspend CommandContextScope.() -> Unit) {
        builder.executes { context ->
            val scope = CommandContextScope(context)
            Nucleon.scheduler().runMain {
                try {
                    scope.action()
                } catch (error: Exception) {
                    reportCommandError(scope, error)
                }
            }
            com.mojang.brigadier.Command.SINGLE_SUCCESS
        }
    }
}

/** Логирует ошибку команды в консоль и шлёт отправителю понятное сообщение. */
private fun reportCommandError(scope: CommandContextScope, error: Throwable) {
    Bukkit.getLogger().log(Level.WARNING, "Ошибка при выполнении команды", error)
    scope.sender.sendMessage(
        Component.text("При выполнении команды произошла ошибка.").color(NamedTextColor.RED),
    )
}

/**
 * Корневая команда: узел дерева + описание и алиасы.
 */
class RootCommand internal constructor(
    internal val literal: LiteralArgumentBuilder<CommandSourceStack>,
) : CommandNode(literal) {

    /** Описание команды (для справки). */
    var description: String? = null

    /** Альтернативные имена команды. */
    var aliases: List<String> = emptyList()
}

/**
 * Реестр команд внутри lifecycle-события регистрации.
 */
class CommandRegistry internal constructor(private val commands: Commands) {

    /** Регистрирует команду [name] с деревом, описанным в [block]. */
    fun command(name: String, block: RootCommand.() -> Unit) {
        val literal = Commands.literal(name)
        val root = RootCommand(literal).apply(block)
        val node = literal.build()
        val description = root.description
        when {
            description != null -> commands.register(node, description, root.aliases)
            root.aliases.isNotEmpty() -> commands.register(node, root.aliases)
            else -> commands.register(node)
        }
    }
}

/**
 * Регистрирует команды плагина через Paper Lifecycle API + Brigadier.
 *
 * ```kotlin
 * registerCommands {
 *     command("clan") {
 *         permission("clan.use")
 *         literal("create") {
 *             argument("name", StringArgumentType.word()) {
 *                 runs { sender.sendMessage("Создан клан " + arg<String>("name")) }
 *             }
 *         }
 *     }
 * }
 * ```
 */
fun Plugin.registerCommands(block: CommandRegistry.() -> Unit) {
    lifecycleManager.registerEventHandler(LifecycleEvents.COMMANDS) { event ->
        CommandRegistry(event.registrar()).block()
    }
}
