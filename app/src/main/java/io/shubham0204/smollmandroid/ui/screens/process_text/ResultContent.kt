package io.shubham0204.smollmandroid.ui.screens.process_text

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import compose.icons.FeatherIcons
import compose.icons.feathericons.Check
import compose.icons.feathericons.Copy
import compose.icons.feathericons.MessageSquare
import compose.icons.feathericons.Share2
import compose.icons.feathericons.Square
import io.shubham0204.smollmandroid.R
import io.shubham0204.smollmandroid.ui.screens.chat.MessageSegment
import io.shubham0204.smollmandroid.ui.screens.chat.messages.ChatMessageText
import io.shubham0204.smollmandroid.ui.screens.chat.messages.CodeBlockMessageText
import java.util.Locale

@Composable
fun ResultContent(
    uiState: ProcessTextUiState,
    onStopGeneration: () -> Unit,
    onCopyResponse: (String) -> Unit,
    onShareResponse: (String) -> Unit,
    onReplaceText: (String) -> Unit,
    onOpenInChat: () -> Unit,
) {
    ResultGenerationStatus(
        uiState = uiState,
        onStopGeneration = onStopGeneration,
    )
    ResultText(
        uiState = uiState,
        onCopyResponse = onCopyResponse,
    )
    ResultMetrics(
        uiState = uiState,
    )
    ResultActions(
        uiState = uiState,
        onCopyResponse = onCopyResponse,
        onShareResponse = onShareResponse,
        onReplaceText = onReplaceText,
        onOpenInChat = onOpenInChat,
    )
}

@Composable
private fun ResultGenerationStatus(
    uiState: ProcessTextUiState,
    onStopGeneration: () -> Unit,
) {
    if (uiState.isLoadingModel || uiState.isGenerating) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text =
                    if (uiState.isLoadingModel) {
                        stringResource(R.string.process_text_loading_model)
                    } else {
                        stringResource(R.string.process_text_generating)
                    },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onStopGeneration) {
                Icon(
                    imageVector = FeatherIcons.Square,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = stringResource(R.string.process_text_stop))
            }
        }
    }

    if (!uiState.errorMessage.isNullOrBlank()) {
        Box(
            modifier =
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(12.dp),
        ) {
            Text(
                text = uiState.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun ResultText(
    uiState: ProcessTextUiState,
    onCopyResponse: (String) -> Unit,
) {
    val scrollState = rememberScrollState()
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    if (uiState.renderedSegments.isNotEmpty() || uiState.responseText.isNotBlank()) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .heightIn(min = 64.dp, max = 320.dp)
                    .verticalScroll(scrollState)
                    .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            uiState.renderedSegments.forEach { segment ->
                when (segment) {
                    is MessageSegment.TextSegment -> {
                        ChatMessageText(
                            message = segment.spanned,
                            modifier = Modifier.fillMaxWidth(),
                            textSize = 15f,
                            textColor = textColor,
                            onLongClick = { onCopyResponse(uiState.responseText) },
                        )
                    }

                    is MessageSegment.CodeSegment -> {
                        CodeBlockMessageText(
                            segment = segment,
                            onLongClick = { onCopyResponse(segment.rawCode) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultMetrics(
    uiState: ProcessTextUiState,
) {
    if (!uiState.isLoadingModel && !uiState.isGenerating && uiState.generationSpeed != null) {
        Spacer(modifier = Modifier.height(6.dp))
        val speedStr = String.format(Locale.US, "%.1f tok/s", uiState.generationSpeed)
        val ttftStr =
            uiState.timeToFirstTokenSecs?.let {
                String.format(Locale.US, " · TTFT %.2fs", it)
            } ?: ""
        Text(
            text = "$speedStr$ttftStr",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ResultActions(
    uiState: ProcessTextUiState,
    onCopyResponse: (String) -> Unit,
    onShareResponse: (String) -> Unit,
    onReplaceText: (String) -> Unit,
    onOpenInChat: () -> Unit,
) {
    if (!uiState.isLoadingModel && !uiState.isGenerating && uiState.responseText.isNotBlank()) {
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!uiState.isReadOnly) {
                Button(onClick = { onReplaceText(uiState.responseText) }) {
                    Icon(
                        imageVector = FeatherIcons.Check,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.process_text_replace))
                }
            }

            FilledTonalButton(onClick = { onCopyResponse(uiState.responseText) }) {
                Icon(
                    imageVector = FeatherIcons.Copy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.chat_message_copy))
            }

            OutlinedButton(onClick = { onShareResponse(uiState.responseText) }) {
                Icon(
                    imageVector = FeatherIcons.Share2,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.chat_message_share))
            }

            OutlinedButton(onClick = onOpenInChat) {
                Icon(
                    imageVector = FeatherIcons.MessageSquare,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.process_text_open_in_chat))
            }
        }
    }
}
