package com.example.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.VideoCapture
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.data.VideoQualityOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class CameraUiStatus {
    data object Disabled : CameraUiStatus()
    data object Binding : CameraUiStatus()
    data class Ready(val usingFrontCamera: Boolean) : CameraUiStatus()
    data class Recording(val startedAtNanos: Long, val usingFrontCamera: Boolean) : CameraUiStatus()
    data class Error(val message: String) : CameraUiStatus()
}

/**
 * Dedicated CameraX lifecycle & preview manager.
 * Automatically binds the front camera when permitted and visible,
 * and strictly unbinds whenever the app goes to background or exits.
 * Never starts video recording automatically just by opening the app.
 */
class CameraManager(context: Context) {

    private val appContext = context.applicationContext

    private val _cameraStatus = MutableStateFlow<CameraUiStatus>(CameraUiStatus.Disabled)
    val cameraStatus: StateFlow<CameraUiStatus> = _cameraStatus.asStateFlow()

    private var cameraProvider: ProcessCameraProvider? = null
    var videoCapture: VideoCapture<Recorder>? = null
        private set
    var usingFrontCamera: Boolean = true
        private set
    var boundQuality: VideoQualityOption? = null
        private set

    fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun bindFrontCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        qualityOption: VideoQualityOption,
        onBeforeUnbind: () -> Unit = {},
    ) {
        if (!hasCameraPermission()) {
            _cameraStatus.value = CameraUiStatus.Error("Chưa cấp quyền camera")
            return
        }
        _cameraStatus.value = CameraUiStatus.Binding
        val future = ProcessCameraProvider.getInstance(appContext)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider

                val selector = when {
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> {
                        usingFrontCamera = true
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    }
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> {
                        usingFrontCamera = false
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    else -> {
                        _cameraStatus.value = CameraUiStatus.Error("Thiết bị không có camera khả dụng")
                        return@addListener
                    }
                }

                val preview = Preview.Builder()
                    .build()
                    .also { it.surfaceProvider = previewView.surfaceProvider }

                val targetQuality = when (qualityOption) {
                    VideoQualityOption.HD_720P -> Quality.HD
                    VideoQualityOption.FHD_1080P -> Quality.FHD
                }
                val qualitySelector = QualitySelector.from(
                    targetQuality,
                    FallbackStrategy.higherQualityOrLowerThan(targetQuality),
                )
                val recorder = Recorder.Builder()
                    .setQualitySelector(qualitySelector)
                    .build()
                val capture = VideoCapture.withOutput(recorder)

                onBeforeUnbind()
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)

                videoCapture = capture
                boundQuality = qualityOption
                _cameraStatus.value = CameraUiStatus.Ready(usingFrontCamera)
            } catch (e: Exception) {
                videoCapture = null
                _cameraStatus.value = CameraUiStatus.Error(
                    "Lỗi camera: ${e.localizedMessage ?: "Không thể khởi tạo"}"
                )
            }
        }, ContextCompat.getMainExecutor(appContext))
    }

    fun markRecordingStarted(startedAtNanos: Long) {
        _cameraStatus.value = CameraUiStatus.Recording(startedAtNanos, usingFrontCamera)
    }

    fun markRecordingFinished() {
        if (videoCapture != null) {
            _cameraStatus.value = CameraUiStatus.Ready(usingFrontCamera)
        } else {
            _cameraStatus.value = CameraUiStatus.Disabled
        }
    }

    fun unbind(onBeforeUnbind: () -> Unit = {}) {
        try {
            onBeforeUnbind()
            cameraProvider?.unbindAll()
        } catch (_: Exception) {
            // Safe cleanup
        } finally {
            videoCapture = null
            boundQuality = null
            _cameraStatus.value = CameraUiStatus.Disabled
        }
    }
}
