/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
import com.android.build.api.dsl.ApplicationExtension
import com.android.build.gradle.tasks.ExternalNativeBuildTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.Delete
import org.gradle.kotlin.dsl.register
import java.io.File

open class NativeBaseConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        target.pluginManager.apply("com.android.application")
        target.extensions.configure(ApplicationExtension::class.java) {
            ndkVersion = target.ndkVersion
            defaultConfig {
                @Suppress("UnstableApiUsage")
                externalNativeBuild {
                    cmake {
                        val args = mutableListOf("-DANDROID_STL=c++_static")
                        if (target.qnnSdkRoot != null) {
                            args.add("-DQNN_SDK_ROOT=${target.qnnSdkRoot}")
                        }
                        arguments(*args.toTypedArray())
                    }
                }
            }

            if (target.file("prebuilt").exists()) {
                sourceSets.getByName("main").jniLibs.directories.add("prebuilt")
            } else {
                externalNativeBuild {
                    cmake {
                        version = target.cmakeVersion
                        path("src/main/jni/CMakeLists.txt")
                    }
                }
            }

            // Pre-packaged voice runtime libs (onnxruntime + QNN DSP) are staged here
            sourceSets.getByName("main").jniLibs.directories.add(
                target.layout.buildDirectory.dir("generated/voiceJniLibs").get().asFile.absolutePath,
            )

            splits.abi {
                isEnable = true
                isUniversalApk = false
                reset()
                (target.buildAbiOverride?.split(",") ?: Versions.supportedAbis).forEach {
                    include(it)
                }
            }
        }
        registerCleanCxxTask(target)
        registerPatchApplyTask(target)
        registerVoiceRuntimePackagingTask(target)
    }

    private fun registerVoiceRuntimePackagingTask(project: Project) {
        val outDir = project.file("build/generated/voiceJniLibs")
        val abis = project.buildAbiOverride?.split(",") ?: Versions.supportedAbis.toList()

        val packageTask =
            project.tasks.register("packageVoiceRuntimeLibs") {
                group = "native"
                description = "Pre-package voice runtime libraries (onnxruntime) into the APK"
                outputs.dir(outDir)

                doLast {
                    if (project.file("prebuilt").exists()) {
                        project.logger.warn(
                            "app/prebuilt exists; voice runtime pre-packaging skipped " +
                                "(prebuilt/ must include the runtime .so libraries)",
                        )
                        return@doLast
                    }

                    // libonnxruntime.so — produced locally by the sherpa-onnx native build
                    for (abi in abis) {
                        val onnx =
                            project.fileTree(project.file(".cxx")).matching {
                                include("**/onnxruntime-android-*/jni/$abi/libonnxruntime.so")
                            }.firstOrNull()
                                ?: error(
                                    "libonnxruntime.so for $abi not found under .cxx. " +
                                        "Run the external native build first.",
                                )
                        val targetDir = File(outDir, abi).apply { mkdirs() }
                        val dest = File(targetDir, "libonnxruntime.so")
                        if (!dest.exists() || dest.length() != onnx.length()) {
                            onnx.copyTo(dest, overwrite = true)
                            project.logger.lifecycle("Pre-packaged libonnxruntime.so ($abi)")
                        }
                    }
                }
            }

        project.tasks.withType(ExternalNativeBuildTask::class.java).configureEach {
            // Order after the native build so the .so files exist, but do not force
            // unrelated variants to build (mustRunAfter only affects tasks in the graph).
            packageTask.get().mustRunAfter(this)
        }

        // Package the staged libs into the APK before native lib merging
        project.tasks.configureEach {
            val isMergeConsumer =
                (name.startsWith("merge") && name.endsWith("NativeLibs")) ||
                    (name.startsWith("merge") && name.endsWith("JniLibFolders"))
            if (isMergeConsumer) {
                dependsOn(packageTask)
            }
        }
    }

    private fun registerPatchApplyTask(project: Project) {
        val rootDir = project.rootDir
        val jniDir = "app/src/main/jni"
        val qnnMacrosHeader = project.file("src/main/jni/sherpa-onnx/sherpa-onnx/csrc/qnn/macros.h")
        val rimeApiH = project.file("src/main/jni/librime/src/rime_api.h")
        val luaCmake = project.file("src/main/jni/librime-plugins/librime-lua/CMakeLists.txt")
        val jsonnetStdlibCmake = project.file("src/main/jni/jsonnet/stdlib/CMakeLists.txt")
        val applyPatches =
            project.tasks.register("applyNativePatches") {
                group = "native"
                description = "Apply patches required for native build (sherpa-onnx-qnn + librime-custom + librime-plugins + jsonnet)"
                doLast {
                    ProcessBuilder(
                        "git",
                        "apply",
                        "--directory=$jniDir/sherpa-onnx",
                        "patches/sherpa-onnx-qnn.patch",
                    ).directory(rootDir).inheritIO().start().waitFor()
                    ProcessBuilder(
                        "git",
                        "apply",
                        "--directory=$jniDir/librime",
                        "patches/librime-custom.patch",
                    ).directory(rootDir).inheritIO().start().waitFor()
                    ProcessBuilder(
                        "git",
                        "apply",
                        "--directory=$jniDir/librime-plugins/librime-lua",
                        "patches/librime-lua.patch",
                    ).directory(rootDir).inheritIO().start().waitFor()
                    ProcessBuilder(
                        "git",
                        "apply",
                        "--directory=$jniDir/jsonnet",
                        "patches/jsonnet-crosscompile.patch",
                    ).directory(rootDir).inheritIO().start().waitFor()
                }
                outputs.upToDateWhen {
                    (qnnMacrosHeader.exists() && qnnMacrosHeader.readText().contains("QNN fatal error")) &&
                        (rimeApiH.exists() && rimeApiH.readText().contains("char* type;")) &&
                        (luaCmake.exists() && luaCmake.readText().contains("lua-utf8")) &&
                        (jsonnetStdlibCmake.exists() && jsonnetStdlibCmake.readText().contains("to_c_array.py"))
                }
            }

        project.tasks.withType(ExternalNativeBuildTask::class.java).configureEach {
            dependsOn(applyPatches)
        }
    }

    private fun registerCleanCxxTask(project: Project) {
        project
            .tasks.register<Delete>("cleanCxxIntermediates") {
                delete(project.file(".cxx"))
            }.also {
                project.cleanTask.dependsOn(it)
            }
    }
}
