// nucleon-core — рантайм-плагин. Собирает финальный jar (fat-jar с релокацией).

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.shadow)
}

dependencies {
    compileOnly(libs.paper.api)

    // Публичный контракт уезжает внутрь финального jar (api = виден потребителю
    // при компиляции core, и попадёт в fat-jar).
    api(project(":nucleon-api"))

    // Движок меню InvUI (внутренний — наружу торчит наш DSL, не InvUI).
    // Аннотации компиляции не нужны в рантайме — исключаем.
    implementation(libs.invui) {
        exclude(group = "org.jetbrains", module = "annotations")
        exclude(group = "org.jspecify", module = "jspecify")
    }

    // Всё это шейдится в jar и релокейтится (см. блок shadowJar ниже).
    implementation(libs.kotlinx.coroutines)
    implementation(libs.mccoroutine.bukkit.api)
    implementation(libs.mccoroutine.bukkit.core)
    implementation(libs.configurate.yaml)
    implementation(libs.configurate.extra.kotlin)
    implementation(libs.hikari)
    implementation(libs.postgresql)

    // Redis-клиент (режим REDIS). slf4j/gson предоставляет сервер — исключаем.
    implementation(libs.jedis) {
        exclude(group = "org.slf4j")
        exclude(group = "com.google.code.gson")
    }

    // Интеграции — compileOnly (плагины предоставляют свои API в рантайме).
    compileOnly(libs.vault.api)
    compileOnly(libs.luckperms.api)
    compileOnly(libs.placeholderapi)
    // HeadDatabase (платный) — любой jar из корневого libs/, только для компиляции.
    compileOnly(fileTree(rootDir.resolve("libs")) { include("*.jar") })

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    // Adventure/MiniMessage приходят транзитивно из paper-api — нужны в тестах рендера.
    testImplementation(libs.paper.api)
    // H2 in-memory — тестируем JDBC-логику без реального Postgres-сервера.
    testImplementation(libs.h2)
}

kotlin {
    jvmToolchain(libs.versions.java.get().toInt())
}

tasks.test {
    useJUnitPlatform()
}

tasks {
    // Финальный артефакт — это shadowJar. Обычный jar не публикуем.
    shadowJar {
        archiveClassifier.set("")

        // ВАЖНО: Kotlin stdlib, coroutines и MCCoroutine НЕ релокейтим —
        // Nucleon является единым Kotlin-рантаймом для всех плагинов-потребителей.
        // Они зависят от Nucleon (depend: [Nucleon]) и свой stdlib не шейдят,
        // поэтому все делят одни и те же классы kotlin.* — иначе suspend/DSL/Pair
        // ломались бы на границе плагинов (разные classloader'ы → NoSuchMethodError).
        //
        // Релокейтим только ВНУТРЕННИЕ библиотеки, которые не торчат в публичном API.
        val shaded = "org.nucleon.libs"
        // Configurate и geantyref НЕ релокейтим — они часть публичного API
        // (потребители размечают конфиги @ConfigSerializable), значит общий рантайм.
        // snakeyaml релокейтить не нужно: configurate-yaml несёт свой внутренний
        // (org.spongepowered.configurate.yaml.internal.snakeyaml) — конфликта с Paper нет.
        relocate("com.zaxxer.hikari", "$shaded.hikari")
        // InvUI — внутренний движок меню (потребители видят только наш DSL).
        relocate("xyz.xenondevs", "$shaded.xenondevs")
        // Jedis и его транзитивы (внутренний Redis-клиент).
        relocate("redis.clients", "$shaded.jedis")
        relocate("org.apache.commons.pool2", "$shaded.pool2")
        relocate("org.json", "$shaded.json")
        // Драйвер PostgreSQL НЕ релокейтим (JDBC DriverManager + META-INF/services).

        mergeServiceFiles()
    }

    // `build` собирает shadowJar, а голый jar не нужен.
    build {
        dependsOn(shadowJar)
    }
    jar {
        enabled = false
    }
}
