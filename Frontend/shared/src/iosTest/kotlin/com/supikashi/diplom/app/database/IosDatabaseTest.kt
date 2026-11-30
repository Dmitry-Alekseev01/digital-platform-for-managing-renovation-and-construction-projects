package com.supikashi.diplom.app.database

import androidx.room.Room
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.runBlocking
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.Test

@OptIn(ExperimentalForeignApi::class)
class IosDatabaseTest {
    @Test
    fun realDatabasePersistsAcrossDiContainers() = runBlocking {
        val name = NSTemporaryDirectory() + "diagnostics-test-${NSUUID().UUIDString}.db"
        try {
            verifyDatabaseContract { Room.databaseBuilder<AppDatabase>(name = name) }
        } finally {
            listOf(name, "$name-wal", "$name-shm").forEach {
                NSFileManager.defaultManager.removeItemAtPath(it, error = null)
            }
        }
    }
}
