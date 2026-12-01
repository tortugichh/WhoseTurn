package com.example.project.chores

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.project.chores.data.ChoresRepository
import com.example.project.data.AppDatabase
import com.example.project.data.TestHousehold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChoresViewModelTest {
    private lateinit var database: AppDatabase
    private lateinit var repository: ChoresRepository

    @Before
    fun openDatabase() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(TestHousehold)
            .build()
        repository = ChoresRepository(database)
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun doubleTapOnDonePassesTheTurnOnce() = runBlocking {
        val viewModel = withContext(Dispatchers.Main) {
            ChoresViewModel(repository).also { viewModel ->
                viewModel.complete("trash")
                viewModel.complete("trash")
            }
        }

        val event = withTimeout(5_000) { viewModel.events.first() }

        assertEquals(ChoresEvent.Completed("Данияр"), event)
        assertEquals("Данияр", repository.chores.first().single { it.id == "trash" }.currentParticipant)
    }
}
