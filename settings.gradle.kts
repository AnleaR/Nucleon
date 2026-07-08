rootProject.name = "nucleon"

// Два модуля: публичный контракт (api) и рантайм-плагин (core).
include("nucleon-api")
include("nucleon-core")

dependencyResolutionManagement {
    // Все зависимости берём только из этих репозиториев.
    repositories {
        mavenCentral()
        // Paper API (paper-api по новой схеме версий 26.2.build.N-alpha).
        maven("https://repo.papermc.io/repository/maven-public/")
        // InvUI — движок меню.
        maven("https://repo.xenondevs.xyz/releases")
        // Vault (через jitpack).
        maven("https://jitpack.io")
        // PlaceholderAPI.
        maven("https://repo.extendedclip.com/releases/")
    }
}
