// Корневой скрипт: только объявляет плагины (не применяя их здесь) и
// задаёт общие координаты для всех модулей. Вся конкретика — в модулях.

plugins {
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.shadow) apply false
}

allprojects {
    group = "org.nucleon"
    version = "0.1.0"
}
