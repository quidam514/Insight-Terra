pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "insight-terra"

include(
    ":app",
    ":core:common",
    ":core:data",
    ":core:llm",
    ":core:network",
    ":core:storage",
    ":core:ui",
    ":core:vision",
    ":feature:chat",
    ":feature:meshchat",
    ":feature:maps",
    ":feature:onboarding",
    ":feature:packs",
    ":feature:settings",
)
