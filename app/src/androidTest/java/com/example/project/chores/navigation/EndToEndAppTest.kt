package com.example.project.chores.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.project.MainActivity
import com.example.project.chores.data.ChoresRepository
import com.example.project.data.AppDatabase
import com.example.project.data.TestHousehold
import com.example.project.people.data.PeopleRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.rules.ExternalResource
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class EndToEndAppTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    @get:Rule(order = 0)
    val database = PersistentChoresDatabase()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun editedChoreAndThemeSurviveAppActivityRestart() {
        compose.onNodeWithText("Вынести мусор").performClick()
        compose.onNodeWithText("Изменить").performScrollTo().performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("Вынести мусор вечером")
        compose.onNodeWithText("Сохранить").performClick()
        compose.onNodeWithContentDescription("Назад").performClick()

        compose.onNodeWithContentDescription("Настройки").performClick()
        compose.onNodeWithText("Тёмная").performClick()
        compose.activityRule.scenario.recreate()

        compose.onNodeWithText("Тёмная").assertIsSelected()
        compose.onNodeWithContentDescription("Назад").performClick()
        compose.onNodeWithText("Вынести мусор вечером").assertIsDisplayed()
        runBlocking {
            val chores = database.database.choreDao().observeAll().first()
            assertEquals("Вынести мусор вечером", chores.first { it.id == "trash" }.title)
            assertEquals(com.example.project.settings.ThemeMode.Dark, (compose.activity.application as TestApplication)
                .settingsRepository.theme.first())
        }
    }
}

class PersistentChoresDatabase : ExternalResource() {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "app-flow-${UUID.randomUUID()}.db"
    lateinit var database: AppDatabase
        private set

    override fun before() {
        database = AppDatabase.create(context, name)
        TestHousehold.seed(database)
        val app = context.applicationContext as TestApplication
        app.choresRepository = ChoresRepository(database)
        app.peopleRepository = PeopleRepository(database)
    }

    override fun after() {
        database.close()
        context.deleteDatabase(name)
    }
}
