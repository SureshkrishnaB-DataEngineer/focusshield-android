package io.github.sureshkrishnab.focusshield.data.local

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class FocusShieldDatabaseDaoTest {

    private lateinit var database: FocusShieldDatabase
    private lateinit var taskDao: TaskDao
    private lateinit var blockedAppDao: BlockedAppDao

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            FocusShieldDatabase::class.java
        )
            .allowMainThreadQueries()
            .build()
        taskDao = database.taskDao()
        blockedAppDao = database.blockedAppDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun taskDao_insertQueryUpdateToggleDeleteAndRestore() = runBlocking {
        val laterId = taskDao.insertTask(
            TaskEntity(
                title = "Review notes",
                startTimeMillis = 2_000_000L,
                durationMinutes = 30,
                leadMinutes = 15,
                isFocusEnabled = true,
                isCompleted = false
            )
        )
        val earlierId = taskDao.insertTask(
            TaskEntity(
                title = "Finish SQL practice",
                startTimeMillis = 1_000_000L,
                durationMinutes = 45,
                leadMinutes = 10,
                isFocusEnabled = true,
                isCompleted = false
            )
        )

        val ordered = taskDao.getAllTasks()
        assertEquals(listOf(earlierId, laterId), ordered.map { it.id })

        val loaded = taskDao.getTaskById(earlierId)!!
        taskDao.updateTask(loaded.copy(title = "Finish SQL joins", durationMinutes = 60))
        val updated = taskDao.getTaskById(earlierId)!!
        assertEquals("Finish SQL joins", updated.title)
        assertEquals(60, updated.durationMinutes)

        taskDao.toggleCompleted(earlierId)
        assertTrue(taskDao.getTaskById(earlierId)!!.isCompleted)

        taskDao.toggleCompleted(earlierId)
        assertFalse(taskDao.getTaskById(earlierId)!!.isCompleted)

        val snapshotBeforeDelete = taskDao.getTaskById(laterId)!!
        taskDao.deleteById(laterId)
        assertNull(taskDao.getTaskById(laterId))

        taskDao.insertTask(snapshotBeforeDelete)
        val observed = taskDao.observeAllTasks().first()
        assertEquals(2, observed.size)
        assertEquals(laterId, observed.last().id)
    }

    @Test
    fun blockedAppDao_upsertCountObserveAndFilterBlockedPackages() = runBlocking {
        assertEquals(0, blockedAppDao.countAll())

        blockedAppDao.upsertAll(
            listOf(
                BlockedAppEntity("com.instagram.android", isBlocked = true),
                BlockedAppEntity("com.google.android.youtube", isBlocked = true),
                BlockedAppEntity("com.whatsapp", isBlocked = false)
            )
        )

        assertEquals(3, blockedAppDao.countAll())
        assertEquals(
            setOf("com.instagram.android", "com.google.android.youtube"),
            blockedAppDao.getBlockedPackageNames().toSet()
        )

        blockedAppDao.upsert(BlockedAppEntity("com.google.android.youtube", isBlocked = false))
        blockedAppDao.upsert(BlockedAppEntity("com.whatsapp", isBlocked = true))

        assertEquals(
            setOf("com.instagram.android", "com.whatsapp"),
            blockedAppDao.getBlockedPackageNames().toSet()
        )
        assertEquals(3, blockedAppDao.observeAll().first().size)
    }
}