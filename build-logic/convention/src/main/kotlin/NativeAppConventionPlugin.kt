/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

@Suppress("unused")
class NativeAppConventionPlugin : NativeBaseConventionPlugin() {
    private val Project.librimeVersion: String
        get() =
            runCmd(
                "git -C app/src/main/jni/librime describe " +
                    "--tags --long --always --exclude=latest",
            )

    private val Project.openccVersion: String
        get() =
            runCmd(
                "git -C app/src/main/jni/OpenCC describe --tags --long --always",
            )

    private val Project.sherpaOnnxVersion: String
        get() =
            runCmd(
                "git -C app/src/main/jni/sherpa-onnx describe " +
                    "--tags --long --always --exclude=latest",
            )

    override fun apply(target: Project) {
        super.apply(target)

        target.extensions.configure<ApplicationExtension> {
            packaging {
                jniLibs {
                    useLegacyPackaging = true
                }
            }
            defaultConfig {
                buildConfigField("String", "LIBRIME_VERSION", "\"${target.librimeVersion}\"")
                buildConfigField("String", "OPENCC_VERSION", "\"${target.openccVersion}\"")
                buildConfigField("String", "SHERPA_ONNX_VERSION", "\"${target.sherpaOnnxVersion}\"")
            }
        }
    }
}
