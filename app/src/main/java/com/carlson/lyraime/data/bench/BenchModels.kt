/*
 * SPDX-FileCopyrightText: 2015 - 2026 Rime community
 * SPDX-FileCopyrightText: 2026 LyraIME Contributors
 *
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.carlson.lyraime.data.bench

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File

@Serializable
data class BenchLatency(
    val mean: Double = 0.0,
    @SerialName("p50") val p50: Double = 0.0,
    @SerialName("p90") val p90: Double = 0.0,
    @SerialName("p95") val p95: Double = 0.0,
    @SerialName("p99") val p99: Double = 0.0,
    val max: Double = 0.0,
)

@Serializable
data class BenchBucket(
    val label: String = "",
    val count: Int = 0,
    val mean: Double = 0.0,
    @SerialName("p50") val p50: Double = 0.0,
    @SerialName("p90") val p90: Double = 0.0,
    @SerialName("p95") val p95: Double = 0.0,
    @SerialName("p99") val p99: Double = 0.0,
    val max: Double = 0.0,
)

@Serializable
data class ComponentTiming(
    val type: String = "",
    val prescription: String = "",
    @SerialName("class") val componentClass: String = "",
    @SerialName("namespace") val nameSpace: String = "",
    @SerialName("cost_us") val costUs: Long = 0,
    @SerialName("cost_ms") val costMs: Double = 0.0,
    val success: Boolean = true,
)

@Serializable
data class BenchResult(
    val schema: String = "",
    val sequences: Int = 0,
    @SerialName("keys_per_run") val keysPerRun: Int = 0,
    val repeat: Int = 0,
    val warmup: Int = 0,
    @SerialName("with_context") val withContext: Boolean = true,
    val maintenance: Boolean = true,
    val cancelled: Boolean = false,
    @SerialName("maintenance_ms") val maintenanceMs: Double = 0.0,
    @SerialName("select_schema_ms") val selectSchemaMs: Double = 0.0,
    @SerialName("cold_first_key_us") val coldFirstKeyUs: Double = 0.0,
    @SerialName("measured_s") val measuredS: Double = 0.0,
    val keys: Int = 0,
    @SerialName("unhandled_keys") val unhandledKeys: Int = 0,
    @SerialName("candidates_avg") val candidatesAvg: Double = 0.0,
    @SerialName("candidates_max") val candidatesMax: Int = 0,
    @SerialName("baseline_rss_mb") val baselineRssMb: Double = 0.0,
    @SerialName("peak_rss_mb") val peakRssMb: Double = 0.0,
    @SerialName("latency_us") val latency: BenchLatency = BenchLatency(),
    @SerialName("latency_buckets") val buckets: List<BenchBucket> = emptyList(),
    @SerialName("component_timing") val componentTiming: List<ComponentTiming> = emptyList(),
)

@Serializable
data class BenchSchema(
    val id: String,
    val name: String = "",
    val packageId: String = "",
)

data class BenchHistoryItem(
    val file: File,
    val createdAt: Long,
    val rawJson: String,
    val result: BenchResult,
)
