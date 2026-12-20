/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.osfans.trime.core

/**
 * JNI bridge for the schema performance benchmark.
 *
 * Must only be used from the dedicated `:bench` process, where librime is not
 * already initialized by the IME.
 */
class RimeBench private constructor() {
    companion object {
        init {
            System.loadLibrary("rime_jni")
        }

        @Volatile
        private var progressListener: ((stage: Int, current: Int, total: Int) -> Unit)? = null

        fun setProgressListener(listener: ((stage: Int, current: Int, total: Int) -> Unit)?) {
            progressListener = listener
        }

        @JvmStatic
        fun onNativeProgress(stage: Int, current: Int, total: Int) {
            progressListener?.invoke(stage, current, total)
        }

        /**
         * Returns enabled schema entries formatted as `schema_id\tname`.
         */
        @JvmStatic
        external fun listSchemas(
            sharedDir: String,
            userDir: String,
            versionName: String,
        ): Array<String>

        /**
         * Runs the benchmark and returns the JSON report. An empty [corpus] uses
         * the built-in key sequences.
         */
        @JvmStatic
        external fun runBench(
            sharedDir: String,
            userDir: String,
            versionName: String,
            schema: String,
            corpus: Array<String>,
            warmup: Int,
            repeat: Int,
            withContext: Boolean,
            maintenance: Boolean,
        ): String

        @JvmStatic
        external fun cancel()
    }
}
