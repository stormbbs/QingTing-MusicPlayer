package com.tom.musicplayer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tom.musicplayer.model.AbRepeatState
import java.util.Locale

/**
 * 播放页的 A/B 复听控制区。
 *
 * 听英文资料时，「设 A / 设 B」是边听边按的高频动作，所以这两个键和循环开关
 * 永远露在外面；微调（±1 秒 / ±5 秒）和「跳回 A」收在展开区，不占平时屏幕。
 */
@Composable
fun AbRepeatPanel(
    state: AbRepeatState,
    onSetA: () -> Unit,
    onSetB: () -> Unit,
    onToggleLoop: () -> Unit,
    onClear: () -> Unit,
    onNudge: (isA: Boolean, deltaMs: Long) -> Unit,
    onJumpToA: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val active = state.ready && state.enabled

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = if (active) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    contentColor = if (active) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    Text(
                        text = "AB",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "A/B 复听",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = when {
                            !state.ready -> "听英文资料时，标两个点反复听这一段"
                            active -> "${formatAbTime(state.aMs)} → ${formatAbTime(state.bMs)} · 循环中"
                            else -> "${formatAbTime(state.aMs)} → ${formatAbTime(state.bMs)} · 已暂停"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                IconButton(onClick = { expanded = true }) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "微调 A / B 点",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SmallActionButton(
                    text = "设 A",
                    emphasized = state.aMs != null,
                    onClick = onSetA,
                    modifier = Modifier.weight(1f)
                )
                SmallActionButton(
                    text = if (active) "循环开" else "循环关",
                    emphasized = active,
                    enabled = state.ready,
                    onClick = onToggleLoop,
                    modifier = Modifier.weight(1f)
                )
                SmallActionButton(
                    text = "设 B",
                    emphasized = state.bMs != null,
                    onClick = onSetB,
                    modifier = Modifier.weight(1f)
                )
                SmallActionButton(
                    text = "清除",
                    emphasized = false,
                    onClick = onClear,
                    modifier = Modifier.weight(1f)
                )
            }

        }
    }

    // 微调放弹窗里，不占播放页高度：展开时不能把播放/暂停键挤出屏幕，
    // 听英文资料要反复暂停查词，那三个键必须一直在原地够得着。
    if (expanded) {
        AbNudgeDialog(
            state = state,
            onDismiss = { expanded = false },
            onNudge = onNudge,
            onJumpToA = onJumpToA
        )
    }
}

@Composable
private fun AbNudgeDialog(
    state: AbRepeatState,
    onDismiss: () -> Unit,
    onNudge: (isA: Boolean, deltaMs: Long) -> Unit,
    onJumpToA: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("微调 A / B 点") },
        text = {
            Column {
                AbPointNudgeRow(
                    label = "A",
                    time = formatAbTime(state.aMs),
                    enabled = state.aMs != null,
                    onNudge = { delta -> onNudge(true, delta) }
                )
                AbPointNudgeRow(
                    label = "B",
                    time = formatAbTime(state.bMs),
                    enabled = state.bMs != null,
                    onNudge = { delta -> onNudge(false, delta) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (state.ready) {
                        String.format(Locale.getDefault(), "区间 %.1f 秒", state.spanMs / 1000.0)
                    } else {
                        "先设 A，再在后面设 B"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "开启循环后，播放到 B 会自动回到 A；息屏、锁屏也会一直循环。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onJumpToA(); onDismiss() },
                enabled = state.aMs != null
            ) {
                Text("跳回 A")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("完成") } }
    )
}

@Composable
private fun SmallActionButton(
    text: String,
    emphasized: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(36.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (emphasized) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
            contentColor = if (emphasized) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            disabledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
            disabledContentColor = MaterialTheme.colorScheme.outline
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
private fun AbPointNudgeRow(
    label: String,
    time: String,
    enabled: Boolean,
    onNudge: (Long) -> Unit
) {
    // 时间和四个微调键分两行：挤在一行时 Material 按钮的最小宽度会把
    // "00:36.9" 折成三行，弹窗里根本没法看。
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = time,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(-5_000L, -1_000L, 1_000L, 5_000L).forEach { delta ->
                TextButton(
                    onClick = { onNudge(delta) },
                    enabled = enabled,
                    contentPadding = PaddingValues(0.dp),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).height(32.dp)
                ) {
                    Text(
                        text = when (delta) {
                            -5_000L -> "-5s"
                            -1_000L -> "-1s"
                            1_000L -> "+1s"
                            else -> "+5s"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * 进度条下方的区间指示：把 A–B 这段按总时长的比例画成一条短色带，
 * 一眼能看出复听的是整首里的哪一段。
 */
@Composable
fun AbRangeBar(
    aMs: Long?,
    bMs: Long?,
    durationMs: Long,
    modifier: Modifier = Modifier
) {
    if (aMs == null || bMs == null || durationMs <= 0L || bMs <= aMs) {
        Spacer(modifier = modifier.height(4.dp))
        return
    }
    BoxWithConstraints(modifier = modifier.fillMaxWidth().height(4.dp)) {
        val start = (aMs.toFloat() / durationMs.toFloat() * maxWidth.value).dp
        val width = ((bMs - aMs).toFloat() / durationMs.toFloat() * maxWidth.value).dp
            .coerceAtLeast(3.dp)
        Box(
            modifier = Modifier
                .offset(x = start)
                .width(width)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.8f))
        )
    }
}

/** A/B 点显示到 0.1 秒：标一句英文的起止位置时，秒级精度不够用。 */
private fun formatAbTime(ms: Long?): String {
    if (ms == null) return "--:--.-"
    val value = ms.coerceAtLeast(0L)
    val minutes = value / 60_000L
    val seconds = (value % 60_000L) / 1_000L
    val tenths = (value % 1_000L) / 100L
    return String.format(Locale.getDefault(), "%02d:%02d.%d", minutes, seconds, tenths)
}
