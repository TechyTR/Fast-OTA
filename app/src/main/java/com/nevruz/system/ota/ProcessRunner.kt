package com.nevruz.system.ota

import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

object ProcessRunner {
    fun collect(process: Process, timeoutSeconds: Long): ShellResult {
        val output = ByteArrayOutputStream()
        val reader = Thread {
            runCatching { process.inputStream.use { it.copyTo(output) } }
        }.apply { isDaemon = true; start() }

        return try {
            if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
                process.destroy()
                if (!process.waitFor(500, TimeUnit.MILLISECONDS)) process.destroyForcibly()
                reader.join(500)
                ShellResult(false, output.toString(Charsets.UTF_8.name()).trim(), "Command timed out.")
            } else {
                reader.join(1500)
                val text = output.toString(Charsets.UTF_8.name()).trim()
                val code = process.exitValue()
                ShellResult(code == 0, text, if (code == 0) "OK" else "Command failed (exit $code).")
            }
        } catch (error: Exception) {
            process.destroyForcibly()
            ShellResult(false, output.toString(Charsets.UTF_8.name()).trim(),
                error.message ?: "Process execution failed.")
        }
    }
}
