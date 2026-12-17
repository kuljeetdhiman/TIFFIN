package com.propel.tiffin

import android.os.Bundle
import android.os.Build
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.propel.tiffin.ui.TiffinApp
import com.propel.tiffin.ui.theme.TiffinTheme

class MainActivity : ComponentActivity() {
    private val viewModel: TiffinViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        val isColdLaunch = savedInstanceState == null
        TiffinNotifications.createChannel(this)
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 301)
        }
        setContent {
            TiffinTheme {
                val state by viewModel.uiState.collectAsState()
                LaunchedEffect(Unit) { viewModel.initialize(countAsLaunch = isColdLaunch) }
                TiffinApp(state = state, viewModel = viewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (viewModel.uiState.value.isReady) viewModel.refreshSubscription()
    }
}
