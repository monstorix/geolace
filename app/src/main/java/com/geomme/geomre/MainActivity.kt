package com.geomme.geomre

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.geomme.geomre.data.DrawingRepository
import com.geomme.geomre.ui.GeommeApp
import com.geomme.geomre.ui.GeommeTheme

class MainActivity : ComponentActivity() {
    private var pendingUri by mutableStateOf<Uri?>(null)
    private lateinit var repository: DrawingRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Opt out of system-level force dark so that canvas content (notably
        // the bundled sample and user drawings) keeps its stored colours.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.decorView.setForceDarkAllowed(false)
        }
        repository = DrawingRepository(applicationContext)
        pendingUri = intent?.data
        setContent {
            GeommeTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    GeommeApp(
                        repository = repository,
                        incomingUri = pendingUri,
                        onIncomingConsumed = { pendingUri = null }
                    )
                }
            }
        }
        window.decorView.post { disableForceDark(window.decorView) }
    }

    override fun onResume() {
        super.onResume()
        disableForceDark(window.decorView)
    }

    private fun disableForceDark(view: View) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            view.isForceDarkAllowed = false
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) disableForceDark(view.getChildAt(i))
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingUri = intent.data
    }
}
