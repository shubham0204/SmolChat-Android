/*
 * Copyright (C) 2025 Shubham Panchal
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.shubham0204.smollmandroid.ui.screens.model_download

import android.app.ActivityManager
import android.content.Context
import io.shubham0204.smollmandroid.data.DEFAULT_GLOBAL_CONTEXT_SIZE
import kotlin.math.max
import kotlin.math.roundToLong

enum class RamCompatibilityStatus {
    FITS_COMFORTABLY,
    TIGHT_FIT,
    LIKELY_OOM,
}

data class DeviceRamInfo(
    val availableBytes: Long,
    val totalBytes: Long,
) {
    companion object {
        fun fromContext(context: Context): DeviceRamInfo? {
            val activityManager =
                context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                    ?: return null
            val memoryInfo = ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(memoryInfo)
            if (memoryInfo.totalMem <= 0L) return null
            return DeviceRamInfo(
                availableBytes = memoryInfo.availMem.coerceAtLeast(0L),
                totalBytes = memoryInfo.totalMem,
            )
        }
    }
}

data class RamCompatibilityEstimate(
    val status: RamCompatibilityStatus,
    val ggufSizeBytes: Long,
    val estimatedKvCacheBytes: Long,
    val estimatedRuntimeOverheadBytes: Long,
    val estimatedTotalRequiredBytes: Long,
    val availableRamBytes: Long,
    val totalRamBytes: Long,
)

object RamCompatibilityEstimator {
    private const val ONE_MB = 1024L * 1024L
    private const val MIN_KV_CACHE_2K_BYTES = 64L * ONE_MB
    private const val MAX_KV_CACHE_2K_BYTES = 512L * ONE_MB
    private const val MIN_RUNTIME_OVERHEAD_BYTES = 200L * ONE_MB

    private const val COMFORTABLE_HEADROOM_RATIO = 0.70
    private const val TIGHT_FIT_HEADROOM_RATIO = 0.90

    /**
     * Estimates total RAM required to load and run a GGUF file (weights + KV cache + ggml compute
     * buffers) and classifies compatibility against the device's available RAM.
     */
    fun estimate(
        ggufSizeBytes: Long,
        deviceRam: DeviceRamInfo,
        contextSize: Int = DEFAULT_GLOBAL_CONTEXT_SIZE,
    ): RamCompatibilityEstimate {
        val safeFileSize = ggufSizeBytes.coerceAtLeast(0L)
        val safeContextSize = contextSize.coerceAtLeast(512)

        val baseKvAt2k =
            (safeFileSize * 0.08)
                .roundToLong()
                .coerceIn(MIN_KV_CACHE_2K_BYTES, MAX_KV_CACHE_2K_BYTES)
        val kvCacheBytes = (baseKvAt2k * (safeContextSize.toDouble() / 2048.0)).roundToLong()
        val runtimeOverheadBytes =
            max(MIN_RUNTIME_OVERHEAD_BYTES, (safeFileSize * 0.15).roundToLong())
        val totalRequiredBytes = safeFileSize + kvCacheBytes + runtimeOverheadBytes

        val status =
            when {
                deviceRam.availableBytes <= 0L -> RamCompatibilityStatus.LIKELY_OOM
                totalRequiredBytes <=
                    (deviceRam.availableBytes * COMFORTABLE_HEADROOM_RATIO).roundToLong() ->
                    RamCompatibilityStatus.FITS_COMFORTABLY
                totalRequiredBytes <=
                    (deviceRam.availableBytes * TIGHT_FIT_HEADROOM_RATIO).roundToLong() ->
                    RamCompatibilityStatus.TIGHT_FIT
                else -> RamCompatibilityStatus.LIKELY_OOM
            }

        return RamCompatibilityEstimate(
            status = status,
            ggufSizeBytes = safeFileSize,
            estimatedKvCacheBytes = kvCacheBytes,
            estimatedRuntimeOverheadBytes = runtimeOverheadBytes,
            estimatedTotalRequiredBytes = totalRequiredBytes,
            availableRamBytes = deviceRam.availableBytes,
            totalRamBytes = deviceRam.totalBytes,
        )
    }

    fun formatBytesAsGbOrMb(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return if (gb < 1.0) {
            val mb = (bytes / (1024.0 * 1024.0)).roundToLong()
            "$mb MB"
        } else {
            String.format(java.util.Locale.US, "%.2f GB", gb)
        }
    }
}
