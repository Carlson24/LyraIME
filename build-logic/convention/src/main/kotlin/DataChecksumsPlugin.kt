/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

import kotlinx.serialization.Serializable
import org.gradle.api.DefaultTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.logging.LogLevel
import org.gradle.api.tasks.Delete
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register
import org.jetbrains.kotlin.com.google.common.hash.Hashing
import org.jetbrains.kotlin.com.google.common.io.ByteSource
import java.io.File
import java.nio.charset.Charset

/**
 * Add task generateDataChecksums
 */
class DataChecksumsPlugin : Plugin<Project> {
    companion object {
        const val TASK = "generateDataChecksums"
        const val CLEAN_TASK = "cleanDatacheksums"
        const val FILE_NAME = "checksums.json"
        const val EXTENSION_NAME = "dataChecksums"
    }

    override fun apply(target: Project) {
        val extension = target.extensions.create(EXTENSION_NAME, DataChecksumsExtension::class.java)
        val task = target.tasks.register<DataChecksumsTask>(TASK) {
            inputDir.set(target.assetsDir)
            extraInputDir.set(extension.extraInputDir)
            outputFile.set(target.assetsDir.resolve(FILE_NAME))
        }
        target.tasks.register<Delete>(CLEAN_TASK) {
            delete(target.assetsDir.resolve(FILE_NAME))
        }.also {
            target.tasks.findByName("clean")?.dependsOn(it)
        }
        target.tasks.configureEach {
            if (name.startsWith("merge") && name.endsWith("Assets")) {
                dependsOn(task)
            }
        }
    }

    abstract class DataChecksumsExtension {
        /** Additional generated assets directory, relative paths are kept in checksums. */
        abstract val extraInputDir: DirectoryProperty
    }

    abstract class DataChecksumsTask : DefaultTask() {
        @Serializable
        data class DataChecksums(
            val sha256: String,
            val files: Map<String, String>,
        )

        @get:PathSensitive(PathSensitivity.RELATIVE)
        @get:InputDirectory
        abstract val inputDir: DirectoryProperty

        @get:Optional
        @get:PathSensitive(PathSensitivity.RELATIVE)
        @get:InputDirectory
        abstract val extraInputDir: DirectoryProperty

        @get:OutputFile
        abstract val outputFile: RegularFileProperty

        private val file by lazy { outputFile.get().asFile }

        private fun serialize(files: Map<String, String>) {
            val checksums =
                DataChecksums(
                    Hashing
                        .sha256()
                        .hashString(
                            files.entries.joinToString { it.key + it.value },
                            Charset.defaultCharset(),
                        ).toString(),
                    files,
                )
            file.writeText(json.encodeToString(checksums))
        }

        private fun scan(
            root: File?,
            files: MutableMap<String, String>,
        ) {
            if (root == null || !root.isDirectory) return
            logger.log(LogLevel.DEBUG, "Scanning data assets: ${root.absolutePath}")
            root.walkTopDown()
                .filter { it.isFile && it.name != FILE_NAME }
                .forEach { dataFile ->
                    val relativePath = dataFile.relativeTo(root).invariantSeparatorsPath
                    files[relativePath] = sha256(dataFile)
                    var parent = dataFile.parentFile
                    while (parent != null && parent != root) {
                        files[parent.relativeTo(root).invariantSeparatorsPath] = ""
                        parent = parent.parentFile
                    }
                }
        }

        companion object {
            fun sha256(file: File): String = ByteSource.wrap(file.readBytes()).hash(Hashing.sha256()).toString()
        }

        @TaskAction
        fun execute() {
            val files = mutableMapOf<String, String>()
            scan(inputDir.orNull?.asFile, files)
            scan(extraInputDir.orNull?.asFile, files)
            serialize(files.toSortedMap())
        }
    }
}
