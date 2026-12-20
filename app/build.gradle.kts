import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.chaquopy)
}

android {
    namespace = "com.tracebackvisualizer"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.tracebackvisualizer"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        // Chaquopy ships a native CPython interpreter per ABI. Limiting the
        // ABIs keeps debug builds fast while covering real phones and the
        // x86_64 Android emulator used during development.
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

chaquopy {
    defaultConfig {
        // Local Python 3.10 is required on the build machine (Chaquopy rule:
        // buildPython major.minor must match the app runtime).
        version = "3.10"
    }
}

/**
 * Runs the Python analyzer unit tests with the local CPython interpreter.
 * They are wired into `test` so one command checks Kotlin and Python code.
 * Override with: ./gradlew test -PpythonExecutable=C:/path/to/python.exe
 */
val pythonExecutable = providers.gradleProperty("pythonExecutable").orElse("python")
val pythonTest = tasks.register<Exec>("pythonTest") {
    group = "verification"
    description = "Runs traceback_analyzer unit tests using the host Python 3.10 interpreter."
    workingDir = layout.projectDirectory.dir("src/test/python").asFile
    environment("PYTHONPATH", layout.projectDirectory.dir("src/main/python").asFile.absolutePath)
    environment("PYTHONIOENCODING", "utf-8")
    commandLine(pythonExecutable.get(), "-m", "unittest", "discover", "-v")
}

tasks.withType<Test>().configureEach {
    dependsOn(pythonTest)
    systemProperty("pythonExecutable", pythonExecutable.get())
    systemProperty(
        "pythonSourceDir",
        layout.projectDirectory.dir("src/main/python").asFile.absolutePath,
    )
    environment("PYTHONIOENCODING", "utf-8")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.retrofit)
    implementation(libs.okhttp)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlin.test)
}
