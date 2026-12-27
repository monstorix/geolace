package com.geomme.geomre

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingUri = intent.data
    }
}
