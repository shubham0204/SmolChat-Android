/*
 * Copyright (C) 2024 Shubham Panchal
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

package io.shubham0204.smollmandroid.ui.screens.chat

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.ActivityManager.MemoryInfo
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.Spanned
import android.util.Log
import android.util.LruCache
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.shubham0204.smollm.SmolLM
import io.shubham0204.smollmandroid.R
import io.shubham0204.smollmandroid.data.AppDB
import io.shubham0204.smollmandroid.data.Chat
import io.shubham0204.smollmandroid.data.ChatMessage
import io.shubham0204.smollmandroid.data.Folder
import io.shubham0204.smollmandroid.data.GlobalChatSettings
import io.shubham0204.smollmandroid.data.LLMModel
import io.shubham0204.smollmandroid.data.SharedPrefStore
import io.shubham0204.smollmandroid.data.SystemPrompt
import io.shubham0204.smollmandroid.data.SystemPromptsStore
import io.shubham0204.smollmandroid.data.Task
import io.shubham0204.smollmandroid.llm.ModelsRepository
import io.shubham0204.smollmandroid.llm.SmolLMManager
import io.shubham0204.smollmandroid.llm.speech2text.AudioTranscriptionService
import io.shubham0204.smollmandroid.llm.tools.ToolRegistry
import io.shubham0204.smollmandroid.ui.components.createAlertDialog
import io.shubham0204.smollmandroid.ui.screens.manage_asr.SETTING_DEF_VALUE_SPEECH2TEXT_CURR_MODEL_NAME
import io.shubham0204.smollmandroid.ui.screens.manage_asr.SETTING_DEF_VALUE_SPEECH2_TEXT_ENABLED
import io.shubham0204.smollmandroid.ui.screens.manage_asr.SETTING_KEY_SPEECH2TEXT_CURR_MODEL_NAME
import io.shubham0204.smollmandroid.ui.screens.manage_asr.SETTING_KEY_SPEECH2TEXT_ENABLED
import io.shubham0204.smollmandroid.ui.screens.manage_asr.availableASRModels
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.annotation.KoinViewModel
import java.util.Date
import kotlin.math.pow

private const val LOGTAG = "[SmolLMAndroid-Kt]"
private val LOGD: (String) -> Unit = { Log.d(LOGTAG, it) }

private val findThinkHtmlBlockRegex = Regex("<blockquote><i><h6>[\\s\\S]*?</i></h6></blockquote>")
internal fun String.stripThinkingForClipboard() = findThinkHtmlBlockRegex.replace(this, "").trim()

sealed class ChatScreenUIEvent {
    sealed class ChatEvents {
        data class UpdateChatModel(val model: LLMModel) : ChatScreenUIEvent()

        data object LoadChatModel : ChatScreenUIEvent()

        data class DeleteModel(val model: LLMModel) : ChatScreenUIEvent()

        data class SendUserQuery(val query: String) : ChatScreenUIEvent()

        data object StopGeneration : ChatScreenUIEvent()

        data class OnTaskSelected(val task: Task) : ChatScreenUIEvent()

        data class OnMessageEdited(
            val chatId: Long,
            val oldMessage: ChatMessage,
            val lastMessage: ChatMessage,
            val newMessageText: String,
        ) : ChatScreenUIEvent()

        data class OnDeleteChat(val chat: Chat) : ChatScreenUIEvent()

        data class OnDeleteChatMessages(val chat: Chat) : ChatScreenUIEvent()

        data object NewChat : ChatScreenUIEvent()

        data class SwitchChat(val chat: Chat) : ChatScreenUIEvent()

        data class UpdateChatSettings(val settings: EditableChatSettings, val existingChat: Chat) :
            ChatScreenUIEvent()

        data class UpdateGlobalChatSettings(val settings: GlobalChatSettings) :
            ChatScreenUIEvent()

        data class StartBenchmark(val onResult: (String) -> Unit) : ChatScreenUIEvent()

        data class StartAudioTranscription(val onLineComplete: (String) -> Unit) :
            ChatScreenUIEvent()

        data object StopAudioTranscription : ChatScreenUIEvent()

        data class SetWorkspaceFolder(val uri: Uri?) : ChatScreenUIEvent()

        data object ToggleToolsEnabled : ChatScreenUIEvent()
    }

    sealed class SystemPromptEvents {
        data class AddSystemPrompt(val name: String, val body: String) : ChatScreenUIEvent()

        data class DeleteSystemPrompt(val id: Long) : ChatScreenUIEvent()
    }

    sealed class FolderEvents {
        data class UpdateChatFolder(val newFolderId: Long) : ChatScreenUIEvent()

        data class AddFolder(val folderName: String) : ChatScreenUIEvent()

        data class UpdateFolder(val folder: Folder) : ChatScreenUIEvent()

        data class DeleteFolder(val folderId: Long) : ChatScreenUIEvent()

        data class DeleteFolderWithChats(val folderId: Long) : ChatScreenUIEvent()

        data class AddChatToFolder(val folderId: Long, val chatId: Long) : ChatScreenUIEvent()
    }

    sealed class DialogEvents {
        data class ToggleChangeFolderDialog(val visible: Boolean) : ChatScreenUIEvent()

        data class ToggleSelectModelListDialog(val visible: Boolean) : ChatScreenUIEvent()

        data class ToggleMoreOptionsPopup(val visible: Boolean) : ChatScreenUIEvent()

        data class ToggleTaskListBottomList(val visible: Boolean) : ChatScreenUIEvent()

        data object ToggleRAMUsageLabel : ChatScreenUIEvent()

        data class ShowContextLengthUsageDialog(val chat: Chat) : ChatScreenUIEvent()
    }
}

data class AudioTranscriptionUIState(
    val isRecording: Boolean = false,
    val isAvailable: Boolean = false,
)

data class ChatScreenUIState(
    val chat: Chat = Chat(),
    val isGeneratingResponse: Boolean = false,
    val renderedPartialResponse: List<MessageSegment>? = null,
    val modelLoadingState: ChatScreenViewModel.ModelLoadingState =
        ChatScreenViewModel.ModelLoadingState.NOT_LOADED,
    val responseGenerationsSpeed: Float? = null,
    val responseGenerationTimeSecs: Int? = null,
    val timeToFirstTokenSecs: Float? = null,
    val memoryUsage: Pair<Float, Float>? = null,
    val folders: ImmutableList<Folder> = emptyList<Folder>().toImmutableList(),
    val chats: ImmutableList<Chat> = emptyList<Chat>().toImmutableList(),
    val models: ImmutableList<LLMModel> = emptyList<LLMModel>().toImmutableList(),
    val messages: ImmutableList<ChatMessage> = emptyList<ChatMessage>().toImmutableList(),
    val tasks: ImmutableList<Task> = emptyList<Task>().toImmutableList(),
    val systemPrompts: ImmutableList<SystemPrompt> = emptyList<SystemPrompt>().toImmutableList(),
    val globalChatSettings: GlobalChatSettings = GlobalChatSettings(),
    val benchmarkResult: String? = null,
    val audioTranscriptionUIState: AudioTranscriptionUIState = AudioTranscriptionUIState(),
    val showChangeFolderDialog: Boolean = false,
    val showSelectModelListDialog: Boolean = false,
    val showMoreOptionsPopup: Boolean = false,
    val showTasksBottomSheet: Boolean = false,
    val activeToolStatus: String? = null,
    val workspaceFolderName: String? = null,
    val isToolsEnabled: Boolean = true,
)

@KoinViewModel
class ChatScreenViewModel(
    val context: Context,
    val appDB: AppDB,
    val modelsRepository: ModelsRepository,
    val smolLMManager: SmolLMManager,
    val audioTranscriptionService: AudioTranscriptionService,
    val mdRenderer: MDRenderer,
    val sharedPrefStore: SharedPrefStore,
    val systemPromptsStore: SystemPromptsStore,
    val toolRegistry: ToolRegistry,
) : ViewModel() {
    enum class ModelLoadingState {
        NOT_LOADED, // model loading not started
        IN_PROGRESS, // model loading in-progress
        SUCCESS, // model loading finished successfully
        FAILURE, // model loading failed
    }

    private data class RenderedMessageEntry(
        val rawText: String,
        val spanned: Spanned,
        val segments: List<MessageSegment>,
    )

    private val _uiState = MutableStateFlow(initializeUIState())
    val uiState: StateFlow<ChatScreenUIState> = _uiState

    // Cache size of 500 messages (stores rawText, renderedSpanned, and renderedSegments)
    private val renderedMessageCache = LruCache<Long, RenderedMessageEntry>(500)

    // Used to pre-set a value in the query text-field of the chat screen
    // It is set when a query comes from a 'share-text' intent in ChatActivity
    var questionTextDefaultVal: String? = null

    // regex to replace <think> tags with <blockquote>
    // to render them correctly in Markdown
    private val findThinkTagRegex = Regex("<think>(.*?)</think>", RegexOption.DOT_MATCHES_ALL)
    private var activityManager: ActivityManager

    init {
        setupCollectors()
        loadModel()
        activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    }

    /**
     * Load the model for the current chat. If chat is configured with a LLM (i.e. chat.llModelId !=
     * -1), then load the model. If not, show the model list dialog. Once the model is finalized,
     * read the system prompt and user messages from the database and add them to the model.
     */
    fun loadModel(onComplete: (ModelLoadingState) -> Unit = {}) {
        val chat = _uiState.value.chat
        val model = modelsRepository.getModelFromId(chat.llmModelId)
        if (chat.llmModelId == -1L) {
            _uiState.update { it.copy(showSelectModelListDialog = true) }
        } else {
            _uiState.update { it.copy(modelLoadingState = ModelLoadingState.IN_PROGRESS) }
            smolLMManager.load(
                chat,
                model.path,
                SmolLM.InferenceParams(
                    chat.minP,
                    chat.temperature,
                    !chat.isTask,
                    chat.contextSize.toLong(),
                    chat.chatTemplate.takeIf { it.isNotBlank() && ("{%" in it || "{{" in it) },
                    chat.nThreads,
                    chat.useMmap,
                    chat.useMlock,
                    chat.nGpuLayers,
                    chat.enableCpuInference,
                ),
                onError = { e ->
                    _uiState.update { it.copy(modelLoadingState = ModelLoadingState.FAILURE) }
                    onComplete(ModelLoadingState.FAILURE)
                    createAlertDialog(
                        dialogTitle = context.getString(R.string.dialog_err_title),
                        dialogText = context.getString(R.string.dialog_err_text, e.message),
                        dialogPositiveButtonText =
                            context.getString(R.string.dialog_err_change_model),
                        onPositiveButtonClick = {
                            onEvent(
                                ChatScreenUIEvent.DialogEvents.ToggleSelectModelListDialog(
                                    visible = true,
                                ),
                            )
                        },
                        dialogNegativeButtonText = context.getString(R.string.dialog_err_close),
                        onNegativeButtonClick = {},
                    )
                },
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            modelLoadingState = ModelLoadingState.SUCCESS,
                            memoryUsage =
                                if (it.memoryUsage != null) {
                                    getCurrentMemoryUsage()
                                } else {
                                    null
                                },
                        )
                    }
                    onComplete(ModelLoadingState.SUCCESS)
                },
            )
        }
    }

    /** Clears the resources occupied by the model only if the inference is not in progress. */
    fun unloadModel(): Boolean =
        if (!smolLMManager.isInferenceOn) {
            smolLMManager.unload()
            _uiState.update { it.copy(modelLoadingState = ModelLoadingState.NOT_LOADED) }
            true
        } else {
            false
        }

    @SuppressLint("StringFormatMatches")
    fun onEvent(event: ChatScreenUIEvent) {
        when (event) {
            is ChatScreenUIEvent.DialogEvents.ToggleSelectModelListDialog -> {
                _uiState.update { it.copy(showSelectModelListDialog = event.visible) }
            }

            is ChatScreenUIEvent.DialogEvents.ToggleMoreOptionsPopup -> {
                _uiState.update { it.copy(showMoreOptionsPopup = event.visible) }
            }

            is ChatScreenUIEvent.DialogEvents.ToggleTaskListBottomList -> {
                _uiState.update { it.copy(showTasksBottomSheet = event.visible) }
            }

            is ChatScreenUIEvent.DialogEvents.ToggleChangeFolderDialog -> {
                _uiState.update { it.copy(showChangeFolderDialog = event.visible) }
            }

            ChatScreenUIEvent.DialogEvents.ToggleRAMUsageLabel -> {
                _uiState.update {
                    it.copy(
                        memoryUsage =
                            if (it.memoryUsage != null) {
                                null
                            } else {
                                getCurrentMemoryUsage()
                            },
                    )
                }
            }

            is ChatScreenUIEvent.DialogEvents.ShowContextLengthUsageDialog -> {
                createAlertDialog(
                    dialogTitle = context.getString(R.string.dialog_ctx_usage_title),
                    dialogText =
                        context.getString(
                            R.string.dialog_ctx_usage_text,
                            event.chat.contextSizeConsumed,
                            event.chat.contextSize,
                        ),
                    dialogPositiveButtonText = context.getString(R.string.dialog_ctx_usage_close),
                    onPositiveButtonClick = {},
                    dialogNegativeButtonText = null,
                    onNegativeButtonClick = null,
                )
            }

            is ChatScreenUIEvent.FolderEvents.UpdateChatFolder -> {
                appDB.updateChat(_uiState.value.chat.copy(folderId = event.newFolderId))
            }

            is ChatScreenUIEvent.FolderEvents.AddFolder -> {
                appDB.addFolder(event.folderName)
            }

            is ChatScreenUIEvent.FolderEvents.UpdateFolder -> {
                appDB.updateFolder(event.folder)
            }

            is ChatScreenUIEvent.FolderEvents.DeleteFolder -> {
                appDB.deleteFolder(event.folderId)
            }

            is ChatScreenUIEvent.FolderEvents.DeleteFolderWithChats -> {
                appDB.deleteFolderWithChats(event.folderId)
            }

            is ChatScreenUIEvent.SystemPromptEvents.AddSystemPrompt -> {
                systemPromptsStore.addPrompt(event.name, event.body)
            }

            is ChatScreenUIEvent.SystemPromptEvents.DeleteSystemPrompt -> {
                systemPromptsStore.deletePrompt(event.id)
            }

            is ChatScreenUIEvent.ChatEvents.UpdateChatModel -> {
                updateChatLLMParams(event.model.id, event.model.chatTemplate)
                loadModel()
                onEvent(ChatScreenUIEvent.DialogEvents.ToggleSelectModelListDialog(visible = false))
            }

            is ChatScreenUIEvent.ChatEvents.DeleteModel -> {
                deleteModel(event.model.id)
                Toast.makeText(
                    context,
                    context.getString(R.string.chat_model_deleted, event.model.name),
                    Toast.LENGTH_LONG,
                )
                    .show()
            }

            ChatScreenUIEvent.ChatEvents.LoadChatModel -> {}

            is ChatScreenUIEvent.ChatEvents.SendUserQuery -> {
                sendUserQuery(event.query)
            }

            ChatScreenUIEvent.ChatEvents.StopGeneration -> {
                stopGeneration()
            }

            is ChatScreenUIEvent.ChatEvents.OnTaskSelected -> {
                // Using parameters from the `task`
                // create a `Chat` instance and switch to it
                modelsRepository.getModelFromId(event.task.modelId).let { model ->
                    val newTask =
                        appDB.addChat(
                            chatName = event.task.name,
                            chatTemplate = model.chatTemplate,
                            systemPrompt = event.task.systemPrompt,
                            llmModelId = event.task.modelId,
                            isTask = true,
                        )
                    switchChat(newTask)
                    onEvent(
                        ChatScreenUIEvent.DialogEvents.ToggleTaskListBottomList(visible = false),
                    )
                }
            }

            is ChatScreenUIEvent.ChatEvents.OnMessageEdited -> {
                // viewModel.sendUserQuery will add a new message to the chat
                // hence we delete the old message and the corresponding LLM
                // response if there exists one
                // TODO: There should be no need to unload/load the model again
                //       as only the conversation messages have changed.
                //       Currently there's no native function to edit the conversation
                // messages
                //       so unload (remove all messages) and load (add all messages) the
                // model.
                deleteMessage(event.oldMessage.id)
                if (!event.lastMessage.isUserMessage) {
                    deleteMessage(event.lastMessage.id)
                }
                appDB.addUserMessage(event.chatId, event.newMessageText)
                unloadModel()
                loadModel(
                    onComplete = {
                        if (it == ModelLoadingState.SUCCESS) {
                            sendUserQuery(event.newMessageText, addMessageToDB = false)
                        }
                    },
                )
            }

            is ChatScreenUIEvent.ChatEvents.OnDeleteChat -> {
                createAlertDialog(
                    dialogTitle = context.getString(R.string.dialog_title_delete_chat),
                    dialogText =
                        context.getString(R.string.dialog_text_delete_chat, event.chat.name),
                    dialogPositiveButtonText = context.getString(R.string.dialog_pos_delete),
                    dialogNegativeButtonText = context.getString(R.string.dialog_neg_cancel),
                    onPositiveButtonClick = {
                        deleteChat(event.chat)
                        Toast.makeText(
                            context,
                            "Chat '${event.chat.name}' deleted",
                            Toast.LENGTH_LONG,
                        )
                            .show()
                    },
                    onNegativeButtonClick = {},
                )
            }

            is ChatScreenUIEvent.ChatEvents.OnDeleteChatMessages -> {
                createAlertDialog(
                    dialogTitle = context.getString(R.string.chat_options_clear_messages),
                    dialogText = context.getString(R.string.chat_options_clear_messages_text),
                    dialogPositiveButtonText = context.getString(R.string.dialog_pos_clear),
                    dialogNegativeButtonText = context.getString(R.string.dialog_neg_cancel),
                    onPositiveButtonClick = {
                        deleteChatMessages(event.chat)
                        unloadModel()
                        loadModel(
                            onComplete = {
                                if (it == ModelLoadingState.SUCCESS) {
                                    Toast.makeText(
                                        context,
                                        "Chat '${event.chat.name}' cleared",
                                        Toast.LENGTH_LONG,
                                    )
                                        .show()
                                }
                            },
                        )
                    },
                    onNegativeButtonClick = {},
                )
            }

            ChatScreenUIEvent.ChatEvents.NewChat -> {
                val chatCount = appDB.getChatsCount()
                val newChat = appDB.addChat(chatName = "Untitled ${chatCount + 1}")
                switchChat(newChat)
            }

            is ChatScreenUIEvent.ChatEvents.SwitchChat -> {
                switchChat(event.chat)
            }

            is ChatScreenUIEvent.ChatEvents.UpdateChatSettings -> {
                val newChat = event.settings.toChat(event.existingChat)
                _uiState.update { it.copy(chat = newChat) }
                appDB.updateChat(newChat)
                unloadModel()
                loadModel()
            }

            is ChatScreenUIEvent.ChatEvents.UpdateGlobalChatSettings -> {
                val oldSettings = sharedPrefStore.getGlobalChatSettings()
                sharedPrefStore.saveGlobalChatSettings(event.settings)
                appDB.applyGlobalSettingsToChats(oldSettings, event.settings)
                val currentChat = _uiState.value.chat
                val updatedCurrentChat =
                    appDB.getChat(currentChat.id).copy(llmModel = currentChat.llmModel)
                _uiState.update {
                    it.copy(
                        globalChatSettings = event.settings,
                        chat = updatedCurrentChat,
                    )
                }
                if (updatedCurrentChat != currentChat) {
                    unloadModel()
                    loadModel()
                }
            }

            is ChatScreenUIEvent.ChatEvents.StartBenchmark -> {
                smolLMManager.benchmark { result -> event.onResult(result) }
            }

            is ChatScreenUIEvent.ChatEvents.SetWorkspaceFolder -> {
                val uri = event.uri
                if (uri != null) {
                    try {
                        context.contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION,
                        )
                    } catch (e: SecurityException) {
                        LOGD("Could not persist URI permission: ${e.message}")
                    }
                }
                toolRegistry.setWorkspaceFolderUri(uri)
                smolLMManager.refreshTools()
                _uiState.update {
                    it.copy(workspaceFolderName = toolRegistry.getWorkspaceFolderName())
                }
            }

            ChatScreenUIEvent.ChatEvents.ToggleToolsEnabled -> {
                val newValue = !toolRegistry.isToolsEnabled()
                toolRegistry.setToolsEnabled(newValue)
                smolLMManager.refreshTools()
                _uiState.update { it.copy(isToolsEnabled = newValue) }
            }

            is ChatScreenUIEvent.ChatEvents.StartAudioTranscription -> {
                _uiState.update {
                    it.copy(
                        audioTranscriptionUIState = AudioTranscriptionUIState(
                            true,
                            isAvailable = true,
                        ),
                    )
                }
                val asrModelName = sharedPrefStore.get(
                    SETTING_KEY_SPEECH2TEXT_CURR_MODEL_NAME,
                    SETTING_DEF_VALUE_SPEECH2TEXT_CURR_MODEL_NAME,
                )
                val asrModel = availableASRModels.first {
                    it.name == asrModelName
                }
                val error =
                    audioTranscriptionService.startTranscription(asrModel) { transcription ->
                    _uiState.update {
                        it.copy(
                            audioTranscriptionUIState = AudioTranscriptionUIState(
                                false,
                                isAvailable = true,
                            ),
                        )
                    }
                    event.onLineComplete(transcription)
                }
                if (error is AudioTranscriptionService.Error.AudioRecordingPermissionNotGranted) {

                }
            }

            is ChatScreenUIEvent.ChatEvents.StopAudioTranscription -> {
                _uiState.update {
                    it.copy(
                        audioTranscriptionUIState = AudioTranscriptionUIState(
                            false,
                            isAvailable = true,
                        ),
                    )
                }
                audioTranscriptionService.stopTranscription()
            }

            is ChatScreenUIEvent.FolderEvents.AddChatToFolder -> {
                val chat = appDB.getChat(event.chatId)
                appDB.updateChat(chat.copy(folderId = event.folderId))
            }
        }
    }

    private fun initializeUIState(): ChatScreenUIState {
        val defaultChat = appDB.loadDefaultChat()

        val isSpeech2TextEnabled = sharedPrefStore.get(
            SETTING_KEY_SPEECH2TEXT_ENABLED,
            SETTING_DEF_VALUE_SPEECH2_TEXT_ENABLED,
        )
        val audioTranscriptionUIState = AudioTranscriptionUIState(
            isAvailable = isSpeech2TextEnabled,
        )

        return ChatScreenUIState(
            chat = defaultChat,
            globalChatSettings = sharedPrefStore.getGlobalChatSettings(),
            audioTranscriptionUIState = audioTranscriptionUIState,
            workspaceFolderName = toolRegistry.getWorkspaceFolderName(),
            isToolsEnabled = toolRegistry.isToolsEnabled(),
        )
    }

    private fun setupCollectors() {
        viewModelScope.launch {
            launch {
                appDB.getChats().collect { chats ->
                    _uiState.update { it.copy(chats = chats.toImmutableList()) }
                }
            }
            launch {
                appDB.getFolders().collect { folders ->
                    _uiState.update { it.copy(folders = folders.toImmutableList()) }
                }
            }
            launch {
                appDB.getTasks().collect { tasks ->
                    _uiState.update {
                        it.copy(
                            tasks =
                                tasks
                                    .map { task ->
                                        task.copy(
                                            modelName =
                                                modelsRepository.getModelFromId(task.modelId).name,
                                        )
                                    }
                                    .toImmutableList(),
                        )
                    }
                }
            }
            launch {
                appDB.getModels().collect { models ->
                    _uiState.update { it.copy(models = models.toImmutableList()) }
                }
            }
            launch {
                systemPromptsStore.systemPrompts.collect { prompts ->
                    _uiState.update { it.copy(systemPrompts = prompts.toImmutableList()) }
                }
            }
            launch {
                _uiState
                    .map { it.chat }
                    .distinctUntilChanged()
                    .collectLatest { chat ->
                        appDB.getMessages(chat.id).collect { chatMessages ->
                            // Offload Markdown rendering to background thread
                            val renderedMessages =
                                withContext(Dispatchers.Default) {
                                    chatMessages
                                        .map { chatMessage ->
                                            val cached = renderedMessageCache.get(chatMessage.id)
                                            if (cached != null && cached.rawText == chatMessage.message) {
                                                // Cache hit: reuse existing Spanned and segments
                                                chatMessage.renderedMessage = cached.spanned
                                                chatMessage.renderedSegments = cached.segments
                                            } else {
                                                // Cache miss or message edited: parse Markdown and update cache
                                                val rendered =
                                                    mdRenderer.render(chatMessage.message)
                                                val segments =
                                                    mdRenderer.renderSegments(chatMessage.message)
                                                renderedMessageCache.put(
                                                    chatMessage.id,
                                                    RenderedMessageEntry(
                                                        chatMessage.message,
                                                        rendered,
                                                        segments,
                                                    ),
                                                )
                                                chatMessage.renderedMessage = rendered
                                                chatMessage.renderedSegments = segments
                                            }
                                            chatMessage
                                        }
                                        .toImmutableList()
                                }
                            // Update UI state with the rendered list
                            _uiState.update { it.copy(messages = renderedMessages) }
                        }
                    }
            }
            launch {
                _uiState
                    .map { it.chat }
                    .distinctUntilChanged()
                    .collectLatest { chat ->
                        _uiState.update { uiState ->
                            uiState.copy(
                                chat =
                                    uiState.chat.copy(
                                        llmModel =
                                            modelsRepository.getModelFromId(uiState.chat.llmModelId),
                                    ),
                            )
                        }
                    }
            }
            launch {
                sharedPrefStore.sharedPrefStoreChanges.collect { prefKey ->
                    if (prefKey == SETTING_KEY_SPEECH2TEXT_ENABLED) {
                        audioTranscriptionService.stopTranscription()
                        val isSpeech2TextEnabled = sharedPrefStore.get(
                            SETTING_KEY_SPEECH2TEXT_ENABLED,
                            SETTING_DEF_VALUE_SPEECH2_TEXT_ENABLED,
                        )
                        _uiState.update {
                            it.copy(
                                audioTranscriptionUIState = AudioTranscriptionUIState(
                                    isAvailable = isSpeech2TextEnabled,
                                    isRecording = false,
                                ),
                            )
                        }
                    } else if (prefKey == SETTING_KEY_SPEECH2TEXT_CURR_MODEL_NAME) {
                        audioTranscriptionService.stopTranscription()
                        _uiState.update {
                            it.copy(
                                audioTranscriptionUIState = AudioTranscriptionUIState(
                                    isAvailable = true,
                                    isRecording = false,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    private fun updateChatLLMParams(modelId: Long, chatTemplate: String) {
        val newChat = _uiState.value.chat.copy(llmModelId = modelId, chatTemplate = chatTemplate)
        _uiState.update { it.copy(chat = newChat) }
        appDB.updateChat(newChat)
    }

    private fun deleteMessage(messageId: Long) {
        renderedMessageCache.remove(messageId)
        appDB.deleteMessage(messageId)
    }

    private fun sendUserQuery(query: String, addMessageToDB: Boolean = true) {
        val chat = uiState.value.chat
        // Update the 'dateUsed' attribute of the current Chat instance
        // when a query is sent by the user
        chat.dateUsed = Date()
        appDB.updateChat(chat)

        if (chat.isTask) {
            // If the chat is a 'task', delete all existing messages
            // to maintain the 'stateless' nature of the task
            appDB.deleteMessages(chat.id)
        }

        if (addMessageToDB) {
            appDB.addUserMessage(chat.id, query)
        }
        _uiState.update { it.copy(isGeneratingResponse = true, renderedPartialResponse = null) }
        smolLMManager.getResponse(
            query,
            responseTransform = {
                // Replace <think> tags with <blockquote> tags
                // to get a neat Markdown rendering
                findThinkTagRegex.replace(it) { matchResult ->
                    "<blockquote><i><h6>${matchResult.groupValues[1].trim()}</i></h6></blockquote>"
                }
            },
            onPartialResponseGenerated = { resp ->
                _uiState.update {
                    it.copy(renderedPartialResponse = mdRenderer.renderSegments(resp))
                }
            },
            onSuccess = { response ->
                val updatedChat = chat.copy(contextSizeConsumed = response.contextLengthUsed)
                _uiState.update {
                    it.copy(
                        chat = updatedChat,
                        isGeneratingResponse = false,
                        responseGenerationsSpeed = response.generationSpeed,
                        responseGenerationTimeSecs = response.generationTimeSecs,
                        timeToFirstTokenSecs = response.timeToFirstTokenSecs,
                        memoryUsage =
                            if (it.memoryUsage != null) {
                                getCurrentMemoryUsage()
                            } else {
                                null
                            },
                    )
                }
                appDB.updateChat(updatedChat)
                if (!response.usedJinjaTemplate) {
                    Toast.makeText(
                        context,
                        "Model's Jinja chat template not fully supported, using legacy renderer",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            },
            onCancelled = {
                // ignore CancellationException, as it was called because
                // `responseGenerationJob` was cancelled in the `stopGeneration` method
            },
            onError = { exception ->
                _uiState.update { it.copy(isGeneratingResponse = false, activeToolStatus = null) }
                createAlertDialog(
                    dialogTitle = "An error occurred",
                    dialogText =
                        "The app is unable to process the query. The error message is: ${exception.message}",
                    dialogPositiveButtonText = "Change model",
                    onPositiveButtonClick = {},
                    dialogNegativeButtonText = "",
                    onNegativeButtonClick = {},
                )
            },
            onToolStatusUpdate = { status ->
                _uiState.update { it.copy(activeToolStatus = status) }
            },
        )
    }

    private fun stopGeneration() {
        smolLMManager.stopResponseGeneration()
        _uiState.update {
            it.copy(
                isGeneratingResponse = false,
                renderedPartialResponse = null,
                activeToolStatus = null,
            )
        }
    }

    private fun switchChat(chat: Chat) {
        stopGeneration()
        _uiState.update {
            it.copy(
                chat = chat,
                responseGenerationsSpeed = null,
                responseGenerationTimeSecs = null,
                timeToFirstTokenSecs = null,
            )
        }
        loadModel()
    }

    private fun deleteChat(chat: Chat) {
        stopGeneration()
        appDB.deleteChat(chat)
        appDB.deleteMessages(chat.id)
        switchChat(appDB.loadDefaultChat())
    }

    private fun deleteChatMessages(chat: Chat) {
        stopGeneration()
        appDB.deleteMessages(chat.id)
    }

    private fun deleteModel(modelId: Long) {
        modelsRepository.deleteModel(modelId)
        val newChat = _uiState.value.chat.copy(llmModelId = -1)
        _uiState.update { it.copy(chat = newChat) }
    }

    /**
     * Get the current memory usage of the device. This method returns the memory consumed (in GBs)
     * and the total memory available on the device (in GBs)
     */
    private fun getCurrentMemoryUsage(): Pair<Float, Float> {
        val memoryInfo = MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)
        val totalMemory = (memoryInfo.totalMem) / 1024.0.pow(3.0)
        val usedMemory = (memoryInfo.availMem) / 1024.0.pow(3.0)
        return Pair(usedMemory.toFloat(), totalMemory.toFloat())
    }
}
