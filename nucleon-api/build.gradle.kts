// nucleon-api — публичный контракт: только интерфейсы и immutable data-типы.
// Другие плагины подключают ИМЕННО этот модуль как compileOnly.
// Здесь НЕТ реализации и НЕТ зависимости на nucleon-core.

plugins {
    alias(libs.plugins.kotlin.jvm)
    `maven-publish`
}

dependencies {
    // Типы Bukkit/Paper (Player, ItemStack, ...) в сигнатурах API.
    // compileOnly — сервер предоставит их в рантайме.
    compileOnly(libs.paper.api)

    // Только для аннотаций @ConfigSerializable/@Comment на публичных data-типах
    // (ItemConfig и т.п.). В рантайме Configurate предоставляет nucleon-core
    // (общий рантайм, тот же classloader — api вшита в фэт-jar ядра).
    compileOnly(libs.configurate.core)

    // Job/CoroutineScope/suspend в публичных сигнатурах (scheduler, storage).
    // Общий рантайм — в jar не входит, предоставляет nucleon-core.
    compileOnly(libs.kotlinx.coroutines)
}

kotlin {
    // Компилируем компилятором JDK 25 и в байткод под JVM 25.
    jvmToolchain(libs.versions.java.get().toInt())
}

java {
    // Публикуем и исходники — удобно для потребителей (навигация/доки в IDE).
    withSourcesJar()
}

// Публикация публичного контракта: потребители подключают его как
// compileOnly("org.nucleon:nucleon-api:<version>") из mavenLocal.
publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
        }
    }
}
