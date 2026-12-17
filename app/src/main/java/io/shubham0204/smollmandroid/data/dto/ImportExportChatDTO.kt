/*
 * Copyright (C) 2026 Shubham Panchal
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

package io.shubham0204.smollmandroid.data.dto

import io.shubham0204.smollmandroid.data.Chat
import kotlinx.serialization.Serializable

@Serializable
data class ImportExportChatDTO(
    var name: String,
    val systemPrompt: String,
    var minP: Float = 0.1f,
    var temperature: Float = 0.8f,
    var nThreads: Int = 4,
    var useMmap: Boolean = true,
    var useMlock: Boolean = false,
    var nGpuLayers: Int = 0,
    var enableCpuInference: Boolean = true,
    var contextSize: Int = 0,
    var contextSizeConsumed: Int = 0,
    var chatTemplate: String = "",
    var isTask: Boolean = false,
    var messages: List<ImportExportChatMessageDTO> = emptyList(),
)

fun Chat.toImportExportChatDTO(): ImportExportChatDTO {
    return ImportExportChatDTO(
        name = name,
        systemPrompt = systemPrompt,
        minP = minP,
        temperature = temperature,
        nThreads = nThreads,
        useMmap = useMmap,
        useMlock = useMlock,
        nGpuLayers = nGpuLayers,
        enableCpuInference = enableCpuInference,
        contextSize = contextSize,
        contextSizeConsumed = contextSizeConsumed,
        chatTemplate = chatTemplate,
        isTask = isTask,
        messages = emptyList(),
    )
}

fun ImportExportChatDTO.toChat(): Chat {
    return Chat(
        name = name,
        systemPrompt = systemPrompt,
        minP = minP,
        temperature = temperature,
        nThreads = nThreads,
        useMmap = useMmap,
        useMlock = useMlock,
        nGpuLayers = nGpuLayers,
        enableCpuInference = enableCpuInference,
        contextSize = contextSize,
        contextSizeConsumed = contextSizeConsumed,
        chatTemplate = chatTemplate,
        isTask = isTask,
    )
}
