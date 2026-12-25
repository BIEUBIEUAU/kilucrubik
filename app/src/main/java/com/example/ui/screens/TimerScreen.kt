package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.camera.CameraManager
import com.example.camera.CameraUiStatus
import com.example.camera.VideoRecordingManager
import com.example.data.AppSettings
import com.example.data.PenaltyType
import com.example.data.SolveRecord
import com.example.domain.Rubik3x3Stats
import com.example.domain.TimeFormatter
import com.example.domain.TimerPhase
import com.example.ui.PbCelebrationState
import com.example.ui.TimerUiState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.FloatingCameraPreview
import com.example.ui.components.MetricTile
import com.example.ui.components.PbCelebrationBanner
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.RecordAmber
import com.example.ui.theme.RecordGold
import com.example.ui.theme.SignalRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TimerScreen(
    settings: AppSettings,
    timerState: TimerUiState,
    stats: Rubik3x3Stats,
    pbCelebration: PbCelebrationState?,
    cameraStatus: CameraUiStatus,
    lowStorageWarning: Boolean,
    cameraManager: CameraManager,
    videoManager: VideoRecordingManager,
    onRefreshScramble: () -> Unit,
    onPadPressDown: () -> Unit,
    onPadRelease: () -> Unit,
    onCancelInspection: () -> Unit,
    onToggleAutoCamera: (Boolean) -> Unit,
    onSetCameraVisible: (Boolean) -> Unit,
    onMarkPermissionRequested: () -> Unit,
    onCycleCameraSize: () -> Unit,
    onCameraPositionChanged: (Float, Float) -> Unit,
    onSetPenalty: (SolveRecord, PenaltyType) -> Unit,
    onDeleteSolve: (SolveRecord) -> Unit,
    onDismissPbCelebration: () -> Unit,
    onWatchPbVideo: (Long) -> Unit,
    onWatchLastSolveVideo: (SolveRecord) -> Unit,
    onNotifyMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    var showPermissionDeniedDialog by remember { mutableStateOf(false) }
    var solvePendingDelete by remember { mutableStateOf<SolveRecord?>(null) }
    var spaceHeld by remember { mutableStateOf(false) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val camGranted = grants[Manifest.permission.CAMERA] == true
        hasCameraPermission = camGranted
        if (camGranted) {
            onSetCameraVisible(true)
        } else {
            showPermissionDeniedDialog = true
        }
    }

    // Auto-request CAMERA permission on very first launch when auto-camera is enabled
    LaunchedEffect(settings.autoStartCamera, settings.cameraPermissionRequestedOnce) {
        hasCameraPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (settings.autoStartCamera && !hasCameraPermission && !settings.cameraPermissionRequestedOnce) {
            onMarkPermissionRequested()
            val perms = buildList {
                add(Manifest.permission.CAMERA)
                if (settings.recordAudioEnabled) add(Manifest.permission.RECORD_AUDIO)
            }.toTypedArray()
            permissionLauncher.launch(perms)
        }
        runCatching { focusRequester.requestFocus() }
    }

    val isRunning = timerState.phase == TimerPhase.RUNNING
    val isInspecting = timerState.phase == TimerPhase.INSPECTION
    val chromeAlpha by animateFloatAsState(
        targetValue = if (isRunning) 0.14f else 1f,
        animationSpec = spring(),
        label = "chrome_alpha",
    )

    val timerColor by animateColorAsState(
        targetValue = when (timerState.phase) {
            TimerPhase.IDLE -> MaterialTheme.colorScheme.onBackground
            TimerPhase.INSPECTION -> when (timerState.inspectionPenaltyPreview) {
                PenaltyType.DNF -> SignalRed
                PenaltyType.PLUS_TWO -> RecordAmber
                PenaltyType.NONE -> if (timerState.inspectionRemainingSec <= 3) RecordAmber else NeonCyan
            }
            TimerPhase.HOLDING -> SignalRed
            TimerPhase.READY -> NeonGreen
            TimerPhase.RUNNING -> NeonCyan
            TimerPhase.STOPPED_LOCKED -> if (timerState.lastSolve?.isPersonalBest == true) RecordGold else NeonCyan
        },
        label = "timer_color",
    )

    val glowColor by animateColorAsState(
        targetValue = when (timerState.phase) {
            TimerPhase.HOLDING -> SignalRed.copy(alpha = 0.25f)
            TimerPhase.READY -> NeonGreen.copy(alpha = 0.30f)
            TimerPhase.RUNNING -> NeonCyan.copy(alpha = 0.18f)
            TimerPhase.INSPECTION -> RecordAmber.copy(alpha = 0.16f)
            TimerPhase.STOPPED_LOCKED -> if (timerState.lastSolve?.isPersonalBest == true) RecordGold.copy(alpha = 0.24f) else NeonCyan.copy(alpha = 0.10f)
            TimerPhase.IDLE -> NeonCyan.copy(alpha = 0.08f)
        },
        label = "glow_color",
    )

    val displayedText = when {
        timerState.phase == TimerPhase.INSPECTION -> when (timerState.inspectionPenaltyPreview) {
            PenaltyType.DNF -> "DNF"
            PenaltyType.PLUS_TWO -> "+2"
            PenaltyType.NONE -> "${timerState.inspectionRemainingSec.coerceAtLeast(0)}"
        }
        timerState.phase == TimerPhase.HOLDING || timerState.phase == TimerPhase.READY -> "0.000"
        timerState.phase == TimerPhase.RUNNING -> TimeFormatter.formatMillis(timerState.displayMillis)
        timerState.displayPenalty == PenaltyType.DNF -> "DNF"
        timerState.displayPenalty == PenaltyType.PLUS_TWO -> "${TimeFormatter.formatMillis(timerState.displayMillis + 2_000L)}+"
        else -> TimeFormatter.formatMillis(timerState.displayMillis)
    }

    val hintText = when (timerState.phase) {
        TimerPhase.IDLE -> if (settings.inspectionEnabled) "Chạm để bắt đầu kiểm tra 15s" else "Chạm giữ (${settings.holdDelayMillis}ms) để chuẩn bị • Phím Space"
        TimerPhase.INSPECTION -> "Đang kiểm tra • Giữ màn hình để bắt đầu giải"
        TimerPhase.HOLDING -> "Tiếp tục giữ…"
        TimerPhase.READY -> "Thả tay để bắt đầu!"
        TimerPhase.RUNNING -> "Chạm màn hình để dừng"
        TimerPhase.STOPPED_LOCKED -> "Đã lưu kết quả 3x3"
    }

    val showCameraOverlay = settings.autoStartCamera && settings.cameraVisible && hasCameraPermission

    Box(
        modifier = modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.key == Key.Spacebar && solvePendingDelete == null && !showPermissionDeniedDialog) {
                    when (event.type) {
                        KeyEventType.KeyDown -> {
                            if (!spaceHeld) {
                                spaceHeld = true
                                onPadPressDown()
                            }
                            true
                        }
                        KeyEventType.KeyUp -> {
                            spaceHeld = false
                            onPadRelease()
                            true
                        }
                        else -> false
                    }
                } else false
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth().alpha(chromeAlpha),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Surface(
                        color = NeonCyan.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f)),
                        modifier = Modifier.size(36.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Speed, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(20.dp))
                        }
                    }
                    Column {
                        Text(
                            text = "Rubik Timer Pro",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = when {
                                showCameraOverlay -> "3x3 • Camera tự bật • ${settings.videoQuality.code}"
                                settings.autoStartCamera && !hasCameraPermission -> "3x3 • Chưa cấp quyền camera"
                                settings.autoStartCamera && !settings.cameraVisible -> "3x3 • Khung camera đang ẩn"
                                else -> "Rubik 3x3 • Chính xác 0.001s"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (showCameraOverlay) NeonGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Quick Camera Control Pill on Main Screen
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (settings.autoStartCamera && hasCameraPermission && !settings.cameraVisible) {
                        Surface(
                            onClick = { onSetCameraVisible(true) },
                            shape = RoundedCornerShape(12.dp),
                            color = NeonCyan.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
                            modifier = Modifier.height(48.dp).testTag("show_camera_button"),
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Visibility, contentDescription = "Hiện camera", tint = NeonCyan, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    Surface(
                        onClick = {
                            if (isRunning) return@Surface
                            if (settings.autoStartCamera && hasCameraPermission) {
                                onToggleAutoCamera(false)
                            } else if (!hasCameraPermission) {
                                val perms = buildList {
                                    add(Manifest.permission.CAMERA)
                                    if (settings.recordAudioEnabled) add(Manifest.permission.RECORD_AUDIO)
                                }.toTypedArray()
                                permissionLauncher.launch(perms)
                            } else {
                                onToggleAutoCamera(true)
                                onSetCameraVisible(true)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (settings.autoStartCamera && hasCameraPermission) NeonGreen.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (settings.autoStartCamera && hasCameraPermission) NeonGreen.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier.height(48.dp).testTag("toggle_camera_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = if (settings.autoStartCamera && hasCameraPermission) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                                contentDescription = "Bật/tắt camera trước",
                                tint = if (settings.autoStartCamera && hasCameraPermission) NeonGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp),
                            )
                            Text(
                                text = if (settings.autoStartCamera && hasCameraPermission) "CAM" else "TẮT",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (settings.autoStartCamera && hasCameraPermission) NeonGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Scramble 3x3 Card with Copy + Refresh buttons
            Surface(
                modifier = Modifier.fillMaxWidth().alpha(chromeAlpha).testTag("scramble_card"),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = timerState.scramble,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 20.sp,
                            fontSize = 13.5.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("Scramble 3x3", timerState.scramble))
                            onNotifyMessage("Đã sao chép công thức Scramble 3x3.")
                        },
                        enabled = !isRunning,
                        modifier = Modifier.testTag("copy_scramble_button"),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Sao chép scramble", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = onRefreshScramble,
                        enabled = !isRunning,
                        modifier = Modifier.testTag("refresh_scramble_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Tạo scramble mới", tint = NeonCyan, modifier = Modifier.size(20.dp))
                    }
                }
            }

            // Inline permission hint banner if denied (timer stays fully usable!)
            AnimatedVisibility(visible = settings.autoStartCamera && !hasCameraPermission && !isRunning) {
                Surface(
                    color = RecordAmber.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, RecordAmber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth().clickable {
                        val perms = buildList {
                            add(Manifest.permission.CAMERA)
                            if (settings.recordAudioEnabled) add(Manifest.permission.RECORD_AUDIO)
                        }.toTypedArray()
                        permissionLauncher.launch(perms)
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = RecordAmber, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Nhấn để cấp quyền camera trước (tự lưu video khi phá PB). Bấm giờ vẫn hoạt động bình thường.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Low storage alert
            AnimatedVisibility(visible = lowStorageWarning && settings.autoStartCamera && !isRunning) {
                Surface(
                    color = SignalRed.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SignalRed.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = SignalRed, modifier = Modifier.size(18.dp))
                        Text("Dung lượng trống thấp (<100MB). Đã tạm ngừng quay video.", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    }
                }
            }

            // PB celebration banner
            PbCelebrationBanner(
                celebration = pbCelebration,
                onWatchVideo = onWatchPbVideo,
                onDismiss = onDismissPbCelebration,
            )

            // Center giant interactive Timer Pad + Floating CameraX PiP
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f), Color.Transparent)
                        )
                    )
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            onPadPressDown()
                            waitForUpOrCancellation()
                            onPadRelease()
                        }
                    }
                    .testTag("timer_touch_pad"),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowColor, Color.Transparent),
                            center = center,
                            radius = size.minDimension * 0.62f,
                        ),
                        center = center,
                        radius = size.minDimension * 0.62f,
                    )
                }

                Column(
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (isInspecting) {
                        Surface(
                            color = RecordAmber.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.padding(bottom = 6.dp),
                        ) {
                            Text(
                                text = "KIỂM TRA 15 GIÂY",
                                style = MaterialTheme.typography.labelSmall,
                                color = RecordAmber,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Text(
                        text = displayedText,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = when {
                                isInspecting -> 78.sp
                                displayedText.length >= 8 -> 52.sp
                                else -> 66.sp
                            },
                            letterSpacing = (-2.5).sp,
                        ),
                        color = if (timerState.displayPenalty == PenaltyType.DNF && !isRunning && !isInspecting) SignalRed else timerColor,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.testTag("timer_readout_text"),
                    )

                    Spacer(Modifier.height(10.dp))

                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        shape = CircleShape,
                        border = BorderStroke(
                            1.dp,
                            when (timerState.phase) {
                                TimerPhase.HOLDING -> SignalRed.copy(alpha = 0.55f)
                                TimerPhase.READY -> NeonGreen.copy(alpha = 0.65f)
                                TimerPhase.RUNNING -> NeonCyan.copy(alpha = 0.45f)
                                TimerPhase.INSPECTION -> RecordAmber.copy(alpha = 0.55f)
                                else -> MaterialTheme.colorScheme.outline
                            },
                        ),
                    ) {
                        Text(
                            text = hintText,
                            style = MaterialTheme.typography.labelMedium,
                            color = when (timerState.phase) {
                                TimerPhase.HOLDING -> SignalRed
                                TimerPhase.READY -> NeonGreen
                                TimerPhase.RUNNING -> NeonCyan
                                TimerPhase.INSPECTION -> RecordAmber
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }

                    if (isInspecting) {
                        TextButton(onClick = onCancelInspection, modifier = Modifier.padding(top = 8.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = SignalRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Hủy kiểm tra", color = SignalRed)
                        }
                    }

                    // Compact quick penalty / delete / replay controls for last completed solve
                    AnimatedVisibility(
                        visible = !isRunning && !isInspecting && timerState.phase != TimerPhase.HOLDING &&
                            timerState.phase != TimerPhase.READY && timerState.lastSolve != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        val lastSolve = timerState.lastSolve
                        if (lastSolve != null) {
                            Row(
                                modifier = Modifier.padding(top = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FilterChip(
                                    selected = lastSolve.penaltyEnum == PenaltyType.PLUS_TWO,
                                    onClick = { onSetPenalty(lastSolve, PenaltyType.PLUS_TWO) },
                                    label = { Text("+2") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = RecordGold.copy(alpha = 0.22f),
                                        selectedLabelColor = RecordGold,
                                    ),
                                    modifier = Modifier.testTag("penalty_plus2_chip"),
                                )
                                FilterChip(
                                    selected = lastSolve.penaltyEnum == PenaltyType.DNF,
                                    onClick = { onSetPenalty(lastSolve, PenaltyType.DNF) },
                                    label = { Text("DNF") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = SignalRed.copy(alpha = 0.22f),
                                        selectedLabelColor = SignalRed,
                                    ),
                                    modifier = Modifier.testTag("penalty_dnf_chip"),
                                )
                                if (lastSolve.hasSavedVideo) {
                                    FilterChip(
                                        selected = true,
                                        onClick = { onWatchLastSolveVideo(lastSolve) },
                                        leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text("Video PB") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = RecordGold.copy(alpha = 0.22f),
                                            selectedLabelColor = RecordGold,
                                            selectedLeadingIconColor = RecordGold,
                                        ),
                                    )
                                }
                                IconButton(
                                    onClick = { solvePendingDelete = lastSolve },
                                    modifier = Modifier.testTag("delete_last_solve_button"),
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Xóa kết quả gần nhất", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                // Auto-started floating front camera preview
                if (showCameraOverlay) {
                    FloatingCameraPreview(
                        cameraManager = cameraManager,
                        videoManager = videoManager,
                        cameraStatus = cameraStatus,
                        previewSize = settings.cameraPreviewSize,
                        videoQuality = settings.videoQuality,
                        initialXFraction = settings.cameraOffsetXFraction,
                        initialYFraction = settings.cameraOffsetYFraction,
                        onPositionChanged = onCameraPositionChanged,
                        onCycleSize = onCycleCameraSize,
                        onHidePreview = { onSetCameraVisible(false) },
                        onTurnOffCamera = { onToggleAutoCamera(false) },
                    )
                }
            }

            // Complete 3x3 Metrics Grid on Main Screen (6 key metrics!)
            Column(
                modifier = Modifier.fillMaxWidth().alpha(chromeAlpha),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetricTile(
                        label = "Kỷ lục PB",
                        value = stats.bestMillis?.let { "${TimeFormatter.formatMillis(it)}s" } ?: "--",
                        accentColor = RecordGold,
                        icon = Icons.Rounded.EmojiEvents,
                        sublabel = stats.bestDateMillis?.let { TimeFormatter.formatDate(it) },
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "PB hôm nay",
                        value = stats.todayBestMillis?.let { "${TimeFormatter.formatMillis(it)}s" } ?: "--",
                        accentColor = NeonGreen,
                        icon = Icons.Rounded.Today,
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "Ao5",
                        value = TimeFormatter.formatAverage(stats.currentAo5Millis, stats.currentAo5IsDnf),
                        accentColor = if (stats.currentAo5IsDnf) SignalRed else NeonCyan,
                        icon = Icons.Rounded.TrendingUp,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MetricTile(
                        label = "Ao12",
                        value = TimeFormatter.formatAverage(stats.currentAo12Millis, stats.currentAo12IsDnf),
                        accentColor = if (stats.currentAo12IsDnf) SignalRed else NeonCyan,
                        icon = Icons.Rounded.TrendingUp,
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "Hôm nay",
                        value = "${stats.todayCount}",
                        accentColor = MaterialTheme.colorScheme.onBackground,
                        icon = Icons.Rounded.Timer,
                        modifier = Modifier.weight(1f),
                    )
                    MetricTile(
                        label = "Tổng lượt",
                        value = "${stats.totalSolves}",
                        accentColor = MaterialTheme.colorScheme.onBackground,
                        icon = Icons.Rounded.Speed,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    solvePendingDelete?.let { solve ->
        ConfirmDeleteDialog(
            title = "Xóa lần giải?",
            message = "Xóa kết quả ${TimeFormatter.formatSolve(solve)}s (#${solve.solveNumber})? Thống kê và kỷ lục sẽ được tính lại.",
            onConfirm = {
                onDeleteSolve(solve)
                solvePendingDelete = null
            },
            onDismiss = { solvePendingDelete = null },
        )
    }

    if (showPermissionDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDeniedDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Hướng dẫn cấp quyền Camera") },
            text = {
                Text(
                    "Bạn đã từ chối quyền Camera. Để camera trước tự bật khi mở ứng dụng và tự lưu video khi phá kỷ lục 3x3, hãy vào Cài đặt → Quyền → Camera (và Micro nếu muốn ghi âm). Đồng hồ bấm giờ vẫn hoạt động đầy đủ."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showPermissionDeniedDialog = false
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    runCatching { context.startActivity(intent) }
                }) {
                    Text("Mở Cài đặt", color = NeonCyan)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDeniedDialog = false }) {
                    Text("Để sau", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
        )
    }
}
