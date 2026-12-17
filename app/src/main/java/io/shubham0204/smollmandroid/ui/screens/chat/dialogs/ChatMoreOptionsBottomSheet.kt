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

package io.shubham0204.smollmandroid.ui.screens.chat.dialogs

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import compose.icons.FeatherIcons
import compose.icons.feathericons.Cpu
import compose.icons.feathericons.Delete
import compose.icons.feathericons.Download
import compose.icons.feathericons.Folder
import compose.icons.feathericons.Layout
import compose.icons.feathericons.Package
import compose.icons.feathericons.Settings
import compose.icons.feathericons.Upload
import compose.icons.feathericons.XCircle
import compose.icons.feathericons.Zap
import io.shubham0204.smollmandroid.R
import io.shubham0204.smollmandroid.data.Chat
import io.shubham0204.smollmandroid.services.ImportExportChatService
import io.shubham0204.smollmandroid.ui.preview.dummyChats
import io.shubham0204.smollmandroid.ui.screens.chat.ChatScreenUIEvent

@Preview
@Composable
private fun PreviewChatMoreOptionsBottomSheet() {
    ChatMoreOptionsBottomSheet(
        chat = dummyChats[0],
        isExpanded = true,
        showRAMUsageLabel = true,
        onEditChatSettingsClick = {},
        onBenchmarkModelClick = {},
        onEvent = {},
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatMoreOptionsBottomSheet(
    chat: Chat,
    isExpanded: Boolean,
    showRAMUsageLabel: Boolean,
    onEditChatSettingsClick: () -> Unit,
    onBenchmarkModelClick: () -> Unit,
    onEvent: (ChatScreenUIEvent) -> Unit,
) {
    val createFileLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json"),
        ) { jsonFileUri ->
            if (jsonFileUri == null) return@rememberLauncherForActivityResult
            onEvent(ChatScreenUIEvent.DialogEvents.ExportChat(chat, jsonFileUri))
        }
    val openChatJsonFileLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { jsonFileUri ->
            if (jsonFileUri == null) return@rememberLauncherForActivityResult
            onEvent(ChatScreenUIEvent.DialogEvents.ImportChat(jsonFileUri))
        }

    if (isExpanded) {
        ModalBottomSheet(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            onDismissRequest = {
                onEvent(ChatScreenUIEvent.DialogEvents.ToggleMoreOptionsPopup(visible = false))
            },
        ) {
            val scope =
                object : EventScope {
                    override fun onEvent(event: ChatScreenUIEvent) {
                        onEvent(event)
                    }
                }
            with(scope) {
                BottomSheetMenuItem(
                    icon = FeatherIcons.Settings,
                    text = stringResource(R.string.chat_options_edit_settings),
                ) {
                    onEditChatSettingsClick()
                }
                BottomSheetMenuItem(
                    icon = FeatherIcons.Folder,
                    text = stringResource(R.string.chat_options_change_folder),
                ) {
                    onEvent(ChatScreenUIEvent.DialogEvents.ToggleChangeFolderDialog(visible = true))
                }
                BottomSheetMenuItem(
                    icon = FeatherIcons.Package,
                    text = stringResource(R.string.chat_options_change_model),
                ) {
                    onEvent(
                        ChatScreenUIEvent.DialogEvents.ToggleSelectModelListDialog(visible = true),
                    )
                }
                BottomSheetMenuItem(
                    icon = FeatherIcons.Zap,
                    text = stringResource(R.string.chat_options_benchmark_model),
                    onClick = onBenchmarkModelClick,
                )
                HorizontalDivider(modifier = Modifier.fillMaxWidth())
                BottomSheetMenuItem(
                    icon = FeatherIcons.Layout,
                    text =
                        stringResource(
                            R.string.dialog_ctx_usage_text,
                            chat.contextSizeConsumed,
                            chat.contextSize,
                        ),
                    onClick = null,
                )
                BottomSheetMenuItem(
                    icon = FeatherIcons.Cpu,
                    text =
                        stringResource(
                            if (showRAMUsageLabel) R.string.chat_options_hide_ram
                            else R.string.chat_options_show_ram,
                        ),
                ) {
                    onEvent(ChatScreenUIEvent.DialogEvents.ToggleRAMUsageLabel)
                }
                HorizontalDivider(modifier = Modifier.fillMaxWidth())
                BottomSheetMenuItem(
                    icon = FeatherIcons.Download,
                    text = stringResource(R.string.chat_options_import_chat),
                ) {
                    openChatJsonFileLauncher.launch(arrayOf("application/json"))
                }
                BottomSheetMenuItem(
                    icon = FeatherIcons.Upload,
                    text = stringResource(R.string.chat_options_export_chat),
                ) {
                    createFileLauncher.launch(
                        "${ImportExportChatService.getJsonFileName(chat.name)}.json",
                    )
                }
                HorizontalDivider(modifier = Modifier.fillMaxWidth())
                BottomSheetMenuItem(
                    icon = FeatherIcons.Delete,
                    text = stringResource(R.string.dialog_title_delete_chat),
                    isDestructive = true,
                ) {
                    onEvent(ChatScreenUIEvent.ChatEvents.OnDeleteChat(chat))
                }
                BottomSheetMenuItem(
                    icon = FeatherIcons.XCircle,
                    text = stringResource(R.string.chat_options_clear_messages),
                    isDestructive = true,
                ) {
                    onEvent(ChatScreenUIEvent.ChatEvents.OnDeleteChatMessages(chat))
                }
            }
        }
    }
}

private interface EventScope {
    fun onEvent(event: ChatScreenUIEvent)
}

@Composable
private fun EventScope.BottomSheetMenuItem(
    icon: ImageVector,
    text: String,
    isDestructive: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    ListItem(
        leadingContent = {
            Icon(
                icon,
                contentDescription = text,
                tint =
                    if (isDestructive) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.secondary,
            )
        },
        headlineContent = {
            Text(
                text,
                style = MaterialTheme.typography.labelMedium,
                color =
                    if (isDestructive) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurface,
            )
        },
        modifier =
            Modifier.fillMaxWidth().clickable {
                onClick?.invoke()
                onEvent(ChatScreenUIEvent.DialogEvents.ToggleMoreOptionsPopup(visible = false))
            },
    )
}
