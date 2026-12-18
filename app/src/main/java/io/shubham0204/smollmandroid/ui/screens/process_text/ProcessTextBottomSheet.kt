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

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import compose.icons.FeatherIcons
import compose.icons.feathericons.ArrowLeft
import compose.icons.feathericons.Download
import compose.icons.feathericons.X
import compose.icons.feathericons.Zap
import io.shubham0204.smollmandroid.R
import io.shubham0204.smollmandroid.data.LLMModel
import io.shubham0204.smollmandroid.data.Task
import io.shubham0204.smollmandroid.ui.preview.dummyLLMModels
import io.shubham0204.smollmandroid.ui.preview.dummyTasksList
import io.shubham0204.smollmandroid.ui.screens.chat.animatedChatGradientBackground
import io.shubham0204.smollmandroid.ui.theme.SmolLMAndroidTheme




@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProcessTextBottomSheet(
    uiState: ProcessTextUiState,
    builtInActions: List<BuiltInAction>,
    onDismiss: () -> Unit,
    onSelectModel: (Long) -> Unit,
    onTaskClick: (Task) -> Unit,
    onBuiltInActionClick: (BuiltInAction) -> Unit,
    onCustomPromptSubmit: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onBackToTasks: () -> Unit,
    onCopyResponse: (String) -> Unit,
    onShareResponse: (String) -> Unit,
    onReplaceText: (String) -> Unit,
    onOpenInChat: () -> Unit,
    onDownloadModelsClick: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
    ) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .animatedChatGradientBackground(
                        isGenerating = uiState.isGenerating || uiState.isLoadingModel,
                    )
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                BottomSheetDefaults.DragHandle()
            }
            SheetHeader(
                title =
                    uiState.activeActionName ?: stringResource(R.string.process_text_sheet_title),
                subtitle = uiState.activeModelName,
                showBack = uiState.activeActionName != null,
                onBack = onBackToTasks,
                onClose = onDismiss,
            )
            Spacer(modifier = Modifier.height(10.dp))
            SelectedTextPreviewCard(text = uiState.selectedText)
            Spacer(modifier = Modifier.height(12.dp))
            when {
                uiState.models.isEmpty() -> {
                    NoModelsState(onDownloadModelsClick = onDownloadModelsClick)
                }

                uiState.activeActionName == null -> {
                    TaskPickerContent(
                        tasks = uiState.tasks,
                        builtInActions = builtInActions,
                        models = uiState.models,
                        selectedModelId = uiState.selectedModelId,
                        onSelectModel = onSelectModel,
                        onTaskClick = onTaskClick,
                        onBuiltInActionClick = onBuiltInActionClick,
                        onCustomPromptSubmit = onCustomPromptSubmit,
                    )
                }

                else -> {
                    ResultContent(
                        uiState = uiState,
                        onStopGeneration = onStopGeneration,
                        onCopyResponse = onCopyResponse,
                        onShareResponse = onShareResponse,
                        onReplaceText = onReplaceText,
                        onOpenInChat = onOpenInChat,
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetHeader(
    title: String,
    subtitle: String?,
    showBack: Boolean,
    onBack: () -> Unit,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showBack) {
            IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = FeatherIcons.ArrowLeft,
                    contentDescription = stringResource(R.string.process_text_back),
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = FeatherIcons.X,
                contentDescription = stringResource(R.string.process_text_close),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SelectedTextPreviewCard(text: String) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Surface(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { expanded = !expanded }
                .animateContentSize(),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = stringResource(R.string.process_text_selected_label),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (expanded) 12 else 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NoModelsState(onDownloadModelsClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.process_text_no_models_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.process_text_no_models_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Button(onClick = onDownloadModelsClick) {
            Icon(
                imageVector = FeatherIcons.Download,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = stringResource(R.string.process_text_download_models))
        }
    }
}

@Composable
private fun TaskPickerContent(
    tasks: List<Task>,
    builtInActions: List<BuiltInAction>,
    models: List<LLMModel>,
    selectedModelId: Long,
    onSelectModel: (Long) -> Unit,
    onTaskClick: (Task) -> Unit,
    onBuiltInActionClick: (BuiltInAction) -> Unit,
    onCustomPromptSubmit: (String) -> Unit,
) {
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(scrollState),
    ) {
        SavedTasksContent(
            tasks = tasks,
            onTaskClick = onTaskClick,
        )
        CommonTasksContent(
            builtInActions = builtInActions,
            selectedModelId = selectedModelId,
            models = models,
            onSelectModel = onSelectModel,
            onBuiltInActionClick = onBuiltInActionClick,
        )
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(12.dp))
        CustomInstructionInput(onCustomPromptSubmit)
    }
}

@Preview
@Composable
private fun PreviewProcessTextBottomSheet() {
    SmolLMAndroidTheme {
        ProcessTextBottomSheet(
            uiState =
                ProcessTextUiState(
                    selectedText = "This is sample text selected by the user for processing.",
                    tasks = dummyTasksList,
                    models = dummyLLMModels,
                    selectedModelId = 2L,
                    activeModelName = "Phi-3 Mini 4k",
                ),
            builtInActions =
                listOf(
                    BuiltInAction(
                        id = "summarize",
                        label = "Summarize",
                        systemPrompt = "Summarize this",
                        icon = FeatherIcons.Zap,
                    ),
                    BuiltInAction(
                        id = "explain",
                        label = "Explain",
                        systemPrompt = "Explain this",
                        icon = FeatherIcons.Zap,
                    ),
                    BuiltInAction(
                        id = "rewrite",
                        label = "Rewrite",
                        systemPrompt = "Rewrite this",
                        icon = FeatherIcons.Zap,
                    ),
                ),
            onDismiss = {},
            onSelectModel = {},
            onTaskClick = {},
            onBuiltInActionClick = {},
            onCustomPromptSubmit = {},
            onStopGeneration = {},
            onBackToTasks = {},
            onCopyResponse = {},
            onShareResponse = {},
            onReplaceText = {},
            onOpenInChat = {},
            onDownloadModelsClick = {},
        )
    }
}
