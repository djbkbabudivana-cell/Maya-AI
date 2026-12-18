package com.babudivana.maya.device.admin

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MayaDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        _isAdminActive.value = true
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        _isAdminActive.value = false
    }

    companion object {
        private val _isAdminActive = MutableStateFlow(false)
        val isAdminActive: StateFlow<Boolean> = _isAdminActive.asStateFlow()

        fun syncState(active: Boolean) {
            _isAdminActive.value = active
        }
    }
}
