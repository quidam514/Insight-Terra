plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.vasyl.survivalai.core.llm"
    compileSdk = 34

    val configuredLlamaSourceDir = providers.gradleProperty("llamaCppSourceDir")
        .orElse(providers.environmentVariable("LLAMA_CPP_SOURCE_DIR"))
        .orNull

    defaultConfig {
        minSdk = 26
        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
        }
        externalNativeBuild {
            cmake {
                cppFlags += "-std=c++17"
                // AUDIT-007: Allow explicit vendored llama.cpp source configuration without
                // forcing a machine-specific path into the repo. CMake falls back to a stub
                // bridge when the source tree is absent.
                if (!configuredLlamaSourceDir.isNullOrBlank()) {
                    arguments += "-DLLAMA_CPP_SOURCE_DIR=$configuredLlamaSourceDir"
                }
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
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
    implementation(libs.kotlinx.coroutines.android)
    ksp(libs.hilt.compiler)
    testImplementation(libs.junit4)
}
