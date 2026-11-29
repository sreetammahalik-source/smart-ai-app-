package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AiTool
import com.example.model.AttachedImage
import com.example.model.ChatMessage
import com.example.model.ChatSession
import com.example.ui.components.AttachedImageThumbnail
import com.example.ui.components.RichMessageBubble
import com.example.ui.components.ThinkingIndicatorBubble
import com.example.ui.theme.SmartAiThemeTokens

@Composable
fun ChatScreen(
    session: ChatSession,
    selectedTool: AiTool?,
    pendingImage: AttachedImage?,
    isGenerating: Boolean,
    copiedMessageId: String?,
    onSwitchTool: () -> Unit,
    onClearChat: () -> Unit,
    onPickPhoto: () -> Unit,
    onLoadDemoImage: () -> Unit,
    onStarterPromptClick: (String) -> Unit,
    onCopyMessage: (ChatMessage) -> Unit,
    onRetryError: (ChatMessage) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = SmartAiThemeTokens.colors
    val listState = rememberLazyListState()
    val activeTool = selectedTool ?: session.tool

    LaunchedEffect(session.messages.size, isGenerating) {
        val totalItems = session.messages.size + if (isGenerating) 1 else 0
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems)
        }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("chat_message_list")
        ) {
            // Active Tool Context Header
            item(key = "chat_header_card") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(tokens.cardSurface)
                            .border(1.dp, tokens.border, RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        (activeTool?.accentColor ?: tokens.indigoAccent).copy(alpha = 0.14f)
                                    )
                            ) {
                                Icon(
                                    imageVector = activeTool?.icon ?: Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = activeTool?.accentColor ?: tokens.indigoAccent,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = activeTool?.title ?: "General Assistant",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = activeTool?.description ?: "Simulated multi-purpose SMART AI chat.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .background(tokens.cardElevated)
                                    .border(1.dp, tokens.border, RoundedCornerShape(50))
                                    .clickable(onClick = onClearChat)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("clear_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = "Clear chat",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .background(tokens.cardElevated)
                                    .border(1.dp, tokens.border, RoundedCornerShape(50))
                                    .clickable(onClick = onSwitchTool)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .testTag("switch_tool_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = "Switch tool",
                                    tint = tokens.blueAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Tool",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // Dedicated Image Understanding Upload & Demo Interface
                    if (activeTool == AiTool.IMAGE_UNDERSTANDING) {
                        ImageUnderstandingDemoCard(
                            pendingImage = pendingImage,
                            isGenerating = isGenerating,
                            onPickPhoto = onPickPhoto,
                            onLoadDemoImage = onLoadDemoImage,
                            onAnalyzeNow = {
                                onStarterPromptClick("Analyze this image: describe objects, colors, and design details.")
                            }
                        )
                    }

                    // Quick Starter Prompts for Active Tool
                    if (activeTool != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            activeTool.starterPrompts.forEachIndexed { index, promptText ->
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(50))
                                        .background(tokens.cardElevated)
                                        .border(1.dp, tokens.border, RoundedCornerShape(50))
                                        .clickable { onStarterPromptClick(promptText) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("starter_prompt_$index")
                                ) {
                                    Text(
                                        text = promptText,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Messages Stream
            items(session.messages, key = { it.id }) { message ->
                RichMessageBubble(
                    message = message,
                    isCopied = copiedMessageId == message.id,
                    onCopyMessage = onCopyMessage,
                    onRetryError = onRetryError
                )
            }

            // Loading Animation Bubble
            if (isGenerating) {
                item(key = "thinking_indicator") {
                    ThinkingIndicatorBubble(toolTitle = activeTool?.title)
                }
            }
        }
    }
}

@Composable
private fun ImageUnderstandingDemoCard(
    pendingImage: AttachedImage?,
    isGenerating: Boolean,
    onPickPhoto: () -> Unit,
    onLoadDemoImage: () -> Unit,
    onAnalyzeNow: () -> Unit
) {
    val tokens = SmartAiThemeTokens.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(tokens.cardElevated)
            .border(1.dp, tokens.amethystAccent.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
            .padding(14.dp)
            .testTag("image_upload_demo_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (pendingImage != null) {
                AttachedImageThumbnail(
                    attachedImage = pendingImage,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, tokens.blueAccent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_sample_workspace),
                    contentDescription = "Sample workspace preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, tokens.border, RoundedCornerShape(12.dp))
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (pendingImage != null) pendingImage.label else "Image Upload & Analysis Demo",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (pendingImage != null) {
                        "Ready for simulated analysis. Tap Analyze Now or type a custom question below."
                    } else {
                        "Select a photo from your device or load our demo image to preview vision analysis."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(1.dp, tokens.indigoAccent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onPickPhoto)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("upload_photo_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Upload Photo",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (pendingImage != null) MaterialTheme.colorScheme.secondaryContainer else tokens.cardSurface)
                    .border(
                        1.dp,
                        if (pendingImage != null) tokens.blueAccent.copy(alpha = 0.55f) else tokens.border,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable(
                        enabled = !isGenerating,
                        onClick = if (pendingImage != null) onAnalyzeNow else onLoadDemoImage
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag(if (pendingImage != null) "analyze_image_now_button" else "load_demo_image_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = tokens.blueAccent,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (pendingImage != null) "Analyze Now" else "Demo Image",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
