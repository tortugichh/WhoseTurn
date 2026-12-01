package com.example.project.chores.ui

import android.util.Log
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.io.IOException
import java.util.concurrent.Executor
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class ChorePhotoDraft : ViewModel() {
    var photo by mutableStateOf<File?>(null)
        private set
    var captureFailed by mutableStateOf(false)
        private set
    var saveFailed by mutableStateOf(false)
        private set
    var isSaving by mutableStateOf(false)
        private set
    var saved by mutableStateOf(false)
        private set

    private var pending by mutableStateOf<File?>(null)
    val isCapturing: Boolean get() = pending != null

    fun capture(imageCapture: ImageCapture, directory: File, executor: Executor) {
        if (isCapturing) return
        captureFailed = false
        val file = try {
            directory.mkdirs()
            File.createTempFile("draft-", ".jpg", directory)
        } catch (error: IOException) {
            fail(error)
            return
        }
        pending = file
        imageCapture.takePicture(
            ImageCapture.OutputFileOptions.Builder(file).build(),
            executor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    if (pending != file) {
                        file.delete()
                        return
                    }
                    photo?.delete()
                    photo = file
                    pending = null
                }

                override fun onError(exception: ImageCaptureException) {
                    file.delete()
                    if (pending == file) fail(exception)
                }
            },
        )
    }

    fun retake() {
        if (isSaving) return
        photo?.delete()
        photo = null
        saveFailed = false
    }

    fun confirm(save: suspend (File) -> Boolean) {
        val file = photo ?: return
        if (isSaving) return
        isSaving = true
        saveFailed = false
        viewModelScope.launch {
            // A confirmed write must finish moving the file and updating Room together.
            withContext(NonCancellable) {
                val completed = save(file)
                isSaving = false
                if (completed) {
                    photo = null
                    saved = true
                } else if (photo == null) {
                    file.delete()
                } else {
                    saveFailed = true
                }
            }
        }
    }

    override fun onCleared() {
        pending?.delete()
        pending = null
        if (!isSaving) photo?.delete()
        photo = null
    }

    private fun fail(error: Exception) {
        pending = null
        captureFailed = true
        Log.w("ChorePhotoDraft", "Could not capture a chore photo", error)
    }
}
