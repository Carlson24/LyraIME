/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.provider

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import java.io.File
import java.nio.file.Files

class AppDataDocumentStoreTest :
    StringSpec({
        fun withStore(block: (AppDataDocumentStore, File, File, File) -> Unit) {
            val parent = Files.createTempDirectory("lyra-documents").toFile()
            val external = File(parent, "external").apply { mkdirs() }
            val internal = File(parent, "internal").apply { mkdirs() }
            val outside = File(parent, "outside").apply { mkdirs() }
            try {
                val store = AppDataDocumentStore(
                    listOf(
                        AppDataDocumentStore.DataRoot(
                            AppDataDocumentStore.ROOT_ID_EXTERNAL,
                            AppDataDocumentId.Root.EXTERNAL,
                            external,
                        ),
                        AppDataDocumentStore.DataRoot(
                            AppDataDocumentStore.ROOT_ID_INTERNAL,
                            AppDataDocumentId.Root.INTERNAL,
                            internal,
                        ),
                    ),
                )
                block(store, external, internal, outside)
            } finally {
                parent.deleteRecursively()
            }
        }

        "maps namespaced and legacy ids to independent roots" {
            withStore { store, external, internal, _ ->
                File(external, "files/sample.txt").apply {
                    parentFile?.mkdirs()
                    writeText("external")
                }
                File(internal, "files/sample.txt").apply {
                    parentFile?.mkdirs()
                    writeText("internal")
                }

                store.resolveExisting("ext:files/sample.txt").file.readText() shouldBe "external"
                store.resolveExisting("int:files/sample.txt").file.readText() shouldBe "internal"
                store.resolveExisting("files/sample.txt").file.readText() shouldBe "external"
                store.resolveExisting("ext:").file shouldBe external.canonicalFile
                store.resolveExisting("int:").file shouldBe internal.canonicalFile
            }
        }

        "rejects traversal, absolute paths and symlink escapes" {
            withStore { store, external, internal, outside ->
                File(outside, "secret.txt").writeText("secret")
                File(internal, "files").mkdirs()
                runCatching {
                    Files.createSymbolicLink(File(internal, "link").toPath(), outside.toPath())
                }

                listOf("ext:../external/files", "ext:files/../../outside/secret.txt", "/etc/hosts", "int:link/secret.txt")
                    .forEach { id ->
                        runCatching { store.resolveExisting(id) }.isFailure shouldBe true
                    }
            }
        }

        "supports create, rename, recursive copy and delete" {
            withStore { store, _, _, _ ->
                File(store.resolveExisting("ext:").file, "dir").mkdirs()
                val created = store.create("ext:dir", false, "a.txt")
                created.docId shouldBe "ext:dir/a.txt"
                created.file.writeText("hello")

                val copy = store.copy("ext:dir", "ext:")
                copy.docId shouldBe "ext:dir (2)"
                File(copy.file, "a.txt").readText() shouldBe "hello"

                val renamed = store.rename("ext:dir/a.txt", "b.txt")
                renamed.docId shouldBe "ext:dir/b.txt"
                File(copy.file, "b.txt").exists() shouldBe false

                store.delete("ext:dir (2)")
                copy.file.exists() shouldBe false
                store.resolveExisting("ext:dir/b.txt").file.readText() shouldBe "hello"
            }
        }

        "moves files and directories, including across roots" {
            withStore { store, external, internal, _ ->
                File(external, "files/a.txt").apply {
                    parentFile?.mkdirs()
                    writeText("a")
                }
                File(internal, "cache").mkdirs()

                val moved = store.move("ext:files/a.txt", "ext:files", "int:cache")
                moved.docId shouldBe "int:cache/a.txt"
                File(internal, "cache/a.txt").readText() shouldBe "a"
                File(external, "files/a.txt").exists() shouldBe false
            }
        }

        "rejects copying or moving a directory into its own subtree" {
            withStore { store, _, _, _ ->
                File(store.resolveExisting("ext:").file, "a/b").mkdirs()
                runCatching { store.copy("ext:a", "ext:a/b") }.isFailure shouldBe true
                runCatching { store.move("ext:a", "ext:", "ext:a/b") }.isFailure shouldBe true
            }
        }

        "rejects mutations of root documents" {
            withStore { store, _, _, _ ->
                listOf("ext:", "int:").forEach { rootId ->
                    runCatching { store.delete(rootId) }.isFailure shouldBe true
                    runCatching { store.rename(rootId, "renamed") }.isFailure shouldBe true
                    runCatching { store.copy(rootId, "ext:") }.isFailure shouldBe true
                    runCatching { store.move(rootId, null, "int:") }.isFailure shouldBe true
                }
            }
        }

        "selects files by name within a root and honors the result limit" {
            withStore { store, external, internal, _ ->
                File(external, "files").mkdirs()
                File(external, "files/alpha.txt").writeText("a")
                File(external, "cache").mkdirs()
                File(external, "cache/beta.txt").writeText("b")
                File(internal, "files").mkdirs()
                File(internal, "files/alpha-internal.txt").writeText("i")

                store.search(AppDataDocumentStore.ROOT_ID_EXTERNAL, "alpha").map { it.docId } shouldContainExactly
                    listOf("ext:files/alpha.txt")
                store.search(AppDataDocumentStore.LEGACY_ROOT_ID_FILES, "alpha").map { it.docId } shouldContainExactly
                    listOf("ext:files/alpha.txt")
                store.search(AppDataDocumentStore.ROOT_ID_EXTERNAL, "txt", limit = 1).size shouldBe 1
            }
        }

        "checks child relationships per root" {
            withStore { store, external, internal, _ ->
                File(external, "files").mkdirs()
                File(external, "files/a.txt").writeText("a")
                File(internal, "files/a.txt").apply {
                    parentFile?.mkdirs()
                    writeText("a")
                }

                store.isChildDocument("ext:", "ext:files/a.txt") shouldBe true
                store.isChildDocument("ext:files", "ext:files/a.txt") shouldBe true
                store.isChildDocument("ext:files", "ext:files") shouldBe false
                store.isChildDocument("int:files", "ext:files/a.txt") shouldBe false
                store.isChildDocument("ext:files", "ext:missing") shouldBe false
            }
        }
    })
