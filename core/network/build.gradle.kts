plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
}

fun isTruthy(value: String?): Boolean = value.equals("true", ignoreCase = true)

val explicitReleasePackagingRequested = gradle.startParameter.taskNames.any { taskName ->
    val normalizedTaskName = taskName.substringAfterLast(':')
    normalizedTaskName.equals("assembleRelease", ignoreCase = true) ||
        normalizedTaskName.equals("bundleRelease", ignoreCase = true) ||
        normalizedTaskName.equals("packageRelease", ignoreCase = true) ||
        normalizedTaskName.equals("installRelease", ignoreCase = true) ||
        (
            normalizedTaskName.startsWith("publish", ignoreCase = true) &&
                normalizedTaskName.contains("Release", ignoreCase = true)
            )
}

val debugPackStoreBaseUrl = providers.gradleProperty("debugPackStoreBaseUrl")
    // Default debug builds to the embedded catalog path so emulator and offline
    // validation do not depend on a host-side package store process. Developers
    // can still opt into a live local store with -PdebugPackStoreBaseUrl=...
    .orElse("https://offline.invalid/")

val releasePackStoreBaseUrlProperty = providers.gradleProperty("releasePackStoreBaseUrl")
    .orElse(providers.environmentVariable("RELEASE_PACK_STORE_BASE_URL"))
val allowEmbeddedPackStoreReleaseFallback = isTruthy(
    providers.gradleProperty("allowEmbeddedPackStoreReleaseFallback")
        .orElse(providers.environmentVariable("ALLOW_EMBEDDED_PACK_STORE_RELEASE_FALLBACK"))
        .orNull,
)

val releasePackStoreBaseUrl = releasePackStoreBaseUrlProperty.orNull?.also { url ->
    require(url.startsWith("https://")) {
        "releasePackStoreBaseUrl must use HTTPS."
    }
} ?: run {
    // Keep local release compile/lint paths stable without requiring a
    // machine-specific endpoint. Real distribution should override this value.
    "https://offline.invalid/"
}

if (explicitReleasePackagingRequested &&
    releasePackStoreBaseUrlProperty.orNull.isNullOrBlank() &&
    !allowEmbeddedPackStoreReleaseFallback
) {
    throw GradleException(
        "Release packaging requires -PreleasePackStoreBaseUrl=<https-url> " +
            "or RELEASE_PACK_STORE_BASE_URL. " +
            "For an offline/local-only release build, explicitly opt in with " +
            "-PallowEmbeddedPackStoreReleaseFallback=true.",
    )
}

android {
    namespace = "com.vasyl.survivalai.core.network"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        debug {
            buildConfigField("String", "PACK_STORE_BASE_URL", "\"${debugPackStoreBaseUrl.get()}\"")
        }
        release {
            buildConfigField("String", "PACK_STORE_BASE_URL", "\"$releasePackStoreBaseUrl\"")
        }
    }
}

androidComponents {
    beforeVariants(selector().all()) { variant ->
        variant.enableAndroidTest = false
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(libs.hilt.android)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    ksp(libs.hilt.compiler)
    testImplementation(libs.junit4)
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
}
