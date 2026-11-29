package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AiTool
import com.example.model.AttachedImage
import com.example.ui.theme.SmartAiThemeTokens

@Composable
fun ChatComposer(
    inputText: String,
    selectedTool: AiTool?,
    pendingImage: AttachedImage?,
    isGenerating: Boolean,
    validationError: String?,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onCancelGeneration: () -> Unit,
    onOpenToolSelector: () -> Unit,
    onClearTool: () -> Unit,
    onPickPhoto: () -> Unit,
    onClearImage: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = SmartAiThemeTokens.colors
    val canSend = !isGenerating && (inputText.isNotBlank() || pendingImage != null)

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.96f)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
            ) {
                // Friendly Validation Error Banner
                AnimatedVisibility(
                    visible = validationError != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    if (validationError != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.errorContainer)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.5f),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("validation_error_banner")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = validationError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onDismissError,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss error",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Composer Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(tokens.cardSurface)
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    tokens.border,
                                    if (selectedTool != null) selectedTool.accentColor.copy(alpha = 0.45f)
                                    else tokens.indigoAccent.copy(alpha = 0.35f)
                                )
                            ),
                            shape = RoundedCornerShape(22.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    // Pending Image Attachment Preview
                    AnimatedVisibility(visible = pendingImage != null) {
                        if (pendingImage != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(tokens.cardElevated)
                                    .border(1.dp, tokens.border, RoundedCornerShape(14.dp))
                                    .padding(8.dp)
                            ) {
                                AttachedImageThumbnail(
                                    attachedImage = pendingImage,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pendingImage.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Attached for Image Understanding demo",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = tokens.textMuted,
                                        maxLines = 1
                                    )
                                }
                                IconButton(
                                    onClick = onClearImage,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove attached image",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Active Tool Chip Row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(tokens.cardElevated)
                                .border(
                                    1.dp,
                                    selectedTool?.accentColor?.copy(alpha = 0.45f) ?: tokens.border,
                                    RoundedCornerShape(50)
                                )
                                .clickable(onClick = onOpenToolSelector)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("composer_tool_chip")
                        ) {
                            Icon(
                                imageVector = selectedTool?.icon ?: Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = selectedTool?.accentColor ?: tokens.indigoAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = selectedTool?.title ?: "Select Tool",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }

                        if (selectedTool != null) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onClearTool)
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textMuted
                                )
                            }
                        }
                    }

                    // Input Field + Action Buttons
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        IconButton(
                            onClick = onPickPhoto,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("attach_image_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = stringResource(R.string.attach_image_cd),
                                tint = tokens.blueAccent
                            )
                        }

                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 12.dp, horizontal = 4.dp)
                        ) {
                            if (inputText.isEmpty()) {
                                Text(
                                    text = selectedTool?.inputPlaceholder
                                        ?: stringResource(R.string.input_placeholder),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = tokens.textMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = inputText,
                                onValueChange = onInputChange,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(tokens.indigoAccent),
                                maxLines = 5,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Send
                                ),
                                keyboardActions = KeyboardActions(
                                    onSend = { if (canSend) onSend() else onSend() }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("chat_input")
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // Send / Stop Button
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isGenerating -> Brush.linearGradient(
                                            colors = listOf(tokens.cardElevated, tokens.cardElevated)
                                        )
                                        canSend -> Brush.linearGradient(
                                            colors = listOf(tokens.indigoAccent, tokens.blueAccent)
                                        )
                                        else -> Brush.linearGradient(
                                            colors = listOf(tokens.cardElevated, tokens.cardElevated)
                                        )
                                    }
                                )
                                .border(
                                    width = 1.dp,
                                    color = when {
                                        isGenerating -> tokens.indigoAccent.copy(alpha = 0.65f)
                                        canSend -> tokens.blueAccent.copy(alpha = 0.5f)
                                        else -> tokens.border
                                    },
                                    shape = CircleShape
                                )
                                .clickable(
                                    onClick = if (isGenerating) onCancelGeneration else onSend
                                )
                                .testTag(if (isGenerating) "stop_generation_button" else "send_button")
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(34.dp),
                                    strokeWidth = 2.dp,
                                    color = tokens.blueAccent
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = "Stop simulated response",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = stringResource(R.string.send_message_cd),
                                    tint = if (canSend) MaterialTheme.colorScheme.onPrimary else tokens.textMuted,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "SMART AI Prototype • Simulated local responses, no API key required",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textMuted,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

@Composable
fun AttachedImageThumbnail(
    attachedImage: AttachedImage,
    modifier: Modifier = Modifier
) {
    when (attachedImage) {
        is AttachedImage.PickedUri -> {
            AsyncImage(
                model = attachedImage.uriString,
                contentDescription = attachedImage.label,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        }
        is AttachedImage.SampleAsset -> {
            Image(
                painter = painterResource(id = R.drawable.img_sample_workspace),
                contentDescription = attachedImage.label,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        }
    }
}
