package tv.home

import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.extractor.text.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest=Config.NONE, application=android.app.Application::class, sdk=[34])
class AssParserTest {
    @Test fun dialogue() {
        assertNull(AssParser.chunk("Comment: x"))
        assertNull(AssParser.chunk("Dialogue: broken"))
        assertEquals("2,Default,,0,0,0,,{\\k50}A,B",AssParser.chunk("Dialogue: 2,0:00:00.00,0:00:02.00,Default,,0,0,0,,{\\k50}A,B"))
    }
    @Test fun roundTrip() {
        val header="[Script Info]\nPlayResX: 1280\nPlayResY: 720\n[Events]\n"
        val spec="Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text"
        val format=Format.Builder().setSampleMimeType(MimeTypes.TEXT_SSA)
            .setInitializationData(listOf(spec.toByteArray(),header.toByteArray())).build()
        val parser=AssParser().create(format)
        val input="Dialogue: 0,0:00:00.00,0:00:02.00,Default,,0,0,0,,{\\k10}Hello, CatTV\n".toByteArray()
        var count=0
        parser.parse(input,0,input.size,SubtitleParser.OutputOptions.allCues()) { group ->
            val bytes=CueEncoder().encode(group.cues,group.durationUs)
            val cue=CueDecoder().decode(0,bytes,0,bytes.size).cues.single()
            assertEquals("Hello, CatTV",cue.text.toString())
            assertEquals(2000,AssParser.event(cue)?.duration)
            assertTrue(AssParser.event(cue)!!.line.endsWith("{\\k10}Hello, CatTV"))
            count++
        }
        assertEquals(1,count)
    }
}
