/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.link

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import java.io.File
import java.nio.file.Files

class QnnRuntimeStoreTest :
    StringSpec({
        val libraryNames =
            listOf(
                "libQnnHtpV81Stub.so",
                "libQnnHtpV81Skel.so",
                "libQnnHtp.so",
                "libQnnSystem.so",
                "libQnnHtpPrepare.so",
            )

        fun withDirs(block: (File, File) -> Unit) {
            val parent = Files.createTempDirectory("lyra-qnn-store").toFile()
            val root = File(parent, "qnn")
            val work = File(parent, "work")
            try {
                block(root, work)
            } finally {
                parent.deleteRecursively()
            }
        }

        fun writeLibs(
            dir: File,
            content: String,
        ) {
            dir.mkdirs()
            libraryNames.forEach { File(dir, it).writeText("$content-$it") }
        }

        "installs libraries directly under the qnn root and removes legacy artifacts" {
            withDirs { root, work ->
                File(root, "v81").mkdirs()
                File(root, "libQnnHtpV73Stub.so").writeText("stale")
                val stage = File(root.parentFile, "stage")
                writeLibs(stage, "new")

                val store = QnnRuntimeStore("v81", root, work)
                val libs = store.installFrom(stage)

                libs.allFiles().map { it.parentFile }.distinct() shouldContainExactly listOf(root)
                libs.allFiles().map { it.name }.sorted() shouldContainExactly libraryNames.sorted()
                File(root, "v81").exists() shouldBe false
                File(root, "libQnnHtpV73Stub.so").exists() shouldBe false
                libs.allFiles().all { !it.canWrite() } shouldBe true
                work.listFiles().orEmpty().size shouldBe 0
            }
        }

        "migrates an existing variant subdirectory to the flat layout" {
            withDirs { root, work ->
                val legacyDir = File(root, "v81")
                writeLibs(legacyDir, "legacy")

                val store = QnnRuntimeStore("v81", root, work)
                val libs = store.getInstalledLibs()!!

                libs.allFiles().map { it.parentFile }.distinct() shouldContainExactly listOf(root)
                libs.stub.readText() shouldBe "legacy-${libraryNames.first()}"
                legacyDir.exists() shouldBe false
                work.listFiles().orEmpty().size shouldBe 0
            }
        }

        "replaces existing flat libraries and removes the backup" {
            withDirs { root, work ->
                val oldStage = File(root.parentFile, "old-stage")
                val newStage = File(root.parentFile, "new-stage")
                writeLibs(oldStage, "old")
                writeLibs(newStage, "new")

                val store = QnnRuntimeStore("v81", root, work)
                store.installFrom(oldStage)
                val libs = store.installFrom(newStage)

                libs.stub.readText() shouldBe "new-${libraryNames.first()}"
                libs.prepare.readText() shouldBe "new-${libraryNames.last()}"
                work.listFiles().orEmpty().size shouldBe 0
            }
        }

        "restores the previous installation when a replacement fails" {
            withDirs { root, work ->
                val oldStage = File(root.parentFile, "old-stage")
                val newStage = File(root.parentFile, "new-stage")
                writeLibs(oldStage, "old")
                writeLibs(newStage, "new")

                QnnRuntimeStore("v81", root, work).installFrom(oldStage)
                var injectedFailure = false
                val failingStore =
                    QnnRuntimeStore("v81", root, work) { source, target ->
                        if (!injectedFailure && source.parentFile == newStage && target.name == libraryNames.last()) {
                            injectedFailure = true
                            false
                        } else {
                            moveQnnFile(source, target)
                        }
                    }

                runCatching { failingStore.installFrom(newStage) }.isFailure shouldBe true

                val restored = QnnRuntimeStore("v81", root, work).getInstalledLibs()!!
                restored.stub.readText() shouldBe "old-${libraryNames.first()}"
                restored.prepare.readText() shouldBe "old-${libraryNames.last()}"
                work.listFiles().orEmpty().size shouldBe 0
            }
        }
    })
