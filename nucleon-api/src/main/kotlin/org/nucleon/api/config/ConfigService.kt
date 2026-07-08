package org.nucleon.api.config

import java.nio.file.Path

/**
 * Загрузка и сохранение **типизированных** YAML-конфигов с сохранением
 * комментариев. Обёртка над Configurate: сложные типы (`SimpleLocation`,
 * `ItemStack`, `PotionEffect`, `ItemConfig`, `MenuConfig`, …) уже умеют
 * сериализоваться — регистрировать их вручную не нужно.
 *
 * Конфиг описывается обычным Kotlin `data class`, размеченным аннотациями
 * Configurate (Nucleon отдаёт их как часть общего рантайма):
 *
 * ```kotlin
 * @ConfigSerializable
 * data class DatabaseSettings(
 *     val host: String = "localhost",
 *     @Comment("Порт PostgreSQL") val port: Int = 5432,
 *     val spawn: SimpleLocation = SimpleLocation("world", 0.0, 64.0, 0.0),
 * )
 *
 * val settings = Nucleon.config().load(dataFolder.toPath().resolve("db.yml"), DatabaseSettings())
 * ```
 *
 * Значения по умолчанию берутся прямо из конструктора `data class` —
 * никаких «40 конструкторов», как в старом коде.
 */
interface ConfigService {

    /**
     * Загружает конфиг типа [type] из файла [path].
     *
     * Если файла нет — создаёт его из [default] (со всеми комментариями).
     * Если файл есть — читает его поверх дефолтов (недостающие поля
     * добираются из [default]) и **перезаписывает** файл, чтобы дописать
     * новые поля и комментарии, появившиеся в коде.
     *
     * @param path путь к YAML-файлу (родительские папки создаются автоматически)
     * @param type класс конфига (должен быть размечен `@ConfigSerializable`)
     * @param default экземпляр со значениями по умолчанию
     * @return загруженный (или только что созданный) конфиг
     */
    fun <T : Any> load(path: Path, type: Class<T>, default: T): T

    /**
     * Сохраняет объект [config] в YAML-файл [path], перезаписывая его
     * содержимое (с комментариями из аннотаций `@Comment`).
     *
     * @param path путь к YAML-файлу (родительские папки создаются автоматически)
     * @param config объект конфига, размеченный `@ConfigSerializable`
     */
    fun save(path: Path, config: Any)
}

/**
 * Reified-сахар: тип конфига выводится из [default],
 * `config.load(path, DatabaseSettings())` вместо передачи `::class.java`.
 */
inline fun <reified T : Any> ConfigService.load(path: Path, default: T): T =
    load(path, T::class.java, default)
