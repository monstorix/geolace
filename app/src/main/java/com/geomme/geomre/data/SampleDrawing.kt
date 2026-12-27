package com.geomme.geomre.data

import android.content.Context
import com.geomme.geomre.R
import com.geomme.geomre.io.GmmCodec
import com.geomme.geomre.model.DrawingFile

/** The bundled chick tutorial, kept byte-identical to the original 1.0.9 asset. */
object SampleDrawing {
    fun text(context: Context): String =
        context.resources.openRawResource(R.raw.chick_tutorial)
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }

    fun load(context: Context): DrawingFile = GmmCodec.decode(text(context))
}
