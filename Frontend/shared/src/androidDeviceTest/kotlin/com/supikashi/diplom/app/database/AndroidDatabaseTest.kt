package com.supikashi.diplom.app.database

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidDatabaseTest {
    @Test
    fun realDatabasePersistsAcrossDiContainers() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "diagnostics-test-${System.nanoTime()}.db"
        try {
            verifyDatabaseContract { Room.databaseBuilder<AppDatabase>(context, name) }
        } finally {
            context.deleteDatabase(name)
        }
    }
}
