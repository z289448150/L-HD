package com.github.avbox.osc.player.engine

import androidx.media3.common.C
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.analytics.PlayerId
import androidx.media3.exoplayer.source.TrackGroupArray
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest=Config.NONE, application=android.app.Application::class, sdk=[34])
class BudgetLifecycleTest {
    @Test fun prepareStartStopAndReuse() {
        val base = DefaultLoadControl.Builder().setTargetBufferBytes(16777216).build()
        val control: LoadControl = BudgetLoadControl(base,AdaptiveBufferProfile.forDevice(256,false),
            StreamBudget(),DefaultBandwidthMeter.getSingletonInstance(RuntimeEnvironment.getApplication()))
        val id = PlayerId.UNSET
        val timeline = androidx.media3.exoplayer.source.SinglePeriodTimeline(60000000L,true,false,false,null,
            androidx.media3.common.MediaItem.fromUri("https://example.org/test.mp4"))
        val period = androidx.media3.exoplayer.source.MediaSource.MediaPeriodId(timeline.getUidOfPeriod(0))
        repeat(2) {
            assertEquals(base.getBackBufferDurationUs(id), control.getBackBufferDurationUs(id))
            assertEquals(base.retainBackBufferFromKeyframe(id), control.retainBackBufferFromKeyframe(id))
            control.onPrepared(id)
            val allocator = control.getAllocator(id)
            val allocation = allocator.allocate()
            assertTrue(base.getAllocator(id).totalBytesAllocated > 0)
            allocator.release(allocation)
            fun params(buffer: Long) = LoadControl.Parameters(id,timeline,period,0L,buffer,1f,true,false,C.TIME_UNSET,C.TIME_UNSET)
            control.onTracksSelected(params(0),TrackGroupArray.EMPTY,emptyArray())
            assertTrue(control.shouldContinueLoading(params(0)))
            assertFalse(control.shouldStartPlayback(params(0)))
            assertTrue(control.shouldStartPlayback(params(10000000)))
            assertEquals(base.shouldContinuePreloading(id,timeline,period,0),control.shouldContinuePreloading(id,timeline,period,0))
            control.onStopped(id)
        }
        control.onReleased(id)
    }
}
