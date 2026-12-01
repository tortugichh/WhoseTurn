package com.example.project.chores.ui

import android.util.Log
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.project.R
import java.io.File
import kotlinx.coroutines.CancellationException

@Composable
internal fun ChoreCameraScreen(draft: ChorePhotoDraft = viewModel()) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var availableLenses by remember { mutableStateOf<List<Int>>(emptyList()) }
    var lensFacing by rememberSaveable { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var cameraUnavailable by remember { mutableStateOf(false) }
    var capture by remember { mutableStateOf<ImageCapture?>(null) }
    var surfaceRequest by remember { mutableStateOf<SurfaceRequest?>(null) }

    LaunchedEffect(context) {
        try {
            val cameraProvider = ProcessCameraProvider.awaitInstance(context.applicationContext)
            availableLenses = listOf(CameraSelector.LENS_FACING_BACK, CameraSelector.LENS_FACING_FRONT)
                .filter { cameraProvider.hasCamera(selectorFor(it)) }
            val firstLens = availableLenses.firstOrNull()
            if (firstLens == null) {
                cameraUnavailable = true
            } else {
                if (lensFacing !in availableLenses) lensFacing = firstLens
                provider = cameraProvider
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Could not initialize CameraX", error)
            cameraUnavailable = true
        }
    }

    provider?.let { cameraProvider ->
        DisposableEffect(cameraProvider, lifecycleOwner, lensFacing) {
            val preview = Preview.Builder().build()
            val imageCapture = ImageCapture.Builder().build()
            cameraUnavailable = false
            capture = null
            surfaceRequest = null

            try {
                preview.setSurfaceProvider { surfaceRequest = it }
                cameraProvider.bindToLifecycle(lifecycleOwner, selectorFor(lensFacing), preview, imageCapture)
                capture = imageCapture
            } catch (error: Exception) {
                Log.w(TAG, "Could not open the camera", error)
                cameraUnavailable = true
            }

            onDispose {
                preview.setSurfaceProvider(null)
                cameraProvider.unbind(preview, imageCapture)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            val request = surfaceRequest
            when {
                cameraUnavailable -> Text(stringResource(R.string.chore_camera_unavailable))
                request != null -> CameraXViewfinder(request, modifier = Modifier.fillMaxSize())
                else -> CircularProgressIndicator()
            }
        }
        if (draft.captureFailed) {
            Text(stringResource(R.string.chore_camera_capture_error), color = MaterialTheme.colorScheme.error)
        } else if (draft.photo != null) {
            Text(stringResource(R.string.chore_camera_photo_taken))
        }
        if (availableLenses.size > 1) {
            OutlinedButton(
                onClick = { lensFacing = availableLenses.first { it != lensFacing } },
                enabled = !draft.isCapturing,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.chore_camera_switch))
            }
        }
        Button(
            onClick = {
                capture?.let { imageCapture ->
                    view.display?.rotation?.let { imageCapture.targetRotation = it }
                    draft.capture(
                        imageCapture,
                        File(context.filesDir, "photos"),
                        ContextCompat.getMainExecutor(context),
                    )
                }
            },
            enabled = capture != null && surfaceRequest != null && !draft.isCapturing,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.chore_camera_take_photo))
        }
    }
}

private fun selectorFor(lensFacing: Int): CameraSelector =
    CameraSelector.Builder().requireLensFacing(lensFacing).build()

private const val TAG = "ChoreCameraScreen"
