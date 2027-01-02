/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.carlson.lyraime.data.git

import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import java.io.File
import java.nio.file.Files

class GitRepoStorageTest :
    StringSpec({
        "allows subdirectories under the root" {
            val root = Files.createTempDirectory("lyra-git-root").toFile()
            val repo = File(root, "repo").apply { mkdirs() }
            try {
                GitRepoStorage.isAllowed(root, repo) shouldBe true
            } finally {
                root.deleteRecursively()
            }
        }

        "rejects the root itself" {
            val root = Files.createTempDirectory("lyra-git-root").toFile()
            try {
                GitRepoStorage.isAllowed(root, root) shouldBe false
                GitRepoStorage.isRoot(root, root) shouldBe true
            } finally {
                root.deleteRecursively()
            }
        }

        "rejects paths outside the root" {
            val parent = Files.createTempDirectory("lyra-git-parent").toFile()
            val root = File(parent, "root").apply { mkdirs() }
            val outside = File(parent, "outside").apply { mkdirs() }
            try {
                GitRepoStorage.isAllowed(root, outside) shouldBe false
                GitRepoStorage.isAllowed(root, File(root, "../outside")) shouldBe false
            } finally {
                parent.deleteRecursively()
            }
        }

        "rejects symlinks escaping the root" {
            val parent = Files.createTempDirectory("lyra-git-symlink-parent").toFile()
            val root = File(parent, "root").apply { mkdirs() }
            val outside = File(parent, "outside").apply { mkdirs() }
            val link = File(root, "link")
            val created = runCatching {
                Files.createSymbolicLink(link.toPath(), outside.toPath())
            }.isSuccess
            try {
                if (created) {
                    GitRepoStorage.isAllowed(root, link) shouldBe false
                }
            } finally {
                parent.deleteRecursively()
            }
        }

        "lists only subdirectories in name order" {
            val root = Files.createTempDirectory("lyra-git-list").toFile()
            try {
                File(root, "b").mkdirs()
                File(root, "a").mkdirs()
                File(root, "file.txt").writeText("x")
                GitRepoStorage.listSubdirectories(root).map { it.name } shouldContainExactly listOf("a", "b")
            } finally {
                root.deleteRecursively()
            }
        }
    })
