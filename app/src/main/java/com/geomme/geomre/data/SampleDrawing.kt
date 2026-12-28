package com.geomme.geomre.data

import android.content.Context
import com.geomme.geomre.R
import com.geomme.geomre.io.GmmCodec
import com.geomme.geomre.model.DrawingFile

/** The bundled original sample drawing, including its point-defined strokes. */
object SampleDrawing {
    const val TITLE = "Lakeside study"
    const val SUBTITLE = "An original GeommeRE sample"

    fun text(context: Context): String =
        context.resources.openRawResource(R.raw.sample_meadow)
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }

    fun load(context: Context): DrawingFile = GmmCodec.decode(text(context))
}
