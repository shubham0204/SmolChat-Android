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

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.shubham0204.smollmandroid.R
import io.shubham0204.smollmandroid.ui.screens.chat.ChatActivity
import io.shubham0204.smollmandroid.ui.screens.model_download.DownloadModelActivity
import io.shubham0204.smollmandroid.ui.theme.SmolLMAndroidTheme
import org.koin.androidx.viewmodel.ext.android.viewModel

class ProcessTextActivity : ComponentActivity() {

    private val viewModel: ProcessTextViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val selectedText =
            intent?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.trim()
        if (selectedText.isNullOrEmpty()) {
            finish()
            return
        }
        val isReadOnly = intent?.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true) ?: true
        viewModel.initialize(selectedText = selectedText, isReadOnly = isReadOnly)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            SmolLMAndroidTheme {
                ProcessTextBottomSheet(
                    uiState = uiState,
                    builtInActions = viewModel.builtInActions,
                    onDismiss = { finish() },
                    onSelectModel = viewModel::selectModel,
                    onTaskClick = viewModel::runTask,
                    onBuiltInActionClick = viewModel::runBuiltInAction,
                    onCustomPromptSubmit = viewModel::runCustomPrompt,
                    onStopGeneration = viewModel::stopGeneration,
                    onBackToTasks = viewModel::resetToTaskPicker,
                    onCopyResponse = ::copyToClipboard,
                    onShareResponse = ::shareText,
                    onReplaceText = ::replaceSelectedText,
                    onOpenInChat = ::openInChat,
                    onDownloadModelsClick = ::openDownloadModels,
                )
            }
        }
    }

    private fun copyToClipboard(text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("SmolChat Response", text))
        Toast.makeText(this, getString(R.string.process_text_copied), Toast.LENGTH_SHORT).show()
    }

    private fun shareText(text: String) {
        val shareIntent =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
        startActivity(Intent.createChooser(shareIntent, getString(R.string.chat_message_share)))
    }

    private fun replaceSelectedText(replacement: String) {
        val resultIntent =
            Intent().apply {
                putExtra(Intent.EXTRA_PROCESS_TEXT, replacement)
            }
        setResult(Activity.RESULT_OK, resultIntent)
        finish()
    }

    private fun openInChat() {
        val chatId = viewModel.saveAsNewChat()
        val chatIntent =
            Intent(this, ChatActivity::class.java).apply {
                putExtra(EXTRA_CHAT_ID, chatId)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        startActivity(chatIntent)
        finish()
    }

    private fun openDownloadModels() {
        val downloadIntent =
            Intent(this, DownloadModelActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        startActivity(downloadIntent)
        finish()
    }

    companion object {
        const val EXTRA_CHAT_ID = "process_text_chat_id"
    }
}
