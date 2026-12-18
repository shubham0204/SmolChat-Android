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

package io.shubham0204.smollmandroid.ui.screens.process_text

import android.util.Log
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlignLeft
import compose.icons.feathericons.Award
import compose.icons.feathericons.Maximize2
import compose.icons.feathericons.RefreshCw
import io.shubham0204.smollm.SmolLM
import io.shubham0204.smollmandroid.data.AppDB
import io.shubham0204.smollmandroid.data.LLMModel
import io.shubham0204.smollmandroid.data.SharedPrefStore
import io.shubham0204.smollmandroid.data.Task
import io.shubham0204.smollmandroid.llm.ModelsRepository
import io.shubham0204.smollmandroid.ui.screens.chat.MDRenderer
import io.shubham0204.smollmandroid.ui.screens.chat.MessageSegment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.annotation.KoinViewModel
import kotlin.time.Duration.Companion.milliseconds

private const val LOGTAG = "[ProcessTextViewModel]"

data class BuiltInAction(
    val id: String,
    val label: String,
    val systemPrompt: String,
    val icon: ImageVector,
)

data class ProcessTextUiState(
    val selectedText: String = "",
    val isReadOnly: Boolean = true,
    val tasks: List<Task> = emptyList(),
    val models: List<LLMModel> = emptyList(),
    val selectedModelId: Long = -1L,
    val activeActionName: String? = null,
    val activeModelName: String? = null,
    val activeSystemPrompt: String? = null,
    val isLoadingModel: Boolean = false,
    val isGenerating: Boolean = false,
    val responseText: String = "",
    val renderedSegments: List<MessageSegment> = emptyList(),
    val generationSpeed: Float? = null,
    val timeToFirstTokenSecs: Float? = null,
    val errorMessage: String? = null,
)

@KoinViewModel
class ProcessTextViewModel(
    private val appDB: AppDB,
    private val modelsRepository: ModelsRepository,
    private val sharedPrefStore: SharedPrefStore,
    private val mdRenderer: MDRenderer,
) : ViewModel() {

    private val smolLM = SmolLM()
    private var loadedModelPath: String? = null
    private var activeJob: Job? = null

    private val _uiState = MutableStateFlow(ProcessTextUiState())
    val uiState: StateFlow<ProcessTextUiState> = _uiState.asStateFlow()

    val builtInActions: List<BuiltInAction> =
        listOf(
            BuiltInAction(
                id = "summarize",
                label = "Summarize",
                systemPrompt =
                    "You are a concise assistant. Summarize the user's text clearly in a few bullet points or short sentences. Output only the summary.",
                icon = FeatherIcons.AlignLeft,
            ),
            BuiltInAction(
                id = "explain",
                label = "Explain",
                systemPrompt =
                    "You are a helpful teacher. Explain the user's text in simple, clear terms.",
                icon = FeatherIcons.Maximize2,
            ),
            BuiltInAction(
                id = "rewrite",
                label = "Rewrite",
                systemPrompt =
                    "You are an expert editor. Rewrite the user's text to be clearer, more natural, and well-structured while preserving its meaning. Output only the rewritten text.",
                icon = FeatherIcons.RefreshCw,
            ),
            BuiltInAction(
                id = "fix_grammar",
                label = "Fix Grammar",
                systemPrompt =
                    "You are a proofreader. Fix grammar, spelling, and punctuation errors in the user's text without changing its tone or meaning. Output only the corrected text.",
                icon = FeatherIcons.Award,
            ),
        )

    init {
        loadModelsAndTasks()
    }

    fun initialize(selectedText: String, isReadOnly: Boolean) {
        _uiState.update {
            it.copy(
                selectedText = selectedText,
                isReadOnly = isReadOnly,
            )
        }
    }

    private fun loadModelsAndTasks() {
        viewModelScope.launch {
            val models = withContext(Dispatchers.IO) { modelsRepository.getAvailableModelsList() }
            _uiState.update { state ->
                state.copy(
                    models = models,
                    selectedModelId =
                        if (state.selectedModelId == -1L) {
                            models.firstOrNull()?.id ?: -1L
                        } else {
                            state.selectedModelId
                        },
                )
            }
        }
        viewModelScope.launch {
            appDB.getTasks().collect { rawTasks ->
                val resolvedTasks =
                    withContext(Dispatchers.IO) {
                        rawTasks.map { task ->
                            val modelName =
                                modelsRepository.getModelFromId(task.modelId)?.name ?: ""
                            task.copy(modelName = modelName)
                        }
                    }
                _uiState.update { it.copy(tasks = resolvedTasks) }
            }
        }
    }

    fun selectModel(modelId: Long) {
        _uiState.update { it.copy(selectedModelId = modelId) }
    }

    fun runTask(task: Task) {
        val model =
            modelsRepository.getModelFromId(task.modelId) ?: _uiState.value.models.firstOrNull()
        if (model == null) {
            _uiState.update {
                it.copy(errorMessage = "No model available. Please download a model first.")
            }
            return
        }
        runInference(
            actionName = task.name,
            systemPrompt = task.systemPrompt,
            userPrompt = _uiState.value.selectedText,
            model = model,
        )
    }

    fun runBuiltInAction(action: BuiltInAction) {
        val model = resolveSelectedModel()
        if (model == null) {
            _uiState.update {
                it.copy(errorMessage = "No model available. Please download a model first.")
            }
            return
        }
        runInference(
            actionName = action.label,
            systemPrompt = action.systemPrompt,
            userPrompt = _uiState.value.selectedText,
            model = model,
        )
    }

    fun runCustomPrompt(instruction: String) {
        val trimmed = instruction.trim()
        if (trimmed.isEmpty()) return
        val model = resolveSelectedModel()
        if (model == null) {
            _uiState.update {
                it.copy(errorMessage = "No model available. Please download a model first.")
            }
            return
        }
        runInference(
            actionName = trimmed,
            systemPrompt = trimmed,
            userPrompt = _uiState.value.selectedText,
            model = model,
        )
    }

    private fun resolveSelectedModel(): LLMModel? {
        val state = _uiState.value
        return state.models.firstOrNull { it.id == state.selectedModelId }
            ?: state.models.firstOrNull()
    }

    @OptIn(FlowPreview::class)
    private fun runInference(
        actionName: String,
        systemPrompt: String,
        userPrompt: String,
        model: LLMModel,
    ) {
        activeJob?.cancel()
        activeJob =
            viewModelScope.launch(Dispatchers.Default) {
                try {
                    val needsLoad = loadedModelPath != model.path
                    _uiState.update {
                        it.copy(
                            activeActionName = actionName,
                            activeModelName = model.name,
                            activeSystemPrompt = systemPrompt,
                            isLoadingModel = needsLoad,
                            isGenerating = !needsLoad,
                            responseText = "",
                            renderedSegments = emptyList(),
                            generationSpeed = null,
                            timeToFirstTokenSecs = null,
                            errorMessage = null,
                        )
                    }

                    if (needsLoad) {
                        if (loadedModelPath != null) {
                            smolLM.close()
                            loadedModelPath = null
                        }
                        val globalSettings = sharedPrefStore.getGlobalChatSettings()
                        val effectiveContextSize =
                            if (model.contextSize > 0) {
                                minOf(
                                    globalSettings.contextSize.toLong(),
                                    model.contextSize.toLong(),
                                )
                            } else {
                                globalSettings.contextSize.toLong()
                            }
                        smolLM.load(
                            modelPath = model.path,
                            params =
                                SmolLM.InferenceParams(
                                    minP = globalSettings.minP,
                                    temperature = globalSettings.temperature,
                                    storeChats = false,
                                    contextSize = effectiveContextSize,
                                    chatTemplate = model.chatTemplate.ifBlank { null },
                                    numThreads = globalSettings.nThreads,
                                    useMmap = globalSettings.useMmap,
                                    useMlock = globalSettings.useMlock,
                                    nGpuLayers = globalSettings.nGpuLayers,
                                    enableCpuInference = globalSettings.enableCpuInference,
                                ),
                        )
                        loadedModelPath = model.path
                    } else {
                        smolLM.clearMessages()
                    }

                    if (systemPrompt.isNotBlank()) {
                        smolLM.addSystemPrompt(systemPrompt)
                    }

                    _uiState.update {
                        it.copy(isLoadingModel = false, isGenerating = true)
                    }

                    val responseBuilder = StringBuilder()
                    var lastDispatched = ""

                    smolLM
                        .getResponseAsFlow(userPrompt)
                        .map { piece ->
                            responseBuilder.append(piece)
                            responseBuilder.toString()
                        }
                        .sample(60.milliseconds)
                        .collect { partial ->
                            lastDispatched = partial
                            val segments = mdRenderer.renderSegments(partial)
                            _uiState.update {
                                it.copy(
                                    responseText = partial,
                                    renderedSegments = segments,
                                )
                            }
                        }

                    val finalResponse = responseBuilder.toString().trim()
                    if (finalResponse != lastDispatched) {
                        val segments = mdRenderer.renderSegments(finalResponse)
                        _uiState.update {
                            it.copy(
                                responseText = finalResponse,
                                renderedSegments = segments,
                            )
                        }
                    }

                    val speed = smolLM.getResponseGenerationSpeed()
                    val ttft = smolLM.getTimeToFirstToken()
                    _uiState.update {
                        it.copy(
                            isGenerating = false,
                            generationSpeed = speed,
                            timeToFirstTokenSecs = ttft,
                        )
                    }
                } catch (e: CancellationException) {
                    _uiState.update {
                        it.copy(isLoadingModel = false, isGenerating = false)
                    }
                    throw e
                } catch (e: Exception) {
                    Log.e(LOGTAG, "Inference failed", e)
                    _uiState.update {
                        it.copy(
                            isLoadingModel = false,
                            isGenerating = false,
                            errorMessage = e.message ?: "Failed to generate response.",
                        )
                    }
                }
            }
    }

    fun stopGeneration() {
        activeJob?.cancel()
        activeJob = null
        _uiState.update { it.copy(isLoadingModel = false, isGenerating = false) }
    }

    fun resetToTaskPicker() {
        stopGeneration()
        _uiState.update {
            it.copy(
                activeActionName = null,
                activeModelName = null,
                activeSystemPrompt = null,
                responseText = "",
                renderedSegments = emptyList(),
                generationSpeed = null,
                timeToFirstTokenSecs = null,
                errorMessage = null,
            )
        }
    }

    /**
     * Persists the current prompt and generated response as a new chat in Room and returns the new
     * chat's ID so the caller can open [io.shubham0204.smollmandroid.ui.screens.chat.ChatActivity].
     */
    fun saveAsNewChat(): Long {
        val state = _uiState.value
        val model =
            state.models.firstOrNull { it.name == state.activeModelName } ?: resolveSelectedModel()
        val chatName = state.activeActionName?.take(40)?.ifBlank { null } ?: "Quick Action"
        val newChat =
            appDB.addChat(
                chatName = chatName,
                chatTemplate = model?.chatTemplate ?: "",
                systemPrompt = state.activeSystemPrompt,
                llmModelId = model?.id ?: -1L,
                isTask = false,
            )
        appDB.addUserMessage(newChat.id, state.selectedText)
        if (state.responseText.isNotBlank()) {
            appDB.addAssistantMessage(newChat.id, state.responseText)
        }
        return newChat.id
    }

    override fun onCleared() {
        super.onCleared()
        activeJob?.cancel()
        if (loadedModelPath != null) {
            try {
                smolLM.close()
            } catch (e: Exception) {
                Log.w(LOGTAG, "Error closing SmolLM", e)
            }
            loadedModelPath = null
        }
    }
}
