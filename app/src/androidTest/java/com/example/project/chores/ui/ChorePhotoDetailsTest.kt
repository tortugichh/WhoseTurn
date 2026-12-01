package com.example.project.chores.ui

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.project.chores.Chore
import com.example.project.ui.theme.ProjectTheme
import java.io.File
import org.junit.Rule
import org.junit.Test

class ChorePhotoDetailsTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun opensAndClosesFullScreenPhoto() {
        val file = File.createTempFile("chore-photo", ".jpg", compose.activity.cacheDir)
        val bitmap = Bitmap.createBitmap(20, 12, Bitmap.Config.ARGB_8888)
        try {
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            showDetails(photoPath = file.path)

            compose.onNodeWithText("Последний исполнитель: Асхат").assertIsDisplayed()
            val thumbnail = compose.onNodeWithContentDescription("Открыть фото на весь экран")
            thumbnail.performScrollTo().assertIsDisplayed().performClick()
            compose.onNodeWithContentDescription("Фото выполнения").assertIsDisplayed()
            compose.onNodeWithContentDescription("Закрыть фото").performClick()

            compose.onNodeWithContentDescription("Фото выполнения").assertDoesNotExist()
            thumbnail.assertIsDisplayed()
        } finally {
            bitmap.recycle()
            file.delete()
        }
    }

    @Test
    fun hidesPhotoWhenChoreHasNoPhoto() {
        showDetails()

        compose.onNodeWithContentDescription("Открыть фото на весь экран").assertDoesNotExist()
        compose.onNodeWithText("Последний исполнитель: Асхат").assertIsDisplayed()
    }

    private fun showDetails(photoPath: String? = null) {
        compose.setContent {
            ProjectTheme {
                ChoreDetailScreen(
                    chore = Chore(
                        id = "trash",
                        title = "Вынести мусор",
                        participants = listOf("Нурмек", "Асхат"),
                        lastCompletedBy = "Асхат",
                        lastPhotoPath = photoPath,
                    ),
                    people = emptyList(),
                    onComplete = {},
                    onCompleteWithPhoto = {},
                    onSkip = {},
                    onEdit = {},
                    onDelete = {},
                )
            }
        }
    }
}
