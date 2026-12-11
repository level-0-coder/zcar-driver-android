package com.example.zcar.services

import android.app.Notification
import android.app.Service
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.zcar.R
import com.example.zcar.repository.LocationRepository
import com.example.zcar.repository.UserRepository
import com.example.zcar.utils.Constants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MessagingService : Service() {
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val userRepository = UserRepository.getInstance()
    override fun onCreate() {
        super.onCreate()
        // show a notification first
        val notification = NotificationCompat.Builder(this, Constants.DRIVER_NOTIFICATION_CHANNEL_ID)
            .setContentTitle("Looking for rides")
            .setContentText("Do not close the app currently searching for available rides")
            .setSmallIcon(R.drawable.cart)
            .setOngoing(true)
            .build()
        startForeground(1, notification)


        serviceScope.launch {
            userRepository.startMesssagingFlow()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {

        return START_STICKY
    }

    override fun onBind(p0: Intent?): IBinder? {
        return null
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}