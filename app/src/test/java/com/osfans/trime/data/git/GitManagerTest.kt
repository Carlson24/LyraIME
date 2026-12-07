/*
 * SPDX-FileCopyrightText: 2026 Rime community
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package com.osfans.trime.data.git

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.StringSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import org.eclipse.jgit.api.Git
import java.io.File
import java.nio.file.Files

class GitManagerTest :
    StringSpec({
        "init, stage, commit, log and diff" {
            val dir = Files.createTempDirectory("lyra-git-basic").toFile()
            try {
                GitManager.init(dir, "master", null).isRepository shouldBe true
                File(dir, "default.yaml").writeText("patch:\n  schema_list: []\n")

                GitManager.status(dir).isRepository shouldBe true
                GitManager.changes(dir).any { it.path == "default.yaml" } shouldBe true

                GitManager.stage(dir, listOf("default.yaml"))
                val commit = GitManager.commit(dir, "initial", "Test", "test@example.com")
                commit.message shouldBe "initial"
                commit.shortId.length shouldBe 7

                val log = GitManager.log(dir)
                log.size shouldBe 1
                log.first().shortId shouldBe commit.shortId

                val files = GitManager.commitFiles(dir, commit.id)
                files.any { it.path == "default.yaml" } shouldBe true
                GitManager.commitDiff(dir, commit.id, "default.yaml").isNotBlank() shouldBe true

                GitManager.status(dir).clean shouldBe true
            } finally {
                dir.deleteRecursively()
            }
        }

        "branches, clean and reset" {
            val dir = Files.createTempDirectory("lyra-git-branches").toFile()
            try {
                GitManager.init(dir, "master", null)
                File(dir, "default.yaml").writeText("a\n")
                GitManager.stage(dir, listOf("default.yaml"))
                GitManager.commit(dir, "base", "Test", "test@example.com")

                GitManager.createBranch(dir, "feature")
                GitManager.checkoutLocal(dir, "feature")
                GitManager.status(dir).branch shouldBe "feature"
                GitManager.branches(dir).any { it.name == "feature" && it.current } shouldBe true

                File(dir, "scratch.txt").writeText("scratch")
                GitManager.clean(dir)
                File(dir, "scratch.txt").exists() shouldBe false

                File(dir, "default.yaml").writeText("changed\n")
                GitManager.resetHard(dir)
                File(dir, "default.yaml").readText() shouldBe "a\n"
            } finally {
                dir.deleteRecursively()
            }
        }

        "clone, push and fast-forward pull over local transport" {
            val origin = Files.createTempDirectory("lyra-git-origin").toFile()
            val first = Files.createTempDirectory("lyra-git-first").toFile()
            val second = Files.createTempDirectory("lyra-git-second").toFile()
            val firstTarget = File(first, "repo")
            val secondTarget = File(second, "repo")
            try {
                Git.init().setBare(true).setDirectory(origin).call().use {}
                val url = origin.toURI().toString()

                GitManager.clone(url, firstTarget, "", null, null, null)
                    .isRepository shouldBe true

                File(firstTarget, "a.txt").writeText("a\n")
                GitManager.stage(firstTarget, listOf("a.txt"))
                GitManager.commit(firstTarget, "add a", "Test", "test@example.com")
                GitManager.push(firstTarget, null, null, null).successful shouldBe true

                GitManager.clone(url, secondTarget, "", null, null, null)
                    .isRepository shouldBe true
                File(secondTarget, "a.txt").readText() shouldBe "a\n"

                File(secondTarget, "b.txt").writeText("b\n")
                GitManager.stage(secondTarget, listOf("b.txt"))
                GitManager.commit(secondTarget, "add b", "Test", "test@example.com")
                GitManager.push(secondTarget, null, null, null).successful shouldBe true

                val pulled = GitManager.pull(
                    firstTarget,
                    null,
                    null,
                    GitPullMode.FAST_FORWARD,
                    null,
                )
                pulled.successful shouldBe true
                pulled.conflicts shouldBe emptyList()
                File(firstTarget, "b.txt").exists() shouldBe true
                GitManager.status(firstTarget).behind shouldBe 0
                GitManager.status(firstTarget).ahead shouldBe 0
            } finally {
                origin.deleteRecursively()
                first.deleteRecursively()
                second.deleteRecursively()
            }
        }

        "discard paths restores tracked files and removes untracked paths" {
            val dir = Files.createTempDirectory("lyra-git-discard").toFile()
            try {
                GitManager.init(dir, "master", null)
                File(dir, "a.txt").writeText("base\n")
                GitManager.stage(dir, listOf("a.txt"))
                GitManager.commit(dir, "base", "Test", "test@example.com")

                File(dir, "a.txt").writeText("changed\n")
                File(dir, "untracked.txt").writeText("untracked\n")
                File(dir, "untracked-dir").mkdirs()
                File(dir, "untracked-dir/b.txt").writeText("nested\n")

                GitManager.discardPaths(
                    dir,
                    listOf("a.txt", "untracked.txt", "untracked-dir"),
                )

                File(dir, "a.txt").readText() shouldBe "base\n"
                File(dir, "untracked.txt").exists() shouldBe false
                File(dir, "untracked-dir").exists() shouldBe false
            } finally {
                dir.deleteRecursively()
            }
        }

        "fast-forward pull with unstaged changes reports the modified files" {
            val origin = Files.createTempDirectory("lyra-git-dirty-origin").toFile()
            val first = Files.createTempDirectory("lyra-git-dirty-first").toFile()
            val second = Files.createTempDirectory("lyra-git-dirty-second").toFile()
            val firstTarget = File(first, "repo")
            val secondTarget = File(second, "repo")
            try {
                Git.init().setBare(true).setDirectory(origin).call().use {}
                val url = origin.toURI().toString()

                GitManager.clone(url, firstTarget, "", null, null, null)
                File(firstTarget, "a.txt").writeText("base\n")
                GitManager.stage(firstTarget, listOf("a.txt"))
                GitManager.commit(firstTarget, "base", "Test", "test@example.com")
                GitManager.push(firstTarget, null, null, null).successful shouldBe true

                GitManager.clone(url, secondTarget, "", null, null, null)

                File(firstTarget, "a.txt").writeText("remote\n")
                GitManager.stage(firstTarget, listOf("a.txt"))
                GitManager.commit(firstTarget, "remote change", "Test", "test@example.com")
                GitManager.push(firstTarget, null, null, null).successful shouldBe true

                File(secondTarget, "a.txt").writeText("local\n")

                val error = shouldThrow<GitUnstagedChangesException> {
                    GitManager.pull(
                        secondTarget,
                        null,
                        null,
                        GitPullMode.FAST_FORWARD,
                        null,
                    )
                }
                error.paths shouldContain "a.txt"
            } finally {
                origin.deleteRecursively()
                first.deleteRecursively()
                second.deleteRecursively()
            }
        }

        "merge pull reports conflicting files" {
            val origin = Files.createTempDirectory("lyra-git-conflict-origin").toFile()
            val first = Files.createTempDirectory("lyra-git-conflict-first").toFile()
            val second = Files.createTempDirectory("lyra-git-conflict-second").toFile()
            val firstTarget = File(first, "repo")
            val secondTarget = File(second, "repo")
            try {
                Git.init().setBare(true).setDirectory(origin).call().use {}
                val url = origin.toURI().toString()

                GitManager.clone(url, firstTarget, "", null, null, null)
                File(firstTarget, "a.txt").writeText("base\n")
                GitManager.stage(firstTarget, listOf("a.txt"))
                GitManager.commit(firstTarget, "base", "Test", "test@example.com")
                GitManager.push(firstTarget, null, null, null).successful shouldBe true

                GitManager.clone(url, secondTarget, "", null, null, null)

                File(firstTarget, "a.txt").writeText("remote\n")
                GitManager.stage(firstTarget, listOf("a.txt"))
                GitManager.commit(firstTarget, "remote change", "Test", "test@example.com")
                GitManager.push(firstTarget, null, null, null).successful shouldBe true

                File(secondTarget, "a.txt").writeText("local\n")
                GitManager.stage(secondTarget, listOf("a.txt"))
                GitManager.commit(secondTarget, "local change", "Test", "test@example.com")

                val outcome = GitManager.pull(
                    secondTarget,
                    null,
                    null,
                    GitPullMode.MERGE,
                    null,
                )
                outcome.successful shouldBe false
                outcome.conflicts shouldContain "a.txt"
                GitManager.changes(secondTarget).any {
                    it.path == "a.txt" && it.kind == GitChangeKind.CONFLICTING
                } shouldBe true
            } finally {
                origin.deleteRecursively()
                first.deleteRecursively()
                second.deleteRecursively()
            }
        }

        "non repository status does not throw" {
            val dir = Files.createTempDirectory("lyra-git-plain").toFile()
            try {
                val status = GitManager.status(dir)
                status.isRepository shouldBe false
                status.error shouldBe null
                GitManager.isRepository(dir) shouldBe false
                GitManager.remoteUrl(dir) shouldBe null
            } finally {
                dir.deleteRecursively()
            }
        }
    })
