package com.github.avbox.osc.player.engine

import android.net.Uri
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import com.github.avbox.osc.util.AppLog

internal class DiagnosticExtractorsFactory : ExtractorsFactory {
    private val delegate = DefaultExtractorsFactory().setSubtitleParserFactory(tv.home.AssParser())
    override fun createExtractors(): Array<Extractor> = wrap(delegate.createExtractors())
    override fun createExtractors(uri: Uri, responseHeaders: Map<String, List<String>>): Array<Extractor> =
        wrap(delegate.createExtractors(uri, responseHeaders))

    private fun wrap(extractors: Array<Extractor>): Array<Extractor> = extractors.map { extractor ->
        object : Extractor by extractor {
            private var inputRef: androidx.media3.extractor.ExtractorInput? = null
            private var wrapping: androidx.media3.extractor.ExtractorInput? = null
            override fun read(input: androidx.media3.extractor.ExtractorInput, seek: androidx.media3.extractor.PositionHolder): Int {
                if (extractor !is androidx.media3.extractor.mkv.MatroskaExtractor) return extractor.read(input, seek)
                if (inputRef !== input) {
                    inputRef = input
                    wrapping = tv.home.FontInput(input, extractor)
                }
                return extractor.read(requireNotNull(wrapping), seek)
            }
            override fun release() {
                inputRef = null
                wrapping = null
                tv.home.Fonts.release(extractor)
                extractor.release()
            }
            override fun init(output: ExtractorOutput) {
                AppLog.i("echo-player-extractor: ${extractor.javaClass.name}")
                extractor.init(output)
            }
        }
    }.toTypedArray()
}
