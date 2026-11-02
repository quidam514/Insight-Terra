plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.hilt.android) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.ksp) apply false
}

subprojects {
    apply(plugin = "io.gitlab.arturbosch.detekt")

    extensions.configure(io.gitlab.arturbosch.detekt.extensions.DetektExtension::class.java) {
        buildUponDefaultConfig = true
        allRules = false
        parallel = true
        source.setFrom(
            files(
                "src/main/java",
                "src/main/kotlin",
                "src/test/java",
                "src/test/kotlin",
                "src/androidTest/java",
                "src/androidTest/kotlin",
                "build.gradle.kts",
            ),
        )
        config.setFrom(rootProject.files("config/detekt/detekt.yml"))
        baseline = file("$projectDir/detekt-baseline.xml")
    }

    tasks.withType(io.gitlab.arturbosch.detekt.Detekt::class.java).configureEach {
        jvmTarget = "17"
        reports {
            html.required.set(true)
            xml.required.set(true)
            md.required.set(false)
            txt.required.set(false)
            sarif.required.set(false)
        }
    }
}

tasks.register("clean", Delete::class) {
    delete(rootProject.layout.buildDirectory)
}

tasks.register("testFeatureSuite") {
    group = "verification"
    description = "Runs the JVM unit test tasks for all feature modules."
    dependsOn(
        ":feature:chat:testDebugUnitTest",
        ":feature:maps:testDebugUnitTest",
        ":feature:meshchat:testDebugUnitTest",
        ":feature:onboarding:testDebugUnitTest",
        ":feature:packs:testDebugUnitTest",
        ":feature:settings:testDebugUnitTest",
    )
}
