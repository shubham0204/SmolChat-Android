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

package io.shubham0204.smollmandroid.llm

import android.util.Log
import io.shubham0204.smollm.SmolLM
import io.shubham0204.smollmandroid.data.AppDB
import io.shubham0204.smollmandroid.data.Chat
import io.shubham0204.smollmandroid.llm.tools.ToolRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.measureTime

private const val LOGTAG = "[SmolLMManager-Kt]"
private val LOGD: (String) -> Unit = { Log.d(LOGTAG, it) }

private const val MAX_TOOL_ITERATIONS = 5

@Single
class SmolLMManager(
    private val appDB: AppDB,
    private val toolRegistry: ToolRegistry,
) {
    private val instance = SmolLM()

    // Use ReentrantLock for thread-safe state management without suspending
    private val stateLock = ReentrantLock()

    @Volatile
    private var responseGenerationJob: Job? = null

    @Volatile
    private var modelInitJob: Job? = null

    @Volatile
    private var chat: Chat? = null

    // Use java.util.concurrent.atomic for better thread safety
    val isInstanceLoaded = AtomicBoolean(false)

    @Volatile
    var isInferenceOn = false
        private set

    data class SmolLMResponse(
        val response: String,
        val generationSpeed: Float,
        val generationTimeSecs: Int,
        val contextLengthUsed: Int,
        val usedJinjaTemplate: Boolean = true,
        val timeToFirstTokenSecs: Float = 0f,
    )

    fun load(
        chat: Chat,
        modelPath: String,
        params: SmolLM.InferenceParams = SmolLM.InferenceParams(),
        onError: (Exception) -> Unit,
        onSuccess: () -> Unit,
    ) {
        stateLock.withLock {
            // Cancel any existing load operation
            modelInitJob?.cancel()

            try {
                this.chat = chat
                modelInitJob = CoroutineScope(Dispatchers.Default).launch {
                    try {
                        instance.load(modelPath, params)
                        LOGD("Model loaded")

                        if (chat.systemPrompt.isNotEmpty()) {
                            instance.addSystemPrompt(chat.systemPrompt)
                            LOGD("System prompt added")
                        }

                        if (!chat.isTask) {
                            appDB.getMessagesForModel(chat.id).forEach { message ->
                                if (message.isUserMessage) {
                                    instance.addUserMessage(message.message)
                                    LOGD("User message added: ${message.message}")
                                } else {
                                    instance.addAssistantMessage(message.message)
                                    LOGD("Assistant message added: ${message.message}")
                                }
                            }
                        }

                            applyToolsToLoadedInstance()

                        withContext(Dispatchers.Main) {
                            isInstanceLoaded.set(true)
                            onSuccess()
                        }
                    } catch (e: CancellationException) {
                        LOGD("Model loading cancelled")
                        throw e
                    } catch (e: Exception) {
                        LOGD("Error loading model: ${e.message}")
                        withContext(Dispatchers.Main) {
                            onError(e)
                        }
                    }
                }
            } catch (e: Exception) {
                onError(e)
            }
        }
    }

    fun unload() {
        stateLock.withLock {
            // Cancel jobs
            responseGenerationJob.safeCancelJobIfActive()
            modelInitJob.safeCancelJobIfActive()

            isInstanceLoaded.set(false)
            chat = null

            // Close synchronously to prevent race with subsequent load()
            try {
                instance.close()
            } catch (e: Exception) {
                LOGD("Error closing instance: ${e.message}")
            }
        }
    }

    fun supportsTools(): Boolean = isInstanceLoaded.get() && instance.supportsTools()

    fun refreshTools() {
        if (isInstanceLoaded.get()) {
            applyToolsToLoadedInstance()
        }
    }

    private fun applyToolsToLoadedInstance() {
        if (instance.supportsTools() && toolRegistry.isToolsEnabled()) {
            val toolsJson = toolRegistry.getActiveToolsJson()
            instance.setTools(toolsJson)
            LOGD("Applied tools to model: ${toolRegistry.getActiveTools().map { it.name }}")
        } else {
            instance.clearTools()
        }
    }

    @OptIn(FlowPreview::class)
    fun getResponse(
        query: String,
        responseTransform: (String) -> String,
        onPartialResponseGenerated: (String) -> Unit,
        onSuccess: (SmolLMResponse) -> Unit,
        onCancelled: () -> Unit,
        onError: (Exception) -> Unit,
        onToolStatusUpdate: (String?) -> Unit = {},
    ) {
        stateLock.withLock {
            // Check if model is loaded
            if (!isInstanceLoaded.get()) {
                onError(IllegalStateException("Model not loaded"))
                return
            }

            // Cancel any existing response generation
            responseGenerationJob?.cancel()

            responseGenerationJob = CoroutineScope(Dispatchers.Default).launch {
                try {
                    isInferenceOn = true
                        applyToolsToLoadedInstance()

                        var finalResponse = ""
                        val duration = measureTime {
                            for (iteration in 0 until MAX_TOOL_ITERATIONS) {
                                val responseBuilder = StringBuilder()
                                var lastDispatchedResponse = ""

                                val flow =
                                    if (iteration == 0) {
                                        instance.getResponseAsFlow(query)
                                    } else {
                                        instance.getResponseFromHistoryAsFlow()
                                    }

                                flow
                                    .map { piece ->
                                        responseBuilder.append(piece)
                                        responseBuilder.toString()
                                    }
                                    .sample(50.milliseconds)
                                    .collect { sampledResponse ->
                                        lastDispatchedResponse = sampledResponse
                                        withContext(Dispatchers.Main) {
                                            onPartialResponseGenerated(sampledResponse)
                                        }
                                    }

                                val rawResponse = responseBuilder.toString()
                                if (
                                    rawResponse.isNotEmpty() &&
                                        rawResponse != lastDispatchedResponse
                                ) {
                                    withContext(Dispatchers.Main) {
                                        onPartialResponseGenerated(rawResponse)
                                    }
                                }

                                val toolCalls =
                                    if (instance.supportsTools() && toolRegistry.isToolsEnabled()) {
                                        toolRegistry.parseToolCalls(instance.getLastToolCallsJson())
                                    } else {
                                        emptyList()
                                    }

                                if (toolCalls.isEmpty() || iteration == MAX_TOOL_ITERATIONS - 1) {
                                    finalResponse =
                                        instance.getLastAssistantContent().ifBlank { rawResponse }
                                    break
                                }

                                for (toolCall in toolCalls) {
                                    LOGD("Executing tool: ${toolCall.name}(${toolCall.arguments})")
                                    withContext(Dispatchers.Main) {
                                        onToolStatusUpdate("Running ${toolCall.name}...")
                                    }
                                    val result = toolRegistry.execute(toolCall)
                                    instance.addToolMessage(result, toolCall.name, toolCall.id)
                                }
                                withContext(Dispatchers.Main) {
                                    onToolStatusUpdate(null)
                                    onPartialResponseGenerated("")
                                }
                        }
                    }

                        withContext(Dispatchers.Main) {
                            onToolStatusUpdate(null)
                        }

                        var response = responseTransform(finalResponse)

                    // Thread-safe access to chat
                    val currentChat = stateLock.withLock { chat }

                    if (currentChat != null) {
                        // Add response to database
                        appDB.addAssistantMessage(currentChat.id, response)
                    }

                    withContext(Dispatchers.Main) {
                        isInferenceOn = false
                        onSuccess(
                            SmolLMResponse(
                                response = response,
                                generationSpeed = instance.getResponseGenerationSpeed(),
                                generationTimeSecs = duration.inWholeSeconds.toInt(),
                                contextLengthUsed = instance.getContextLengthUsed(),
                                usedJinjaTemplate = instance.usedJinjaTemplate,
                                timeToFirstTokenSecs = instance.getTimeToFirstToken(),
                            ),
                        )
                    }
                } catch (e: CancellationException) {
                    isInferenceOn = false
                    withContext(Dispatchers.Main) {
                            onToolStatusUpdate(null)
                        onCancelled()
                    }
                } catch (e: Exception) {
                    isInferenceOn = false
                    withContext(Dispatchers.Main) {
                            onToolStatusUpdate(null)
                        onError(e)
                    }
                }
            }
        }
    }

    private val BENCH_PROMPT_PROCESSING_TOKENS = 512
    private val BENCH_TOKEN_GENERATION_TOKENS = 128
    private val BENCH_SEQUENCE = 1
    private val BENCH_REPETITION = 3

    fun benchmark(onResult: (String) -> Unit) {
        CoroutineScope(Dispatchers.Default).launch {
            val result = instance.benchModel(
                BENCH_PROMPT_PROCESSING_TOKENS,
                BENCH_TOKEN_GENERATION_TOKENS,
                BENCH_SEQUENCE,
                BENCH_REPETITION,
            )
            withContext(Dispatchers.Main) {
                onResult(result)
            }
        }
    }

    fun stopResponseGeneration() {
        stateLock.withLock {
            responseGenerationJob.safeCancelJobIfActive()
            isInferenceOn = false
        }
    }

    private fun Job?.safeCancelJobIfActive() {
        this?.cancel()
    }
}