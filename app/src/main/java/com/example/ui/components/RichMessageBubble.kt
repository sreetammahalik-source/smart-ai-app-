package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ChatMessage
import com.example.model.MessageRole
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SmartAiThemeTokens

@Composable
fun RichMessageBubble(
    message: ChatMessage,
    isCopied: Boolean,
    onCopyMessage: (ChatMessage) -> Unit,
    onRetryError: (ChatMessage) -> Unit,
    modifier: Modifier = Modifier
) {
    if (message.role == MessageRole.USER) {
        UserMessageBubble(
            message = message,
            isCopied = isCopied,
            onCopy = { onCopyMessage(message) },
            modifier = modifier
        )
    } else if (message.isError) {
        ErrorAssistantBubble(
            message = message,
            onRetry = { onRetryError(message) },
            modifier = modifier
        )
    } else {
        AssistantMessageBubble(
            message = message,
            isCopied = isCopied,
            onCopy = { onCopyMessage(message) },
            modifier = modifier
        )
    }
}

@Composable
private fun UserMessageBubble(
    message: ChatMessage,
    isCopied: Boolean,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = SmartAiThemeTokens.colors

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier
                .widthIn(max = 520.dp)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            tokens.indigoAccent.copy(alpha = 0.28f),
                            tokens.userBubbleSurface
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    color = tokens.indigoAccent.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp)
                )
                .padding(horizontal = 15.dp, vertical = 12.dp)
                .testTag("user_message_${message.id}")
        ) {
            if (message.attachedImage != null) {
                AttachedImageThumbnail(
                    attachedImage = message.attachedImage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onCopy)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("copy_user_message_button_${message.id}")
                ) {
                    Icon(
                        imageVector = if (isCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = "Copy message",
                        tint = if (isCopied) tokens.success else tokens.textMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isCopied) stringResource(R.string.copied) else "Copy",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = if (isCopied) tokens.success else tokens.textMuted
                    )
                }
                Text(
                    text = message.timestampLabel,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = tokens.textMuted
                )
            }
        }
    }
}

@Composable
private fun AssistantMessageBubble(
    message: ChatMessage,
    isCopied: Boolean,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = SmartAiThemeTokens.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("assistant_message_${message.id}"),
        horizontalArrangement = Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp))
                .background(tokens.cardSurface)
                .border(
                    width = 1.dp,
                    color = tokens.border,
                    shape = RoundedCornerShape(topStart = 6.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
                )
                .padding(16.dp)
        ) {
            // Assistant Header Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SmartAiLogoMark(size = 20.dp)
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (message.tool != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(message.tool.accentColor.copy(alpha = 0.14f))
                                .border(
                                    1.dp,
                                    message.tool.accentColor.copy(alpha = 0.35f),
                                    RoundedCornerShape(50)
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = message.tool.title,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = message.tool.accentColor
                            )
                        }
                    }
                    if (message.isSimulated) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(tokens.cardElevated)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Simulated",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = tokens.textMuted
                            )
                        }
                    }
                }

                Text(
                    text = message.timestampLabel,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = tokens.textMuted
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Formatted Message Blocks (Text + Code Blocks)
            FormattedAssistantContent(rawText = message.text)

            Spacer(modifier = Modifier.height(12.dp))

            // Bottom Action Row: Copy Response Button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(50))
                        .background(if (isCopied) tokens.successContainer else tokens.cardElevated)
                        .border(
                            1.dp,
                            if (isCopied) tokens.success.copy(alpha = 0.5f) else tokens.border,
                            RoundedCornerShape(50)
                        )
                        .clickable(onClick = onCopy)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("copy_response_button_${message.id}")
                ) {
                    Icon(
                        imageVector = if (isCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.copy_response),
                        tint = if (isCopied) tokens.success else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isCopied) stringResource(R.string.copied) else stringResource(R.string.copy_response),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isCopied) tokens.success else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorAssistantBubble(
    message: ChatMessage,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = SmartAiThemeTokens.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("error_message_${message.id}"),
        horizontalArrangement = Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.errorContainer)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.error.copy(alpha = 0.55f),
                    RoundedCornerShape(18.dp)
                )
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Unable to generate simulated response",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.9f)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .background(tokens.cardElevated)
                    .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f), RoundedCornerShape(50))
                    .clickable(onClick = onRetry)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("retry_message_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Retry message",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Retry",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun ThinkingIndicatorBubble(
    toolTitle: String?,
    modifier: Modifier = Modifier
) {
    val tokens = SmartAiThemeTokens.colors
    val infiniteTransition = rememberInfiniteTransition(label = "thinking_dots")

    val dot1 by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
        label = "dot1"
    )
    val dot2 by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550, delayMillis = 160), RepeatMode.Reverse),
        label = "dot2"
    )
    val dot3 by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550, delayMillis = 320), RepeatMode.Reverse),
        label = "dot3"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(tokens.cardSurface)
            .border(1.dp, tokens.border, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("loading_indicator_bubble")
    ) {
        SmartAiLogoMark(size = 20.dp)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = if (toolTitle != null) "$toolTitle is thinking" else "Generating prototype reply",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(dot1, dot2, dot3).forEach { alphaVal ->
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .alpha(alphaVal)
                        .clip(CircleShape)
                        .background(tokens.blueAccent)
                )
            }
        }
    }
}

private sealed interface ContentSegment {
    data class TextBlock(val text: String) : ContentSegment
    data class CodeBlock(val language: String, val code: String) : ContentSegment
}

@Composable
private fun FormattedAssistantContent(rawText: String) {
    val segments = remember(rawText) { parseMarkdownSegments(rawText) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        segments.forEach { segment ->
            when (segment) {
                is ContentSegment.CodeBlock -> {
                    CodeBlockCard(language = segment.language, code = segment.code)
                }
                is ContentSegment.TextBlock -> {
                    FormattedTextBlock(text = segment.text)
                }
            }
        }
    }
}

@Composable
private fun CodeBlockCard(
    language: String,
    code: String
) {
    val tokens = SmartAiThemeTokens.colors
    val clipboard = LocalClipboardManager.current
    var copiedCode by remember(code) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(tokens.codeBlockSurface)
            .border(1.dp, tokens.border, RoundedCornerShape(14.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .background(tokens.cardElevated.copy(alpha = 0.65f))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = language.ifBlank { "code" }.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.blueAccent
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        clipboard.setText(AnnotatedString(code))
                        copiedCode = true
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = if (copiedCode) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = "Copy code snippet",
                    tint = if (copiedCode) tokens.success else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (copiedCode) "Copied" else "Copy code",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (copiedCode) tokens.success else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(12.dp)
        ) {
            Text(
                text = code,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.5.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun FormattedTextBlock(text: String) {
    val tokens = SmartAiThemeTokens.colors
    val boldColor = MaterialTheme.colorScheme.onSurface
    val lines = text.lines()

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        lines.forEach { line ->
            val trimmed = line.trim()
            when {
                trimmed.isEmpty() -> Spacer(modifier = Modifier.height(2.dp))
                trimmed.startsWith("### ") -> {
                    Text(
                        text = buildInlineStyledText(trimmed.removePrefix("### "), tokens.blueAccent, boldColor),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = boldColor
                    )
                }
                trimmed.startsWith("> ") -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(tokens.cardElevated)
                            .border(1.dp, tokens.indigoAccent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = buildInlineStyledText(trimmed.removePrefix("> "), tokens.blueAccent, boldColor),
                            style = MaterialTheme.typography.bodyMedium,
                            color = boldColor
                        )
                    }
                }
                trimmed.startsWith("- ") -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyLarge,
                            color = tokens.indigoAccent,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = buildInlineStyledText(trimmed.removePrefix("- "), tokens.blueAccent, boldColor),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                trimmed.startsWith("_") && trimmed.endsWith("_") && trimmed.length > 2 -> {
                    Text(
                        text = trimmed.removeSurrounding("_"),
                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                        color = tokens.textMuted
                    )
                }
                else -> {
                    Text(
                        text = buildInlineStyledText(trimmed, tokens.blueAccent, boldColor),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun parseMarkdownSegments(input: String): List<ContentSegment> {
    val result = mutableListOf<ContentSegment>()
    val regex = Regex("```([a-zA-Z0-9_-]*)\\n([\\s\\S]*?)```")
    var lastIndex = 0
    for (match in regex.findAll(input)) {
        if (match.range.first > lastIndex) {
            val before = input.substring(lastIndex, match.range.first).trim()
            if (before.isNotEmpty()) result += ContentSegment.TextBlock(before)
        }
        val lang = match.groupValues[1]
        val code = match.groupValues[2].trimEnd()
        result += ContentSegment.CodeBlock(language = lang, code = code)
        lastIndex = match.range.last + 1
    }
    if (lastIndex < input.length) {
        val tail = input.substring(lastIndex).trim()
        if (tail.isNotEmpty()) result += ContentSegment.TextBlock(tail)
    }
    return result
}

private fun buildInlineStyledText(
    source: String,
    codeHighlightColor: androidx.compose.ui.graphics.Color,
    boldColor: androidx.compose.ui.graphics.Color
): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < source.length) {
        when {
            source.startsWith("**", i) -> {
                val end = source.indexOf("**", i + 2)
                if (end != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = boldColor)) {
                        append(source.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append(source[i])
                    i++
                }
            }
            source[i] == '`' -> {
                val end = source.indexOf('`', i + 1)
                if (end != -1) {
                    withStyle(
                        SpanStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            color = codeHighlightColor,
                            fontSize = 12.5.sp
                        )
                    ) {
                        append(source.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append(source[i])
                    i++
                }
            }
            else -> {
                append(source[i])
                i++
            }
        }
    }
}
