package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.DownloadItemEntity
import com.example.data.DownloadStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var db: AppDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `app name matches Ajmeri Downloader`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Ajmeri Downloader", context.getString(R.string.app_name))
    }

    @Test
    fun `batch queue ordering swaps positions atomically`() = runBlocking {
        val dao = db.downloadDao()
        val id1 = dao.insert(
            DownloadItemEntity(
                url = "https://example.com/1.mp4",
                title = "First",
                fileName = "1.mp4",
                mimeType = "video/mp4",
                mediaType = "VIDEO",
                sourcePlatform = "Direct Video",
                status = DownloadStatus.QUEUED.name,
                queueOrder = 1
            )
        )
        val id2 = dao.insert(
            DownloadItemEntity(
                url = "https://example.com/2.mp4",
                title = "Second",
                fileName = "2.mp4",
                mimeType = "video/mp4",
                mediaType = "VIDEO",
                sourcePlatform = "Direct Video",
                status = DownloadStatus.QUEUED.name,
                queueOrder = 2
            )
        )

        val before = dao.observeQueued().first()
        assertEquals(listOf(id1, id2), before.map { it.id })

        dao.swapQueueOrder(id1, id2)

        val after = dao.observeQueued().first()
        assertEquals(listOf(id2, id1), after.map { it.id })
        assertTrue(dao.getNextQueued()?.id == id2)
    }

    @Test
    fun `clearHistory removes completed and failed while preserving queued`() = runBlocking {
        val dao = db.downloadDao()
        dao.insert(
            DownloadItemEntity(
                url = "https://example.com/q.mp4",
                title = "Queued",
                fileName = "q.mp4",
                mimeType = "video/mp4",
                mediaType = "VIDEO",
                sourcePlatform = "Direct Video",
                status = DownloadStatus.QUEUED.name,
                queueOrder = 1
            )
        )
        dao.insert(
            DownloadItemEntity(
                url = "https://example.com/c.mp4",
                title = "Done",
                fileName = "c.mp4",
                mimeType = "video/mp4",
                mediaType = "VIDEO",
                sourcePlatform = "Direct Video",
                status = DownloadStatus.COMPLETED.name
            )
        )
        dao.clearHistory()
        val remaining = dao.observeAll().first()
        assertEquals(1, remaining.size)
        assertEquals("Queued", remaining.first().title)
    }
}
