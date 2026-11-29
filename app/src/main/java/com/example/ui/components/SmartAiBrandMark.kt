package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PersonOutline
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.SmartAiThemeTokens

@Composable
fun SmartAiLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    val indigo = SmartAiThemeTokens.colors.indigoAccent
    val blue = SmartAiThemeTokens.colors.blueAccent
    val amethyst = SmartAiThemeTokens.colors.amethystAccent

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val cx = w / 2f
        val cy = h / 2f

        // Subtle orbital ring
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(indigo, blue),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            radius = w * 0.42f,
            style = Stroke(width = w * 0.085f, cap = StrokeCap.Round),
            alpha = 0.85f
        )

        // Original 4-point neural prism star
        val outer = w * 0.34f
        val inner = w * 0.11f
        val starPath = Path().apply {
            moveTo(cx, cy - outer)
            lineTo(cx + inner, cy - inner)
            lineTo(cx + outer, cy)
            lineTo(cx + inner, cy + inner)
            lineTo(cx, cy + outer)
            lineTo(cx - inner, cy + inner)
            lineTo(cx - outer, cy)
            lineTo(cx - inner, cy - inner)
            close()
        }
        drawPath(
            path = starPath,
            brush = Brush.linearGradient(
                colors = listOf(blue, indigo, amethyst),
                start = Offset(cx - outer, cy - outer),
                end = Offset(cx + outer, cy + outer)
            )
        )
    }
}

@Composable
fun SmartAiTopBar(
    showMenuButton: Boolean,
    isHomeView: Boolean,
    onOpenMenu: () -> Unit,
    onNewChat: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = SmartAiThemeTokens.colors

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.94f)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            val showPrototypePill = maxWidth >= 410.dp
            val isCompactPhone = maxWidth < 360.dp

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isCompactPhone) 8.dp else 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (showMenuButton) {
                            IconButton(
                                onClick = onOpenMenu,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Menu,
                                    contentDescription = stringResource(R.string.menu_cd),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onNewChat)
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                .testTag("brand_home_button")
                        ) {
                            SmartAiLogoMark(size = if (isCompactPhone) 24.dp else 26.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                    fontSize = if (isCompactPhone) 16.sp else 18.sp
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (showPrototypePill) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(tokens.cardSurface)
                                    .border(1.dp, tokens.border, RoundedCornerShape(50))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "PROTOTYPE",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = tokens.blueAccent,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // New Chat Pill Button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isHomeView) tokens.cardSurface
                                    else MaterialTheme.colorScheme.primaryContainer
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isHomeView) tokens.border else tokens.indigoAccent.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(50)
                                )
                                .clickable(onClick = onNewChat)
                                .padding(horizontal = if (isCompactPhone) 10.dp else 12.dp, vertical = 8.dp)
                                .testTag("new_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.new_chat),
                                tint = if (isHomeView) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.new_chat),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isHomeView) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1
                            )
                        }

                        // Profile / Settings Icon Button
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(tokens.cardSurface)
                                .border(1.dp, tokens.border, CircleShape)
                                .clickable(onClick = onOpenSettings)
                                .testTag("profile_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonOutline,
                                contentDescription = stringResource(R.string.profile_settings_cd),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(tokens.borderSubtle)
                )
            }
        }
    }
}
