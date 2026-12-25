package com.nevruz.system.ota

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
                else ShellResult(false, su.output, "No usable backend. Grant SU or Shizuku permission. " + su.detail)
            }
        }
    }

    private fun runSu(command: String, timeoutSeconds: Long): ShellResult =
        try {
            val process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
            ProcessRunner.collect(process, timeoutSeconds)
        } catch (error: Exception) {
            ShellResult(false, "", error.message ?: "SU unavailable.")
        }
}
