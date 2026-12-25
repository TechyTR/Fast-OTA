package com.nevruz.system.ota

import android.content.Context
import java.io.File

class LogStore(context: Context) {
    private val file = File(context.filesDir, "fast-ota.log")

    @Synchronized
    fun append(line: String) {
        runCatching {
            file.appendText(line + "\n")
            if (file.length() > 256 * 1024) {
                file.writeText(file.readLines().takeLast(500).joinToString("\n", postfix = "\n"))
            }
        }
    }

    fun readLast(limit: Int = 40): List<String> =
        runCatching { if (file.exists()) file.readLines().takeLast(limit).reversed() else emptyList() }
            .getOrDefault(emptyList())
}
