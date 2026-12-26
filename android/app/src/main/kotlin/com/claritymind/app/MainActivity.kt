package com.claritymind.app

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.claritymind.app.reminder.NativeStateStore
import com.claritymind.app.reminder.NotificationHelper
import com.claritymind.app.reminder.ReminderScheduler
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    private var channel: MethodChannel? = null
    private var pendingPermissionResult: MethodChannel.Result? = null
    private var dataReceiverRegistered = false

    private val dataChangedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == NotificationHelper.ACTION_DATA_CHANGED) {
                channel?.invokeMethod("dataChanged", null)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationHelper.cancelLegacy(this)
        ReminderScheduler.cancelLegacyAlarm(this)
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        channel = MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL).also { methodChannel ->
            methodChannel.setMethodCallHandler { call, result ->
                try {
                    when (call.method) {
                        "loadInitialState" -> {
                            val state = NativeStateStore.load(this)
                            NotificationHelper.createChannel(this, state.settings.language)
                            result.success(state.toJson().toString())
                        }
                        "loadState" -> {
                            result.success(NativeStateStore.load(this).toJson().toString())
                        }
                        "saveState" -> {
                            val json = call.arguments as? String
                            if (json == null) {
                                result.error("BAD_STATE", "State JSON is required", null)
                            } else {
                                val state = NativeStateStore.writeJson(this, json)
                                NotificationHelper.createChannel(this, state.settings.language)
                                result.success(ReminderScheduler.syncFromState(this, state))
                            }
                        }
                        "syncReminders" -> {
                            val state = NativeStateStore.load(this)
                            NotificationHelper.createChannel(this, state.settings.language)
                            result.success(ReminderScheduler.syncFromState(this, state))
                        }
                        "notificationsEnabled" -> {
                            result.success(NotificationManagerCompat.from(this).areNotificationsEnabled())
                        }
                        "requestNotificationPermission" -> requestNotificationPermission(result)
                        "cancelHabitNotification" -> {
                            val habitId = (call.arguments as? Map<*, *>)?.get("habitId") as? String
                            if (habitId != null) NotificationHelper.cancel(this, habitId)
                            result.success(null)
                        }
                        "openAppSettings" -> {
                            openAppSettings()
                            result.success(null)
                        }
                        "openNotificationSettings" -> {
                            openNotificationSettings()
                            result.success(null)
                        }
                        else -> result.notImplemented()
                    }
                } catch (error: Exception) {
                    result.error("NATIVE_ERROR", error.message, null)
                }
            }
        }
    }

    private fun requestNotificationPermission(result: MethodChannel.Result) {
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            ) {
                result.success(true)
                return
            }
            if (pendingPermissionResult != null) {
                result.success(false)
                return
            }
            pendingPermissionResult = result
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                PERMISSION_REQUEST_CODE,
            )
        } else {
            openNotificationSettings()
            result.success(NotificationManagerCompat.from(this).areNotificationsEnabled())
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST_CODE) {
            val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
            pendingPermissionResult?.success(granted)
            pendingPermissionResult = null
        }
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(intent)
        } catch (_: Exception) {
            // Some firmware hides the app details screen; nothing else we can open.
        }
    }

    private fun openNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(intent)
        } catch (_: Exception) {
            openAppSettings()
        }
    }

    override fun onStart() {
        super.onStart()
        if (!dataReceiverRegistered) {
            ContextCompat.registerReceiver(
                this,
                dataChangedReceiver,
                IntentFilter(NotificationHelper.ACTION_DATA_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            dataReceiverRegistered = true
        }
    }

    override fun onStop() {
        if (dataReceiverRegistered) {
            try {
                unregisterReceiver(dataChangedReceiver)
            } catch (_: IllegalArgumentException) {
                // Receiver was already unregistered by the system.
            }
            dataReceiverRegistered = false
        }
        super.onStop()
    }

    override fun onDestroy() {
        channel?.setMethodCallHandler(null)
        channel = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "com.claritymind.app/native"
        private const val PERMISSION_REQUEST_CODE = 5001
    }
}
