package com.example.ui.components

import android.os.SystemClock
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.camera.CameraManager
import com.example.camera.CameraUiStatus
import com.example.camera.VideoRecordingManager
import com.example.data.CameraPreviewSize
import com.example.data.VideoQualityOption
import com.example.ui.theme.BorderFocus
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SignalRed
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun BoxWithConstraintsScope.FloatingCameraPreview(
    cameraManager: CameraManager,
    videoManager: VideoRecordingManager,
    cameraStatus: CameraUiStatus,
    previewSize: CameraPreviewSize,
    videoQuality: VideoQualityOption,
    initialXFraction: Float,
    initialYFraction: Float,
    onPositionChanged: (Float, Float) -> Unit,
    onCycleSize: () -> Unit,
    onHidePreview: () -> Unit,
    onTurnOffCamera: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current

    val widthPx = with(density) { previewSize.widthDp.dp.toPx() }
    val heightPx = with(density) { previewSize.heightDp.dp.toPx() }
    val marginPx = with(density) { 8.dp.toPx() }
    val maxXPx = (constraints.maxWidth - widthPx - marginPx).coerceAtLeast(marginPx)
    val maxYPx = (constraints.maxHeight - heightPx - marginPx).coerceAtLeast(marginPx)

    var offsetX by remember(previewSize, constraints.maxWidth) {
        mutableFloatStateOf(marginPx + (maxXPx - marginPx) * initialXFraction.coerceIn(0f, 1f))
    }
    var offsetY by remember(previewSize, constraints.maxHeight) {
        mutableFloatStateOf(marginPx + (maxYPx - marginPx) * initialYFraction.coerceIn(0f, 1f))
    }

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    // Auto-bind front camera when active & strictly unbind on background/exit
    DisposableEffect(lifecycleOwner, videoQuality) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> {
                    cameraManager.bindFrontCamera(
                        lifecycleOwner = lifecycleOwner,
                        previewView = previewView,
                        qualityOption = videoQuality,
                        onBeforeUnbind = { videoManager.stopStraySessionImmediately() },
                    )
                }
                Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> {
                    cameraManager.unbind(
                        onBeforeUnbind = { videoManager.stopStraySessionImmediately() },
                    )
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            cameraManager.bindFrontCamera(
                lifecycleOwner = lifecycleOwner,
                previewView = previewView,
                qualityOption = videoQuality,
                onBeforeUnbind = { videoManager.stopStraySessionImmediately() },
            )
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            cameraManager.unbind(
                onBeforeUnbind = { videoManager.stopStraySessionImmediately() },
            )
        }
    }

    val isRecording = cameraStatus is CameraUiStatus.Recording
    var recElapsedSec by remember { mutableLongStateOf(0L) }
    LaunchedEffect(cameraStatus) {
        if (cameraStatus is CameraUiStatus.Recording) {
            while (true) {
                recElapsedSec = ((SystemClock.elapsedRealtimeNanos() - cameraStatus.startedAtNanos) / 1_000_000_000L)
                    .coerceAtLeast(0L)
                delay(250L)
            }
        } else {
            recElapsedSec = 0L
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "rec_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
        label = "rec_alpha",
    )

    Surface(
        modifier = Modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
            .size(width = previewSize.widthDp.dp, height = previewSize.heightDp.dp)
            .pointerInput(maxXPx, maxYPx) {
                detectDragGestures(
                    onDragEnd = {
                        val xFrac = if (maxXPx > marginPx) (offsetX - marginPx) / (maxXPx - marginPx) else 0f
                        val yFrac = if (maxYPx > marginPx) (offsetY - marginPx) / (maxYPx - marginPx) else 0f
                        onPositionChanged(xFrac.coerceIn(0f, 1f), yFrac.coerceIn(0f, 1f))
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        offsetX = (offsetX + dragAmount.x).coerceIn(marginPx, maxXPx)
                        offsetY = (offsetY + dragAmount.y).coerceIn(marginPx, maxYPx)
                    },
                )
            }
            .testTag("floating_camera_preview"),
        shape = RoundedCornerShape(16.dp),
        color = SurfaceCard,
        shadowElevation = 10.dp,
        border = BorderStroke(
            width = if (isRecording) 2.dp else 1.dp,
            color = if (isRecording) SignalRed else BorderFocus,
        ),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp)),
            )

            if (cameraStatus is CameraUiStatus.Error) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.82f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Rounded.Videocam, contentDescription = null, tint = SignalRed, modifier = Modifier.size(22.dp))
                    Text(
                        text = cameraStatus.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // Top badge: REC or quality
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.Start,
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isRecording) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .alpha(pulseAlpha)
                                    .clip(CircleShape)
                                    .background(SignalRed)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = String.format(Locale.US, "REC %02d:%02d", recElapsedSec / 60, recElapsedSec % 60),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, fontSize = 9.sp),
                                color = TextPrimary,
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(NeonCyan)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = videoQuality.code,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, fontSize = 9.sp),
                                color = TextPrimary,
                            )
                        }
                    }
                }
            }

            // Bottom quick controls (resize, hide, turn off) — compact icons inside safe 48dp IconButtons
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.5f)),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onCycleSize,
                    modifier = Modifier.weight(1f).testTag("camera_resize_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AspectRatio,
                        contentDescription = "Đổi kích thước khung camera",
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                IconButton(
                    onClick = onHidePreview,
                    modifier = Modifier.weight(1f).testTag("camera_hide_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = "Ẩn khung camera",
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                IconButton(
                    onClick = onTurnOffCamera,
                    modifier = Modifier.weight(1f).testTag("camera_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tắt camera trước",
                        tint = SignalRed,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
