package com.nevruz.system.ota

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import java.util.concurrent.TimeUnit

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
        var process: Process? = null
        return try {
            process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
            val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                ShellResult(false, "", "Command timed out.")
            } else {
                val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
                ShellResult(process.exitValue() == 0, output, if (process.exitValue() == 0) "OK" else "Command failed.")
            }
        } catch (error: Exception) {
            ShellResult(false, "", error.message ?: "Shizuku command failed.")
        } finally {
            process?.destroy()
        }
    }
}

data class ShellResult(val success: Boolean, val output: String, val detail: String)
