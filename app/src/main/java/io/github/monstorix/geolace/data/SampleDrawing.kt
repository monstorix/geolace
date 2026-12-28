package io.github.monstorix.geolace.data

import android.content.Context
import io.github.monstorix.geolace.R
import io.github.monstorix.geolace.io.GmmCodec
import io.github.monstorix.geolace.model.DrawingFile

/** The bundled original sample drawing, including its point-defined strokes. */
object SampleDrawing {
    const val TITLE = "Lakeside study"
    const val SUBTITLE = "An original Geolace sample"

    fun text(context: Context): String =
        context.resources.openRawResource(R.raw.sample_meadow)
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }

    fun load(context: Context): DrawingFile = GmmCodec.decode(text(context))
}
