import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.jetbrains.compose.compiler)
}

/**
 * The desktop app.
 *
 * It exists to run `:shared` somewhere that is not Android, which until now only the `jvm()` test
 * target proved at compile time. Everything below the UI - the http layer, the parser, the model,
 * the repositories - is the same code the Android app runs.
 *
 * The UI is **not** shared: `:appAndroid` is on `androidx.compose` and this is on Compose
 * Multiplatform, so the two screens are separate. Merging them is phase 3 in `KMP_PLAN.md`; this
 * module is where that work will land.
 */
kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.fromTarget(libs.versions.jvmtarget.get())
    }
}

java {
    sourceCompatibility = JavaVersion.toVersion(libs.versions.jvmtarget.get())
    targetCompatibility = JavaVersion.toVersion(libs.versions.jvmtarget.get())
}

/**
 * `:shared` is a library and has no build config, so the app version has to be handed to it at
 * runtime. The android app reads `BuildConfig.VERSION_NAME`; this generates the same constant from
 * the one place the version is declared, rather than repeating the literal in Kotlin.
 */
val generateBuildInfo by tasks.registering {
    val version = libs.versions.app.version.name.get()
    val outputDir = layout.buildDirectory.dir("generated/buildinfo")
    inputs.property("version", version)
    outputs.dir(outputDir)
    doLast {
        val pkg = outputDir.get().asFile.resolve("com/scurab/zumpareader/desktop")
        pkg.mkdirs()
        pkg.resolve("BuildInfo.kt").writeText(
            """
            package com.scurab.zumpareader.desktop

            object BuildInfo {
                const val VERSION_NAME = "$version"
            }
            """.trimIndent() + "\n",
        )
    }
}

kotlin.sourceSets["main"].kotlin.srcDir(generateBuildInfo)

dependencies {
    implementation(project(":shared"))

    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.components.resources)

    //the same image loader the android app uses - coil 3 is multiplatform
    implementation(libs.coil.compose)
    implementation(libs.coil.network.ktor3)
    implementation(libs.ktor.client.okhttp)

    implementation(platform(libs.koin.bom))
    implementation(libs.koin.core)
    implementation(libs.koin.compose)

    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlin.stdlib)
}

/**
 * Loads the forum over the shared stack and prints what came back, without opening a window.
 * A quick way to check that `:shared` still works off Android - `./gradlew :appJvm:smoke`.
 */
tasks.register<JavaExec>("smoke") {
    group = "verification"
    description = "Loads the main page through :shared and prints the result"
    mainClass = "com.scurab.zumpareader.desktop.SmokeKt"
    classpath = sourceSets["main"].runtimeClasspath
}

compose.desktop {
    application {
        mainClass = "com.scurab.zumpareader.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "ZumpaReader"
            packageVersion = "1.0.0"
        }
    }
}
