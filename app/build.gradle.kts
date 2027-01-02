/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
@file:Suppress("UnstableApiUsage")

import org.gradle.api.GradleException
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.HexFormat
import java.util.zip.ZipInputStream

plugins {
    id("com.carlson.lyraime.app-convention")
    id("com.carlson.lyraime.native-app-convention")
    id("com.carlson.lyraime.data-checksums")
    id("com.carlson.lyraime.native-cache-hash")
    alias(libs.plugins.aboutlibraries)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// OpenCC data is downloaded at build time and extracted into the bundled assets.
val openccVersion = project.openccVersion
val openccResourcesSha256 = project.openccResourcesSha256.lowercase()
val openccResourcesUrl =
    "https://github.com/BYVoid/OpenCC/releases/download/ver.$openccVersion/opencc-v$openccVersion-resources.zip"
val openccResourcesArchive = file("opencc-v$openccVersion-resources.zip")
val openccSharedDataDir = layout.projectDirectory.dir("src/main/assets/shared/opencc")

android {
    namespace = "com.carlson.lyraime"
    compileSdk = 37
    compileSdkMinor = 2
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "com.carlson.lyraime"
        minSdk = 30
        targetSdk = 37
        versionCode = LocalDate.now(ZoneId.of("Asia/Shanghai")).format(DateTimeFormatter.BASIC_ISO_DATE).toInt()
        versionName = "6.0.0"

        buildConfigField("String", "BUILDER", "\"${project.builder}\"")
        buildConfigField("long", "BUILD_TIMESTAMP", project.buildTimestamp)
        buildConfigField("String", "BUILD_COMMIT_HASH", "\"${project.buildCommitHash}\"")
        buildConfigField("String", "BUILD_GIT_REPO", "\"${project.buildGitRepo}\"")
        buildConfigField("String", "BUILD_VERSION_NAME", "\"${project.buildVersionName}\"")
        buildConfigField("boolean", "QNN_SUPPORTED", "${project.qnnSdkRoot != null}")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfig =
                project.signKeyFile?.let {
                    signingConfigs.create("release") {
                        storeFile = it
                        storePassword = project.signKeyStorePwd
                        keyAlias = project.signKeyAlias
                        keyPassword = project.signKeyPwd
                        enableV1Signing = true
                        enableV2Signing = true
                        enableV3Signing = true
                        enableV4Signing = true
                    }
                }

            resValue("string", "trime_app_name", "@string/app_name_release")
        }
        debug {
            applicationIdSuffix = ".debug"

            resValue("string", "trime_app_name", "@string/app_name_debug")
        }
        all {
            // remove META-INF/version-control-info.textproto
            @Suppress("UnstableApiUsage")
            vcsInfo.include = false
        }
    }

    sourceSets {
        getByName("main") {
            // Bundled read-only assets that should not be extracted to Android/data
            assets.directories.add("src/main/builtin-assets")
        }
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
        compose = true
        resValues = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_25
        targetCompatibility = JavaVersion.VERSION_25
    }

    // hack workaround lint gradle 8.0.2
    lint {
        checkReleaseBuilds = false
    }

    testOptions {
        unitTests.all {
            it.useJUnitPlatform()
        }
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    packaging {
        resources {
            excludes +=
                setOf(
                    "/META-INF/*.version",
                    "/META-INF/*.kotlin_module",
                    "/META-INF/androidx/**",
                    "/META-INF/com/android/build/gradle/app-metadata.properties",
                    "/META-INF/LICENSE.md",
                    "/DebugProbesKt.bin",
                    "/kotlin-tooling-metadata.json",
                )
        }
    }
}

val downloadOpenCCResources = tasks.register("downloadOpenCCResources") {
    group = "build"
    description = "Download and extract OpenCC $openccVersion shared resources"

    inputs.property("openccVersion", openccVersion)
    inputs.property("openccResourcesUrl", openccResourcesUrl)
    inputs.property("openccResourcesSha256", openccResourcesSha256)
    outputs.file(openccResourcesArchive)
    outputs.dir(openccSharedDataDir)

    doLast {
        fun File.sha256Hex(): String {
            val digest = MessageDigest.getInstance("SHA-256")
            inputStream().use { input ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            }
            return HexFormat.of().formatHex(digest.digest())
        }

        val archive = openccResourcesArchive
        if (!archive.isFile || archive.sha256Hex() != openccResourcesSha256) {
            archive.parentFile?.mkdirs()
            val part = File(archive.parentFile, "${archive.name}.part")
            logger.lifecycle("Downloading OpenCC $openccVersion resources...")
            try {
                URI(openccResourcesUrl).toURL().openConnection().apply {
                    connectTimeout = 30_000
                    readTimeout = 120_000
                }.getInputStream().use { input ->
                    part.outputStream().use { output -> input.copyTo(output) }
                }
                val actual = part.sha256Hex()
                if (actual != openccResourcesSha256) {
                    throw GradleException(
                        "OpenCC resources SHA256 mismatch for $openccResourcesUrl: " +
                            "expected $openccResourcesSha256, got $actual. " +
                            "Update openccResourcesSha256 for OpenCC $openccVersion.",
                    )
                }
                if (archive.exists() && !archive.delete()) {
                    throw GradleException("Cannot replace ${archive.absolutePath}")
                }
                if (!part.renameTo(archive)) {
                    part.copyTo(archive, overwrite = true)
                    part.delete()
                }
            } catch (e: Exception) {
                part.delete()
                if (e is GradleException) throw e
                throw GradleException("Failed to download OpenCC resources from $openccResourcesUrl", e)
            }
        }

        val outputDir = openccSharedDataDir.asFile
        outputDir.deleteRecursively()
        if (!outputDir.mkdirs()) {
            throw GradleException("Cannot create ${outputDir.absolutePath}")
        }
        val root = outputDir.canonicalFile
        ZipInputStream(archive.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val target = File(root, entry.name).canonicalFile
                if (target != root && !target.path.startsWith(root.path + File.separator)) {
                    throw GradleException("Unsafe path in OpenCC resources zip: ${entry.name}")
                }
                if (entry.isDirectory) {
                    target.mkdirs()
                } else {
                    target.parentFile?.mkdirs()
                    target.outputStream().use { output -> zip.copyTo(output) }
                }
                zip.closeEntry()
            }
        }
        logger.lifecycle("Extracted OpenCC $openccVersion resources to ${outputDir.absolutePath}")
    }
}

tasks.named("generateDataChecksums") {
    dependsOn(downloadOpenCCResources)
}

aboutLibraries {
    collect {
        configPath.set(file("licenses").takeIf { it.exists() })
        fetchRemoteLicense.set(false)
        fetchRemoteFunding.set(false)
        includePlatform.set(false)
    }
    export {
        excludeFields.set(
            setOf("generated", "developers", "organization", "scm", "funding", "content"),
        )
    }
}

base {
    // https://www.norio.be/blog/archivesBaseName-removed-from-gradle9.html
    archivesName = "${android.defaultConfig.applicationId}-$buildVersionName"
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

kotlin {
    compilerOptions {
        // https://youtrack.jetbrains.com/issue/KT-55947
        jvmTarget.set(JvmTarget.JVM_25)
    }
}

dependencies {
    ksp(project(":codegen"))
    implementation(libs.kotlinx.coroutines)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.paging.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.autofill)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.transition)
    implementation(libs.material)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.paging.runtime.ktx)
    implementation(libs.androidx.recyclerview)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.room.paging)
    implementation(libs.androidx.viewpager2)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.flexbox)
    implementation(libs.bravh)
    implementation(libs.timber)
    implementation(libs.xxpermissions)
    implementation(libs.kodein.di)
    implementation(libs.snakeyaml)
    implementation(libs.okhttp)
    implementation(libs.splitties.bitflags)
    implementation(libs.splitties.systemservices)
    implementation(libs.splitties.views.dsl)
    implementation(libs.splitties.views.dsl.constraintlayout)
    implementation(libs.splitties.views.dsl.coordinatorlayout)
    implementation(libs.splitties.views.dsl.recyclerview)
    implementation(libs.splitties.views.recyclerview)
    implementation(libs.aboutlibraries.core)
    implementation(fileTree("libs") { include("*.aar") })
    implementation(libs.iconics.core)
    implementation(libs.community.material.typeface) {
        artifact { type = "aar" }
    }
    implementation(libs.androidsvg.aar)
    implementation(libs.sora.editor)
    implementation(libs.gson)
    implementation(libs.jcodings)
    implementation(libs.joni)
    implementation(libs.snakeyaml.engine)
    implementation(libs.eclipse.jdt.annotation)
    implementation(libs.documentfile)
    implementation(libs.splitties.resources)
    implementation(libs.coordinatorlayout)

    // Miuix (Compose Multiplatform UI)
    implementation(libs.miuix.ui)
    implementation(libs.miuix.preference)
    implementation(libs.miuix.nav)
    implementation(libs.miuix.icons.symbol)

    // Git (JGit 7 requires Android 14 / API 34 APIs natively; UI hidden below API 34)
    implementation(libs.jgit)
    implementation(libs.jgit.ssh.jsch) {
        exclude(group = "com.jcraft", module = "jsch")
    }
    implementation(libs.jsch)
    implementation(libs.bouncycastle)
    implementation(libs.bouncycastle.pgp)
    implementation(libs.slf4j.nop)

    // TOML parser (plum recipe catalog)
    implementation(libs.tomlj)

    // Testing
    testImplementation(libs.kotest.runner.junit5)
    testImplementation(libs.kotest.assertions.core)
    androidTestImplementation(libs.junit)
}

val generateThemeSchema = tasks.register<Exec>("generateThemeSchema") {
    group = "build"
    description = "Generate theme schema Lua validator, LuaLS stubs and defaults docs"
    workingDir(rootProject.projectDir)
    commandLine("python3", "script/generate_theme_schema.py")
}

val checkThemeSchema = tasks.register<Exec>("checkThemeSchema") {
    group = "verification"
    description = "Verify generated theme schema outputs are up to date"
    workingDir(rootProject.projectDir)
    commandLine("python3", "script/generate_theme_schema.py", "--check")
}

tasks.named("preBuild") {
    dependsOn(checkThemeSchema)
}

configurations {
    all {
        // remove Baseline Profile Installer or whatever it is...
        exclude(group = "androidx.profileinstaller", module = "profileinstaller")
    }
}
