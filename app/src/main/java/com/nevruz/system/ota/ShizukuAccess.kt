package com.nevruz.system.ota

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku

object ShizukuAccess {
    const val REQUEST_CODE = 4102

    fun isBinderAvailable(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun hasPermission(): Boolean = isBinderAvailable() &&
        runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }
            .getOrDefault(false)

    fun requestPermission() {
        if (isBinderAvailable() && !hasPermission()) {
            Shizuku.requestPermission(REQUEST_CODE)
        }
    }

    fun run(command: String, timeoutSeconds: Long = 10): ShellResult {
        if (!isBinderAvailable()) return ShellResult(false, "", "Shizuku service is not running.")
        if (!hasPermission()) return ShellResult(false, "", "Shizuku permission has not been granted.")
        return try {
            val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
            ProcessRunner.collect(process, timeoutSeconds)
        } catch (error: Exception) {
            ShellResult(false, "", error.message ?: "Shizuku command failed.")
        }
    }
}

data class ShellResult(val success: Boolean, val output: String, val detail: String)
