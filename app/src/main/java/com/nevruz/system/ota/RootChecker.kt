package com.nevruz.system.ota

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

data class RootCheckResult(
    val granted: Boolean,
    val uid: Int?,
    val output: String,
    val detail: String
)

object RootChecker {
    suspend fun check(): RootCheckResult = withContext(Dispatchers.IO) {
        var process: Process? = null
        try {
            process = ProcessBuilder("su", "-c", "id")
                .redirectErrorStream(true)
                .start()

            if (!process.waitFor(6, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                return@withContext RootCheckResult(
                    false, null, "", "Root yanıt vermedi (zaman aşımı)."
                )
            }

            val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
            val uid = Regex("""uid=(\d+)""").find(output)
                ?.groupValues?.getOrNull(1)?.toIntOrNull()
            val granted = process.exitValue() == 0 && uid == 0

            RootCheckResult(
                granted = granted,
                uid = uid,
                output = output,
                detail = if (granted) "Uygulama UID 0 yetkisi aldı."
                else "Root erişimi verilmedi veya UID 0 değil."
            )
        } catch (error: Exception) {
            RootCheckResult(
                false, null, "", error.message ?: "Root kontrolü başarısız."
            )
        } finally {
            process?.destroy()
        }
    }
}
