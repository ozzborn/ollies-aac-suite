package com.ozzcorp.aac.kid.kiosk

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.Context

class LockTaskManager(private val context: Context) {
    private val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val admin = KioskDeviceAdminReceiver.getComponentName(context)

    fun isDeviceOwner(): Boolean = dpm.isDeviceOwnerApp(context.packageName)

    fun enableKioskMode(activity: Activity) {
        if (isDeviceOwner()) {
            dpm.setLockTaskPackages(admin, arrayOf(context.packageName))
            dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_NONE)
        }
        activity.startLockTask()
    }

    fun disableKioskMode(activity: Activity) {
        activity.stopLockTask()
    }
}
