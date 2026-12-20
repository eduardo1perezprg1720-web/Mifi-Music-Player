package com.example.mifi

import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class MediaStoreAudioObserverTest {

    @Test
    fun mediaStoreChangeInvokesRefreshCallback() {
        val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
        val callbackCount = AtomicInteger()
        val callbackReceived = CountDownLatch(1)
        val observer = MediaStoreAudioObserver(resolver) {
            callbackCount.incrementAndGet()
            callbackReceived.countDown()
        }

        observer.register()
        try {
            resolver.notifyChange(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, null)
            assertTrue(callbackReceived.await(5, TimeUnit.SECONDS))
            assertEquals(1, callbackCount.get())
        } finally {
            observer.close()
        }
    }

    @Test
    fun closeStopsObservingMediaStoreChanges() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val resolver = instrumentation.targetContext.contentResolver
        val callbackCount = AtomicInteger()
        val observer = MediaStoreAudioObserver(resolver) {
            callbackCount.incrementAndGet()
        }

        observer.register()
        observer.close()
        instrumentation.runOnMainSync {
            resolver.notifyChange(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, null)
        }
        instrumentation.waitForIdleSync()

        assertEquals(0, callbackCount.get())
    }
}
