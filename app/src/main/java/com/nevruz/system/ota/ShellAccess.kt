package com.nevruz.system.ota

import java.util.concurrent.TimeUnit

object ShellAccess {
    fun run(command: String, mode: String, timeoutSeconds: Long = 15): ShellResult {
        if (!command.matches(Regex("[A-Za-z0-9_./ ;=*'-]+"))) {
            return ShellResult(false, "", "Command contains unsupported characters.")
        }
        return when (mode) {
            "Shizuku" -> ShizukuAccess.run(command, timeoutSeconds)
            "SU" -> runSu(command, timeoutSeconds)
            else -> {
                val su = runSu(command, timeoutSeconds)
                if (su.success || su.detail.contains("timed out", true)) su
                else if (ShizukuAccess.hasPermission()) ShizukuAccess.run(command, timeoutSeconds)
                else ShellResult(false, "", "No usable backend. Grant SU or Shizuku permission.")
            }
        }
    }

    private fun runSu(command: String, timeoutSeconds: Long): ShellResult {
        var process: Process? = null
        return try {
            process = ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader()
            if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                ShellResult(false, "", "Command timed out.")
            } else {
                val text = output.readText().trim()
                ShellResult(process.exitValue() == 0, text,
                    if (process.exitValue() == 0) "OK" else "Command failed (exit ${process.exitValue()}).")
            }
        } catch (e: Exception) {
            ShellResult(false, "", e.message ?: "SU unavailable.")
        } finally {
            process?.destroy()
        }
    }
}
