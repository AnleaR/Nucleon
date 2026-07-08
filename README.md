# Nucleon

Современный Kotlin-фреймворк для плагинов **Paper 26.2** (Minecraft 26.2, JDK 25).
Убирает рутину: типизированные сообщения, меню, предметы, конфиги, хранилище,
корутины, интеграции — всё через идиоматичные Kotlin-DSL.

- **Язык / тулчейн:** Kotlin 2.4, JDK 25, Gradle (Kotlin DSL).
- **Модули:** `nucleon-api` (публичный контракт, компилируетесь против него) и
  `nucleon-core` (рантайм-плагин, ставится на сервер).
- **Ключевая идея:** Nucleon — **единый Kotlin-рантайм** для всех ваших плагинов.
  Он несёт stdlib/coroutines/Configurate; потребители их **не шейдят**, а берут
  `compileOnly` и зависят от Nucleon. Так `suspend`/DSL/`Pair` работают через
  границу плагинов.

---

## Сборка и установка

```bash
./gradlew build                              # плагин: nucleon-core/build/libs/nucleon-core-0.1.0.jar
./gradlew :nucleon-api:publishToMavenLocal   # опубликовать API в ~/.m2 для потребителей
```

Готовый `nucleon-core-*.jar` кладётся в `plugins/` сервера. При включении в логах:
`Nucleon v0.1.0 включён — ядро поднято`.

---

## Подключение из своего плагина

`build.gradle.kts` потребителя:

```kotlin
repositories {
    mavenCentral()
    mavenLocal() // отсюда берётся nucleon-api
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.2.build.48-alpha")
    compileOnly("org.nucleon:nucleon-api:0.1.0")

    // Nucleon предоставляет их в рантайме — берём compileOnly, СВОИ НЕ шейдим:
    compileOnly("org.jetbrains.kotlin:kotlin-stdlib:2.4.0")
    compileOnly("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    compileOnly("org.spongepowered:configurate-core:4.2.0") // если используете @ConfigSerializable
}
```

`src/main/resources/paper-plugin.yml`:

```yaml
name: MyPlugin
version: '1.0.0'
main: com.example.MyPlugin
api-version: '26.2'
# ВНИМАНИЕ: в paper-plugin.yml НЕТ поля depend (это легаси plugin.yml).
# Зависимость объявляется так — join-classpath обязателен, иначе классы Nucleon
# (kotlin stdlib, coroutines, api) не будут видны вашему плагину в рантайме:
dependencies:
  server:
    Nucleon:
      load: AFTER          # ваш плагин грузится ПОСЛЕ Nucleon
      required: true
      join-classpath: true # общий Kotlin-рантайм и API Nucleon
```

---

## Первый плагин

```kotlin
import org.nucleon.api.NucleonPlugin
import org.nucleon.api.item.item
import org.nucleon.api.text.send
import org.bukkit.Material

class MyPlugin : NucleonPlugin() {           // или обычный JavaPlugin + фасад Nucleon

    override fun onEnable() {
        // Локали: messages_ru.yml / messages_en.yml из resources → в папку плагина
        locale.register(this, listOf("ru", "en"))

        commands {
            command("kit") {
                permission("kit.use")
                player("target") {
                    runs {
                        val target = player("target")     // аргумент-игрок (с автодополнением)
                        target.inventory.addItem(sword())
                        sender.send("kit.given", "player" to target.name)
                    }
                }
            }
        }
    }

    private fun sword() = item(Material.DIAMOND_SWORD) {
        name("<red>Меч рока")
        lore("<gray>Острый", "<gray>Очень острый")
        enchant("sharpness", 5)
    }.toItemStack()
}
```

`messages_ru.yml`:
```yaml
kit:
  given: "<success>Набор выдан игроку <player>"
```

---

## Шпаргалка по модулям

**Сообщения** (тип — тегом в тексте локали; звук/цвет/префикс из `messages.yml`):
```kotlin
player.send("clan.created", "name" to clanName)          // <success>Клан <name> создан
val my = Nucleon.messages().withStyles(myStyles)         // свой стиль (не влияет на других)
```

**Предметы** (DSL → `ItemConfig`, материализация → `ItemStack`):
```kotlin
val cfg = item(Material.DIAMOND_SWORD) { name("<red>Меч"); enchant("sharpness", 5); model("myplugin:sword") }
player.inventory.addItem(cfg.toItemStack())
val head = item("hdb-1234") { name("<gold>Голова") }     // HeadDatabase, если установлен
```

**Меню** (InvUI под капотом; `refresh()` обновляет на месте):
```kotlin
menu("shop") {
    title("<gold>Магазин")
    structure("# # # # # # # # #", "# c c c c c c c #", "# # < # b # > # #")
    item('#', filler)
    previousPageButton('<', prevIcon); nextPageButton('>', nextIcon); backButton('b', backIcon, mainMenu)
    content('c', wares, render = { it.icon() }) { p, ware -> ware.buy(p) }
}.open(player)
```

**Конфиги** (Configurate; комментарии сохраняются):
```kotlin
@ConfigSerializable data class Settings(@Comment("Порт") val port: Int = 5432)
val s = Nucleon.config().load(dataFolder.toPath().resolve("settings.yml"), Settings())
```

**Хранилище** (suspend, только параметрные запросы, транзакции):
```kotlin
val db = Nucleon.storage().connect(credentials)
db.update("UPDATE clans SET balance = ? WHERE id = ?", balance, id)
db.transaction { tx -> tx.update("..."); tx.update("...") }    // commit/rollback
```

**Данные игрока** (TTL через sealed `Expiry`, JSON; включается в `config.yml`):
```kotlin
val data = Nucleon.playerData(player)
data.set("subscription", "premium", Expiry.After(30.days))
val color: String? = data.get("chat.color")
```

**Планировщик** (coroutine-first, region-aware):
```kotlin
scheduler.runAsync { val d = repo.load(id); scheduler.onMain { player.give(d) } }
scheduler.runAt(location) { world.setBlock(/* ... */) }        // region-планировщик Paper
```

**Межсерверный обмен** (`config.yml`: `OFF`/`PROXY`/`REDIS`):
```kotlin
Nucleon.messaging().connect(player, "lobby")
Nucleon.messaging().broadcast("clan-sync", json)
val answer = Nucleon.messaging().request("survival", "ping", "hi")   // correlation ID
```

**Утилиты:**
```kotlin
if (percentChance(30.0)) drop()                            // случайности
val one = weightedPick(mapOf(sword to 50.0, gem to 1.0))   // взвешенный выбор
formatDuration(90061)                                      // "1 дн. 1 ч. 1 мин. 1 сек."
withPlural(5, "люм", "люма", "люмов")                      // "5 люмов"
val cd = Cooldowns<UUID>(); if (cd.test(player.uniqueId, 5.seconds)) cast()
```

**Интеграции** (опциональны, `null` если плагина нет):
```kotlin
Nucleon.economy()?.deposit(player, 100.0)                  // Vault
Nucleon.permissions()?.has(player, "clan.admin")           // LuckPerms
Nucleon.placeholders()?.apply(player, "%vault_eco_balance%") // PlaceholderAPI
```

---

## Известные ограничения

- Комментарии YAML пишутся нашим пост-процессором на ключах карт (не внутри списков).
- Межсерверный обмен и интеграции проверяются только на реальной инфраструктуре.
- HeadDatabase (`hdb-<id>`) — платный плагин; API-jar кладётся в `libs/` для компиляции.
