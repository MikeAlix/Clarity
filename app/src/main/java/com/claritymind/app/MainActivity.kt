package com.claritymind.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.claritymind.app.reminder.NotificationHelper
import com.claritymind.app.ui.ClarityRoot
import com.claritymind.app.ui.theme.ClarityTheme
import com.claritymind.app.util.localizedContext

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    private val dataChangedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            viewModel.refresh()
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.localizedContext())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationHelper.createChannel(localizedContext())
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            ClarityTheme(themeMode = state.settings.themeMode) {
                ClarityRoot(state = state, viewModel = viewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(
            this,
            dataChangedReceiver,
            IntentFilter(NotificationHelper.ACTION_DATA_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onResume() {
        super.onResume()
        viewModel.refresh()
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(dataChangedReceiver)
    }
}
