package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.VideoStatus
import com.example.domain.TimeFormatter
import com.example.ui.PbCelebrationState
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.OnNeonDark
import com.example.ui.theme.RecordAmber
import com.example.ui.theme.RecordGold
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun PbCelebrationBanner(
    celebration: PbCelebrationState?,
    onWatchVideo: (Long) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = celebration != null,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
        modifier = modifier,
    ) {
        if (celebration != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pb_celebration_banner"),
                shape = RoundedCornerShape(18.dp),
                color = SurfaceElevated,
                border = BorderStroke(
                    width = 1.5.dp,
                    brush = Brush.horizontalGradient(listOf(RecordGold, RecordAmber)),
                ),
                shadowElevation = 12.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    RecordGold.copy(alpha = 0.16f),
                                    RecordAmber.copy(alpha = 0.04f),
                                )
                            )
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(RecordGold.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = "Kỷ lục mới",
                                tint = RecordGold,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (celebration.isFirstSolve) {
                                    "KỶ LỤC ĐẦU TIÊN • 3x3"
                                } else {
                                    "KỶ LỤC MỚI! • 3x3"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = RecordGold,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "${TimeFormatter.formatMillis(celebration.durationMillis)}s",
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                                    color = TextPrimary,
                                )
                                if (celebration.previousBestMillis != null) {
                                    val delta = celebration.durationMillis - celebration.previousBestMillis
                                    if (delta < 0L) {
                                        Text(
                                            text = TimeFormatter.formatDelta(delta),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NeonGreen,
                                        )
                                    }
                                }
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = TextSecondary, modifier = Modifier.size(20.dp))
                        }
                    }

                    if (celebration.videoStatus != VideoStatus.NONE) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                when (celebration.videoStatus) {
                                    VideoStatus.PROCESSING -> {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                            color = RecordGold,
                                        )
                                        Text("Đang hoàn tất video PB…", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    }
                                    VideoStatus.SAVED -> {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(16.dp))
                                        Text("Đã tự động lưu video kỷ lục!", style = MaterialTheme.typography.bodySmall, color = NeonGreen)
                                    }
                                    VideoStatus.FAILED -> {
                                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = SignalRed, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = celebration.videoErrorMessage ?: "Không lưu được video (vẫn đã lưu thời gian)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SignalRed,
                                        )
                                    }
                                    VideoStatus.NONE -> Unit
                                }
                            }
                            if (celebration.videoStatus == VideoStatus.SAVED) {
                                Button(
                                    onClick = { onWatchVideo(celebration.solveId) },
                                    colors = ButtonDefaults.buttonColors(containerColor = RecordGold, contentColor = OnNeonDark),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.height(48.dp).testTag("pb_watch_video_button"),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Xem ngay")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
