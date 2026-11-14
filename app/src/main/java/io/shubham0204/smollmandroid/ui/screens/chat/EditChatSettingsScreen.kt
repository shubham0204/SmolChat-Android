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

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import compose.icons.FeatherIcons
import compose.icons.feathericons.ArrowLeft
import compose.icons.feathericons.Check
import compose.icons.feathericons.Plus
import compose.icons.feathericons.Search
import compose.icons.feathericons.Trash2
import io.shubham0204.smollmandroid.R
import io.shubham0204.smollmandroid.data.Chat
import io.shubham0204.smollmandroid.data.GlobalChatSettings
import io.shubham0204.smollmandroid.data.SystemPrompt
import io.shubham0204.smollmandroid.ui.components.AppBarTitleText
import io.shubham0204.smollmandroid.ui.theme.SmolLMAndroidTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable

@Serializable
data class EditableChatSettings(
    val name: String,
    val systemPrompt: String,
    val minP: Float,
    val temperature: Float,
    val contextSize: Int,
    val nThreads: Int,
    val chatTemplate: String,
    val useMmap: Boolean,
    val useMlock: Boolean,
    val nGpuLayers: Int,
    val enableCpuInference: Boolean,
    val isTask: Boolean,
) {
    companion object {
        fun fromChat(chat: Chat): EditableChatSettings {
            return EditableChatSettings(
                name = chat.name,
                systemPrompt = chat.systemPrompt,
                minP = chat.minP,
                temperature = chat.temperature,
                contextSize = chat.contextSize,
                nThreads = chat.nThreads,
                chatTemplate = chat.chatTemplate,
                useMmap = chat.useMmap,
                useMlock = chat.useMlock,
                nGpuLayers = chat.nGpuLayers,
                enableCpuInference = chat.enableCpuInference,
                isTask = chat.isTask,
            )
        }
    }

    fun toChat(existingChat: Chat): Chat {
        existingChat.name = name
        existingChat.systemPrompt = systemPrompt
        existingChat.minP = minP
        existingChat.temperature = temperature
        existingChat.contextSize = contextSize
        existingChat.nThreads = nThreads
        existingChat.chatTemplate = chatTemplate
        existingChat.useMmap = useMmap
        existingChat.useMlock = useMlock
        existingChat.nGpuLayers = nGpuLayers
        existingChat.enableCpuInference = enableCpuInference
        return existingChat
    }
}

@Preview
@Composable
private fun PreviewEditChatSettingsScreen() {
    EditChatSettingsScreen(
        settings = EditableChatSettings.fromChat(Chat()),
        llmModelContextSize = 2048,
        systemPrompts = persistentListOf(),
        onUpdateChat = {},
        onAddSystemPrompt = { _, _ -> },
        onDeleteSystemPrompt = {},
        onBackClicked = {},
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditChatSettingsScreen(
    settings: EditableChatSettings,
    llmModelContextSize: Int,
    systemPrompts: ImmutableList<SystemPrompt>,
    onUpdateChat: (EditableChatSettings) -> Unit,
    onAddSystemPrompt: (String, String) -> Unit,
    onDeleteSystemPrompt: (Long) -> Unit,
    onBackClicked: () -> Unit,
    globalSettings: GlobalChatSettings = GlobalChatSettings(),
) {
    var chatName by remember { mutableStateOf(settings.name) }
    var systemPrompt by remember { mutableStateOf(settings.systemPrompt) }
    var minP by remember { mutableFloatStateOf(settings.minP) }
    var temperature by remember { mutableFloatStateOf(settings.temperature) }
    var contextSize by remember { mutableIntStateOf(settings.contextSize) }
    var nThreads by remember { mutableIntStateOf(settings.nThreads) }
    var takeContextSizeFromModel by remember { mutableStateOf(false) }
    var chatTemplate by remember { mutableStateOf(settings.chatTemplate) }
    var useMmap by remember { mutableStateOf(settings.useMmap) }
    var useMlock by remember { mutableStateOf(settings.useMlock) }
    var nGpuLayers by remember { mutableIntStateOf(settings.nGpuLayers) }
    var enableCpuInference by remember { mutableStateOf(settings.enableCpuInference) }

    var showSystemPromptsDialog by remember { mutableStateOf(false) }
    var showAddSystemPromptDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val totalThreads = Runtime.getRuntime().availableProcessors()

    SmolLMAndroidTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { AppBarTitleText(stringResource(R.string.edit_chat_screen_title)) },
                    navigationIcon = {
                        IconButton(onClick = { onBackClicked() }) {
                            Icon(FeatherIcons.ArrowLeft, contentDescription = "Navigate Back")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                val updatedChat =
                                    settings.copy(
                                        name = chatName,
                                        systemPrompt = systemPrompt,
                                        minP = minP,
                                        temperature = temperature,
                                        contextSize = contextSize,
                                        chatTemplate = chatTemplate,
                                        nThreads = nThreads,
                                        useMmap = useMmap,
                                        useMlock = useMlock,
                                        nGpuLayers = nGpuLayers,
                                        enableCpuInference = enableCpuInference,
                                    )
                                if (settings != updatedChat) {
                                    onUpdateChat(updatedChat)
                                    // viewModel.updateChat()
                                    Toast.makeText(
                                        context,
                                        context.getString(
                                            R.string.edit_chat_new_settings_applied,
                                        ),
                                        Toast.LENGTH_LONG,
                                    )
                                        .show()
                                }
                                onBackClicked()
                            },
                        ) {
                            Icon(FeatherIcons.Check, contentDescription = "Save settings")
                        }
                    },
                )
            },
        ) { paddingValues ->
            Column(
                modifier =
                    Modifier
                        .background(MaterialTheme.colorScheme.surface)
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        .padding(paddingValues)
                        .verticalScroll(rememberScrollState()),
            ) {
                TextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = chatName,
                    onValueChange = { chatName = it },
                    label = { Text(stringResource(R.string.chat_settings_label_chat_name)) },
                    keyboardOptions =
                        KeyboardOptions.Default.copy(capitalization = KeyboardCapitalization.Words),
                )

                Spacer(modifier = Modifier.height(16.dp))

                TextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    label = { Text(stringResource(R.string.chat_settings_label_sys_prompt)) },
                    keyboardOptions =
                        KeyboardOptions.Default.copy(
                            capitalization = KeyboardCapitalization.Sentences,
                        ),
                    maxLines = 5,
                    trailingIcon = {
                        Row {
                            IconButton(onClick = { showSystemPromptsDialog = true }) {
                                Icon(
                                    FeatherIcons.Search,
                                    contentDescription = "Choose System Prompt",
                                )
                            }
                            IconButton(onClick = { showAddSystemPromptDialog = true }) {
                                Icon(FeatherIcons.Plus, contentDescription = "Add System Prompt")
                            }
                        }
                    },
                )

                Spacer(modifier = Modifier.height(16.dp))

                TextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = chatTemplate,
                    onValueChange = { chatTemplate = it },
                    label = { Text("Chat template") },
                    keyboardOptions =
                        KeyboardOptions.Default.copy(
                            capitalization = KeyboardCapitalization.Sentences,
                        ),
                    maxLines = 5,
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (settings.isTask) {
                    Text(
                        text = stringResource(R.string.chat_settings_desc_task_update),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    stringResource(R.string.chat_settings_label_minp),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(R.string.chat_settings_desc_minp),
                    style = MaterialTheme.typography.labelSmall,
                )
                Slider(
                    value = minP,
                    onValueChange = { minP = it },
                    valueRange = 0.0f..1.0f,
                    steps = 100,
                )
                Text(text = "%.2f".format(minP), style = MaterialTheme.typography.labelSmall)

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    stringResource(R.string.chat_settings_label_temp),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(R.string.chat_settings_desc_temp),
                    style = MaterialTheme.typography.labelSmall,
                )
                Slider(
                    value = temperature,
                    onValueChange = { temperature = it },
                    valueRange = 0.0f..5.0f,
                    steps = 50,
                )
                Text(text = "%.1f".format(temperature), style = MaterialTheme.typography.labelSmall)

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    stringResource(R.string.chat_settings_label_ctx_size),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(R.string.chat_settings_desc_ctx_length),
                    style = MaterialTheme.typography.labelSmall,
                )
                TextField(
                    enabled = !takeContextSizeFromModel,
                    modifier = Modifier.fillMaxWidth(),
                    value =
                        if (takeContextSizeFromModel) {
                            contextSize = llmModelContextSize
                            contextSize.toString()
                        } else {
                            contextSize.toString()
                        },
                    onValueChange = {
                        contextSize =
                            if (it.isNotEmpty()) {
                                it.toInt()
                            } else {
                                0
                            }
                    },
                    isError = contextSize == 0,
                    label = {
                        if (contextSize == 0) {
                            Text(stringResource(R.string.chat_settings_err_min_ctx_size))
                        } else {
                            if (takeContextSizeFromModel) {
                                Text(stringResource(R.string.context_size_taken_from_model))
                            } else {
                                Text(stringResource(R.string.chat_settings_title_num_tokens))
                            }
                        }
                    },
                    keyboardOptions =
                        KeyboardOptions.Default.copy(
                            keyboardType = KeyboardType.Number,
                            capitalization = KeyboardCapitalization.Sentences,
                        ),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = takeContextSizeFromModel,
                        onCheckedChange = { takeContextSizeFromModel = it },
                    )
                    Text(
                        text = stringResource(R.string.chat_settings_take_from_gguf),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))

                Text(text = "Number of Threads", style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.chat_settings_desc_n_threads),
                    style = MaterialTheme.typography.labelSmall,
                )
                Slider(
                    value = nThreads.toFloat(),
                    onValueChange = { nThreads = it.toInt() },
                    valueRange = 0.0f..(totalThreads).toFloat(),
                    steps = totalThreads,
                )
                Text(text = "$nThreads", style = MaterialTheme.typography.labelSmall)

                Spacer(modifier = Modifier.height(24.dp))

                GpuLayersSetting(
                    enableCpuInference = enableCpuInference,
                    onEnableCpuInferenceChange = { enableCpuInference = it },
                    nGpuLayers = nGpuLayers,
                    onNGpuLayersChange = { nGpuLayers = it },
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    Checkbox(checked = useMmap, onCheckedChange = { useMmap = it })
                    Column {
                        Text(text = "Use mmap", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text =
                                "Disable memory mapping (mmap) for potentially fewer pageouts and better performance on low-memory systems, but with slower load times and a risk of preventing loading large models.",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    Checkbox(checked = useMlock, onCheckedChange = { useMlock = it })
                    Column {
                        Text(text = "Use mlock", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text =
                                "Keep the model loaded in RAM for faster performance, but uses more memory and may load slower.",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))

                OutlinedButton(
                    onClick = {
                        systemPrompt = globalSettings.systemPrompt
                        minP = globalSettings.minP
                        temperature = globalSettings.temperature
                        contextSize = globalSettings.contextSize
                        nThreads = globalSettings.nThreads
                        useMmap = globalSettings.useMmap
                        useMlock = globalSettings.useMlock
                        nGpuLayers = globalSettings.nGpuLayers
                        enableCpuInference = globalSettings.enableCpuInference
                        takeContextSizeFromModel = false
                        Toast.makeText(
                            context,
                            context.getString(R.string.chat_settings_reset_to_global_toast),
                            Toast.LENGTH_SHORT,
                        )
                            .show()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.chat_settings_reset_to_global))
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        if (showSystemPromptsDialog) {
            SystemPromptsDialog(
                systemPrompts = systemPrompts,
                onPromptSelected = {
                    systemPrompt = it
                    showSystemPromptsDialog = false
                },
                onDeletePrompt = onDeleteSystemPrompt,
                onDismissRequest = { showSystemPromptsDialog = false },
            )
        }

        if (showAddSystemPromptDialog) {
            AddSystemPromptDialog(
                systemPrompt = systemPrompt,
                onAddSystemPrompt = onAddSystemPrompt,
                onDismissRequest = { showAddSystemPromptDialog = false },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalChatSettingsScreen(
    settings: GlobalChatSettings,
    systemPrompts: ImmutableList<SystemPrompt>,
    onUpdateGlobalSettings: (GlobalChatSettings) -> Unit,
    onAddSystemPrompt: (String, String) -> Unit,
    onDeleteSystemPrompt: (Long) -> Unit,
    onBackClicked: () -> Unit,
) {
    var systemPrompt by remember { mutableStateOf(settings.systemPrompt) }
    var minP by remember { mutableFloatStateOf(settings.minP) }
    var temperature by remember { mutableFloatStateOf(settings.temperature) }
    var contextSize by remember { mutableIntStateOf(settings.contextSize) }
    var nThreads by remember { mutableIntStateOf(settings.nThreads) }
    var useMmap by remember { mutableStateOf(settings.useMmap) }
    var useMlock by remember { mutableStateOf(settings.useMlock) }
    var nGpuLayers by remember { mutableIntStateOf(settings.nGpuLayers) }
    var enableCpuInference by remember { mutableStateOf(settings.enableCpuInference) }

    var showSystemPromptsDialog by remember { mutableStateOf(false) }
    var showAddSystemPromptDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val totalThreads = Runtime.getRuntime().availableProcessors()

    SmolLMAndroidTheme {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        AppBarTitleText(stringResource(R.string.global_chat_settings_screen_title))
                    },
                    navigationIcon = {
                        IconButton(onClick = { onBackClicked() }) {
                            Icon(FeatherIcons.ArrowLeft, contentDescription = "Navigate Back")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                val updatedSettings =
                                    settings.copy(
                                        systemPrompt = systemPrompt,
                                        minP = minP,
                                        temperature = temperature,
                                        contextSize = contextSize,
                                        nThreads = nThreads,
                                        useMmap = useMmap,
                                        useMlock = useMlock,
                                        nGpuLayers = nGpuLayers,
                                        enableCpuInference = enableCpuInference,
                                    )
                                if (settings != updatedSettings) {
                                    onUpdateGlobalSettings(updatedSettings)
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.global_chat_settings_applied),
                                        Toast.LENGTH_LONG,
                                    )
                                        .show()
                                }
                                onBackClicked()
                            },
                        ) {
                            Icon(FeatherIcons.Check, contentDescription = "Save global settings")
                        }
                    },
                )
            },
        ) { paddingValues ->
            Column(
                modifier =
                    Modifier
                        .background(MaterialTheme.colorScheme.surface)
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        .padding(paddingValues)
                        .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = stringResource(R.string.global_chat_settings_desc),
                    style = MaterialTheme.typography.labelSmall,
                )

                Spacer(modifier = Modifier.height(16.dp))

                TextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    label = { Text(stringResource(R.string.chat_settings_label_sys_prompt)) },
                    keyboardOptions =
                        KeyboardOptions.Default.copy(
                            capitalization = KeyboardCapitalization.Sentences,
                        ),
                    maxLines = 5,
                    trailingIcon = {
                        Row {
                            IconButton(onClick = { showSystemPromptsDialog = true }) {
                                Icon(
                                    FeatherIcons.Search,
                                    contentDescription = "Choose System Prompt",
                                )
                            }
                            IconButton(onClick = { showAddSystemPromptDialog = true }) {
                                Icon(FeatherIcons.Plus, contentDescription = "Add System Prompt")
                            }
                        }
                    },
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    stringResource(R.string.chat_settings_label_minp),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(R.string.chat_settings_desc_minp),
                    style = MaterialTheme.typography.labelSmall,
                )
                Slider(
                    value = minP,
                    onValueChange = { minP = it },
                    valueRange = 0.0f..1.0f,
                    steps = 100,
                )
                Text(text = "%.2f".format(minP), style = MaterialTheme.typography.labelSmall)

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    stringResource(R.string.chat_settings_label_temp),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(R.string.chat_settings_desc_temp),
                    style = MaterialTheme.typography.labelSmall,
                )
                Slider(
                    value = temperature,
                    onValueChange = { temperature = it },
                    valueRange = 0.0f..5.0f,
                    steps = 50,
                )
                Text(text = "%.1f".format(temperature), style = MaterialTheme.typography.labelSmall)

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    stringResource(R.string.chat_settings_label_ctx_size),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    stringResource(R.string.chat_settings_desc_ctx_length),
                    style = MaterialTheme.typography.labelSmall,
                )
                TextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = contextSize.toString(),
                    onValueChange = {
                        contextSize =
                            if (it.isNotEmpty()) {
                                it.toIntOrNull() ?: 0
                            } else {
                                0
                            }
                    },
                    isError = contextSize == 0,
                    label = {
                        if (contextSize == 0) {
                            Text(stringResource(R.string.chat_settings_err_min_ctx_size))
                        } else {
                            Text(stringResource(R.string.chat_settings_title_num_tokens))
                        }
                    },
                    keyboardOptions =
                        KeyboardOptions.Default.copy(
                            keyboardType = KeyboardType.Number,
                            capitalization = KeyboardCapitalization.Sentences,
                        ),
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(text = "Number of Threads", style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.chat_settings_desc_n_threads),
                    style = MaterialTheme.typography.labelSmall,
                )
                Slider(
                    value = nThreads.toFloat(),
                    onValueChange = { nThreads = it.toInt() },
                    valueRange = 0.0f..(totalThreads).toFloat(),
                    steps = totalThreads,
                )
                Text(text = "$nThreads", style = MaterialTheme.typography.labelSmall)

                Spacer(modifier = Modifier.height(24.dp))

                GpuLayersSetting(
                    enableCpuInference = enableCpuInference,
                    onEnableCpuInferenceChange = { enableCpuInference = it },
                    nGpuLayers = nGpuLayers,
                    onNGpuLayersChange = { nGpuLayers = it },
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    Checkbox(checked = useMmap, onCheckedChange = { useMmap = it })
                    Column {
                        Text(text = "Use mmap", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text =
                                "Disable memory mapping (mmap) for potentially fewer pageouts and better performance on low-memory systems, but with slower load times and a risk of preventing loading large models.",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    Checkbox(checked = useMlock, onCheckedChange = { useMlock = it })
                    Column {
                        Text(text = "Use mlock", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text =
                                "Keep the model loaded in RAM for faster performance, but uses more memory and may load slower.",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }

        if (showSystemPromptsDialog) {
            SystemPromptsDialog(
                systemPrompts = systemPrompts,
                onPromptSelected = {
                    systemPrompt = it
                    showSystemPromptsDialog = false
                },
                onDeletePrompt = onDeleteSystemPrompt,
                onDismissRequest = { showSystemPromptsDialog = false },
            )
        }

        if (showAddSystemPromptDialog) {
            AddSystemPromptDialog(
                systemPrompt = systemPrompt,
                onAddSystemPrompt = onAddSystemPrompt,
                onDismissRequest = { showAddSystemPromptDialog = false },
            )
        }
    }
}

@Composable
private fun AddSystemPromptDialog(
    systemPrompt: String,
    onAddSystemPrompt: (String, String) -> Unit,
    onDismissRequest: () -> Unit,
) {
    var promptName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text("Save System Prompt") },
        text = {
            Column {
                Text("Enter a name for this system prompt:")
                Spacer(modifier = Modifier.height(8.dp))
                TextField(
                    value = promptName,
                    onValueChange = { promptName = it },
                    placeholder = { Text("Prompt Name") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (promptName.isNotBlank()) {
                        onAddSystemPrompt(promptName, systemPrompt)
                        onDismissRequest()
                    }
                },
            ) {
                Text("Save")
            }
        },
        dismissButton = { TextButton(onClick = onDismissRequest) { Text("Cancel") } },
    )
}

@Composable
private fun SystemPromptsDialog(
    systemPrompts: ImmutableList<SystemPrompt>,
    onPromptSelected: (String) -> Unit,
    onDeletePrompt: (Long) -> Unit,
    onDismissRequest: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text("Choose System Prompt") },
        text = {
            if (systemPrompts.isEmpty()) {
                Text("No system prompts saved.")
            } else {
                LazyColumn {
                    items(systemPrompts) { prompt ->
                        ListItem(
                            headlineContent = { Text(prompt.name) },
                            supportingContent = { Text(prompt.body, maxLines = 1) },
                            trailingContent = {
                                IconButton(onClick = { onDeletePrompt(prompt.id) }) {
                                    Icon(FeatherIcons.Trash2, contentDescription = "Delete Prompt")
                                }
                            },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onPromptSelected(prompt.body) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismissRequest) { Text("Close") } },
    )
}

@Composable
private fun GpuLayersSetting(
    enableCpuInference: Boolean,
    onEnableCpuInferenceChange: (Boolean) -> Unit,
    nGpuLayers: Int,
    onNGpuLayersChange: (Int) -> Unit,
) {
    var text by remember { mutableStateOf(nGpuLayers.toString()) }

    LaunchedEffect(nGpuLayers) {
        if (text.toIntOrNull() != nGpuLayers) {
            text = nGpuLayers.toString()
        }
    }

    Row(modifier = Modifier.fillMaxWidth()) {
        Checkbox(
            checked = enableCpuInference,
            onCheckedChange = onEnableCpuInferenceChange,
        )
        Column {
            Text(
                text = stringResource(R.string.chat_settings_label_enable_cpu_inference),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.chat_settings_desc_enable_cpu_inference),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }

    if (!enableCpuInference) {
        Spacer(modifier = Modifier.height(16.dp))
        val parsed = text.toIntOrNull()
        val isError = text.isNotEmpty() && (parsed == null || parsed < -1)
        Text(
            text = stringResource(R.string.chat_settings_label_n_gpu_layers),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(R.string.chat_settings_desc_n_gpu_layers),
            style = MaterialTheme.typography.labelSmall,
        )
        TextField(
            modifier = Modifier.fillMaxWidth(),
            value = text,
            onValueChange = { input ->
                text = input
                val value = input.toIntOrNull()
                if (value != null && value >= -1) {
                    onNGpuLayersChange(value)
                }
            },
            isError = isError,
            label = {
                if (isError) {
                    Text(stringResource(R.string.chat_settings_err_n_gpu_layers))
                } else {
                    Text(stringResource(R.string.chat_settings_hint_n_gpu_layers))
                }
            },
            keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number),
        )
    }
}
