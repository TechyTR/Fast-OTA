package com.nevruz.system.ota

import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val logStore = LogStore(applicationContext)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF9BCBFF), secondary = Color(0xFFB6C8DC),
                background = Color(0xFF0B1017), surface = Color(0xFF151D27)
            )) { FastOtaHome(logStore) }
        }
    }
}

@Composable
private fun FastOtaHome(logStore: LogStore) {
    val context = LocalContext.current
    ShizukuAccess.initialize(context)
    val scope = rememberCoroutineScope()
    val soundDir = remember { File(context.filesDir, "sounds").apply { mkdirs() } }
    val prefs = remember { context.getSharedPreferences("fast_ota", 0) }
    var checking by remember { mutableStateOf(false) }
    var rootResult by remember { mutableStateOf<RootCheckResult?>(null) }
    var accessMode by remember { mutableStateOf("Automatic") }
    var shizukuStatus by remember { mutableStateOf("Not checked") }
    var shizukuBusy by remember { mutableStateOf(false) }
    var packages by remember { mutableStateOf(emptyList<String>()) }
    var disabledPackages by remember { mutableStateOf(emptySet<String>()) }
    val selectedPackages = remember { mutableStateMapOf<String, Boolean>() }
    var packageBusy by remember { mutableStateOf(false) }
    var packageStatus by remember { mutableStateOf("Scan to load installed system packages.") }
    var lockFile by remember { mutableStateOf(File(soundDir, "Lock.ogg").takeIf { it.exists() }) }
    var unlockFile by remember { mutableStateOf(File(soundDir, "Unlock.ogg").takeIf { it.exists() }) }
    var lockPreviewGain by remember { mutableStateOf(1f) }
    var unlockPreviewGain by remember { mutableStateOf(1f) }
    var soundStatus by remember { mutableStateOf("Import your Lock.ogg and Unlock.ogg files.") }
    var otaStatus by remember { mutableStateOf("No firmware snapshot saved.") }
    val logs = remember { mutableStateListOf<String>().apply { addAll(logStore.readLast(40)) } }

    fun addLog(message: String) {
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val line = "$stamp  $message"
        logs.add(0, line)
        while (logs.size > 80) logs.removeAt(logs.lastIndex)
        logStore.append(line)
    }

    fun runCommand(command: String, onResult: (ShellResult) -> Unit) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { ShellAccess.run(command, accessMode, context) }
            addLog("$command → ${if (result.success) "OK" else "FAILED"}: ${result.output.ifBlank { result.detail }}")
            onResult(result)
        }
    }

    fun scanPackages() {
        packageBusy = true
        packageStatus = "Scanning package manager…"
        runCommand("pm list packages -s") { result ->
            packageBusy = false
            if (!result.success) {
                packageStatus = result.detail
            } else {
                packages = result.output.lineSequence()
                    .mapNotNull { Regex("""package:([A-Za-z0-9_.]+)""").find(it)?.groupValues?.get(1) }
                    .distinct().sorted().toList()
                selectedPackages.clear()
                packageStatus = "${packages.size} system packages found. Select only packages you recognize."
                runCommand("pm list packages -d") { disabled ->
                    if (disabled.success) {
                        disabledPackages = disabled.output.lineSequence()
                            .mapNotNull { Regex("""package:([A-Za-z0-9_.]+)""").find(it)?.groupValues?.get(1) }
                            .toSet()
                    }
                }
            }
        }
    }

    fun changePackages(disable: Boolean) {
        val targets = selectedPackages.filterValues { it }.keys.toList()
        if (targets.isEmpty()) {
            packageStatus = "Select at least one package first."
            return
        }
        packageBusy = true
        scope.launch {
            var success = 0
            for (pkg in targets) {
                val command = if (disable) "pm disable-user --user 0 $pkg" else "pm enable $pkg"
                val result = withContext(Dispatchers.IO) { ShellAccess.run(command, accessMode, context) }
                addLog("$command → ${if (result.success) "OK" else "FAILED"}: ${result.output.ifBlank { result.detail }}")
                if (result.success) success++
            }
            packageBusy = false
            packageStatus = "$success / ${targets.size} package operations completed."
            selectedPackages.clear()
            scanPackages()
        }
    }

    fun importSound(uri: Uri, targetName: String) {
        scope.launch(Dispatchers.IO) {
            val target = File(soundDir, targetName)
            val copied = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } ?: error("Unable to open selected file")
                target
            }.getOrNull()
            withContext(Dispatchers.Main) {
                if (copied != null) {
                    if (targetName == "Lock.ogg") lockFile = copied else unlockFile = copied
                    soundStatus = "$targetName imported and stored privately."
                    addLog("Imported $targetName (${copied.length()} bytes)")
                } else {
                    soundStatus = "Import failed. Select a readable OGG file."
                    addLog("Import failed: $targetName")
                }
            }
        }
    }

    fun preview(file: File?, gain: Float) {
        if (file == null || !file.exists()) {
            soundStatus = "Import this sound first."
            return
        }
        runCatching {
            val player = MediaPlayer()
            player.setDataSource(context, Uri.fromFile(file))
            player.setOnPreparedListener { it.setVolume(gain, gain); it.start() }
            player.setOnCompletionListener { it.release() }
            player.setOnErrorListener { mp, _, _ -> mp.release(); true }
            player.prepareAsync()
            addLog("Preview started: ${file.name} (preview gain $gain)")
        }.onFailure {
            soundStatus = "Preview failed: ${it.message}"
            addLog("Preview failed: ${it.message}")
        }
    }

    val lockPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        it?.let { uri -> importSound(uri, "Lock.ogg") }
    }
    val unlockPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        it?.let { uri -> importSound(uri, "Unlock.ogg") }
    }
    val moduleExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val result = runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { raw ->
                        ZipOutputStream(raw).use { zip ->
                            val prop = "id=fastota-sounds\nname=Fast OTA Sound Overlay\nversion=1.0.0\nversionCode=1\nauthor=TechyTR\ndescription=User-selected lock and unlock sound overlay\n"
                            zip.putNextEntry(ZipEntry("module.prop")); zip.write(prop.toByteArray()); zip.closeEntry()
                            val service = "#!/system/bin/sh\nMODDIR=\$(dirname \"\$0\")\n"
                            zip.putNextEntry(ZipEntry("service.sh")); zip.write(service.toByteArray()); zip.closeEntry()
                            listOf("Lock.ogg" to lockFile, "Unlock.ogg" to unlockFile).forEach { (name, file) ->
                                if (file != null && file.exists()) {
                                    zip.putNextEntry(ZipEntry("system/media/audio/ui/$name"))
                                    file.inputStream().use { it.copyTo(zip) }
                                    zip.closeEntry()
                                }
                            }
                        }
                    } ?: error("Cannot open output document")
                }
                withContext(Dispatchers.Main) {
                    soundStatus = if (result.isSuccess) "Systemless module ZIP exported. Install it from KernelSU or Magisk, then reboot." else "Export failed: ${result.exceptionOrNull()?.message}"
                    addLog(if (result.isSuccess) "Sound overlay ZIP exported" else "Sound overlay export failed")
                }
            }
        }
    }

    fun checkOta() {
        val previous = prefs.getString("fingerprint", null)
        val current = Build.FINGERPRINT
        otaStatus = when {
            previous == null -> "No snapshot yet. Save this firmware fingerprint."
            previous == current -> "Firmware fingerprint unchanged. Saved state matches this build."
            else -> "Firmware changed. Review module compatibility before reinstalling."
        }
        addLog("OTA check: ${otaStatus}")
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { Spacer(Modifier.height(8.dp)) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("FAST OTA", color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    Text("System control", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Text("System tools and update recovery", color = Color(0xFF9AA9BA), fontSize = 14.sp)
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("ACCESS MANAGER", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Selected: $accessMode", color = Color(0xFF9BCBFF), fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Automatic", "Shizuku", "SU").forEach { mode ->
                                Button(onClick = { accessMode = mode; addLog("Access mode set to $mode") },
                                    modifier = Modifier.weight(1f)) { Text(if (mode == "Automatic") "Auto" else mode) }
                            }
                        }
                        Text("Shizuku: $shizukuStatus", color = Color(0xFFB8C4D2), fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                if (ShizukuAccess.isBinderAvailable()) {
                                    ShizukuAccess.requestPermission()
                                    shizukuStatus = "Permission request sent; approve it in Shizuku."
                                    addLog("Shizuku permission request sent")
                                } else {
                                    shizukuStatus = "Install and start Shizuku, then pair it."
                                    addLog("Shizuku service not detected")
                                }
                            }, modifier = Modifier.weight(1f)) { Text("Connect") }
                            Button(onClick = {
                                shizukuBusy = true
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) { ShizukuAccess.run("id") }
                                    shizukuStatus = if (result.success) "Connected • ${result.output}" else result.detail
                                    addLog("Shizuku check: ${result.output.ifBlank { result.detail }}")
                                    shizukuBusy = false
                                }
                            }, enabled = !shizukuBusy, modifier = Modifier.weight(1f)) {
                                Text(if (shizukuBusy) "Checking…" else "Check")
                            }
                        }
                        Text("Shizuku usually runs as shell UID 2000, not root. SU is required for protected system files and privileged module operations.",
                            color = Color(0xFF8FA4B9), fontSize = 11.sp, lineHeight = 15.sp)
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("ROOT CHECKER", color = Color.White, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Text(when {
                                checking -> "CHECKING"
                                rootResult?.granted == true -> "UID 0"
                                rootResult != null -> "NOT GRANTED"
                                else -> "NOT CHECKED"
                            }, color = if (rootResult?.granted == true) Color(0xFF75D6A0) else Color(0xFFFFB86B),
                                fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(rootResult?.detail ?: "Verify that Fast OTA receives real UID 0 privileges.",
                            color = Color(0xFFB8C4D2), fontSize = 13.sp)
                        rootResult?.output?.takeIf { it.isNotBlank() }?.let {
                            Text(it, color = Color(0xFF8FA4B9), fontSize = 11.sp)
                        }
                        Button(onClick = {
                            checking = true
                            scope.launch {
                                val result = RootChecker.check()
                                rootResult = result
                                checking = false
                                addLog(if (result.granted) "Root granted: UID 0" else "Root check failed: ${result.detail}")
                            }
                        }, enabled = !checking, modifier = Modifier.fillMaxWidth()) {
                            Text(if (checking) "Checking…" else "Check root access")
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("DEBLOAT MANAGER", color = Color.White, fontWeight = FontWeight.Bold)
                        Text(packageStatus, color = Color(0xFF9AA9BA), fontSize = 12.sp)
                        Button(onClick = { scanPackages() }, enabled = !packageBusy, modifier = Modifier.fillMaxWidth()) {
                            Text(if (packageBusy) "Working…" else "Scan system packages")
                        }
                        if (packages.isNotEmpty()) {
                            Text("${selectedPackages.count { it.value }} selected / ${packages.size} packages",
                                color = Color(0xFF9BCBFF), fontSize = 12.sp)
                            packages.take(100).forEach { pkg ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = selectedPackages[pkg] == true,
                                        onCheckedChange = { selectedPackages[pkg] = it })
                                    Text(pkg, color = Color(0xFFB8C4D2), fontSize = 11.sp,
                                        modifier = Modifier.weight(1f))
                                    if (pkg in disabledPackages) Text("OFF", color = Color(0xFFFFB86B), fontSize = 10.sp)
                                }
                            }
                            Text("Showing first 100 system packages. Do not disable packages you do not recognize.",
                                color = Color(0xFFFFC078), fontSize = 11.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { changePackages(true) }, enabled = !packageBusy,
                                    modifier = Modifier.weight(1f)) { Text("Disable selected") }
                                Button(onClick = { changePackages(false) }, enabled = !packageBusy,
                                    modifier = Modifier.weight(1f)) { Text("Restore selected") }
                            }
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("SOUND STUDIO", color = Color.White, fontWeight = FontWeight.Bold)
                        Text(soundStatus, color = Color(0xFF9AA9BA), fontSize = 12.sp)
                        Text("Lock.ogg", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(lockFile?.let { "Imported • ${it.length()} bytes" } ?: "Not imported",
                            color = Color(0xFF9AA9BA), fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { lockPicker.launch(arrayOf("audio/ogg", "application/ogg", "audio/*")) },
                                modifier = Modifier.weight(1f)) { Text("Import Lock") }
                            Button(onClick = { preview(lockFile, lockPreviewGain) },
                                modifier = Modifier.weight(1f)) { Text("Preview") }
                        }
                        Text("Preview level: ${(lockPreviewGain * 100).toInt()}%", color = Color(0xFFB8C4D2), fontSize = 11.sp)
                        Slider(value = lockPreviewGain, onValueChange = { lockPreviewGain = it }, valueRange = 0f..1f)
                        Text("Unlock.ogg", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(unlockFile?.let { "Imported • ${it.length()} bytes" } ?: "Not imported",
                            color = Color(0xFF9AA9BA), fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { unlockPicker.launch(arrayOf("audio/ogg", "application/ogg", "audio/*")) },
                                modifier = Modifier.weight(1f)) { Text("Import Unlock") }
                            Button(onClick = { preview(unlockFile, unlockPreviewGain) },
                                modifier = Modifier.weight(1f)) { Text("Preview") }
                        }
                        Text("Preview level: ${(unlockPreviewGain * 100).toInt()}%", color = Color(0xFFB8C4D2), fontSize = 11.sp)
                        Slider(value = unlockPreviewGain, onValueChange = { unlockPreviewGain = it }, valueRange = 0f..1f)
                        Button(onClick = { moduleExporter.launch("Fast-OTA-Sounds.zip") },
                            enabled = lockFile?.exists() == true || unlockFile?.exists() == true,
                            modifier = Modifier.fillMaxWidth()) { Text("Export KernelSU / Magisk ZIP") }
                        Text("Preview sliders affect playback only; the OGG files are not re-encoded. The ZIP overlays selected original files systemlessly. Install it manually in KernelSU or Magisk and reboot.",
                            color = Color(0xFFFFC078), fontSize = 11.sp, lineHeight = 15.sp)
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("OTA RESTORE", color = Color.White, fontWeight = FontWeight.Bold)
                        Text(otaStatus, color = Color(0xFFB8C4D2), fontSize = 12.sp)
                        Button(onClick = { checkOta() }, modifier = Modifier.fillMaxWidth()) {
                            Text("Check firmware change")
                        }
                        Button(onClick = {
                            prefs.edit().putString("fingerprint", Build.FINGERPRINT).apply()
                            otaStatus = "Snapshot saved for this firmware."
                            addLog("Saved firmware fingerprint: ${Build.FINGERPRINT}")
                        }, modifier = Modifier.fillMaxWidth()) { Text("Save current firmware snapshot") }
                        Text("OTA Restore checks the build fingerprint only. It never blindly reapplies a module after an update.",
                            color = Color(0xFF8FA4B9), fontSize = 11.sp)
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("ACTIVITY LOG", color = Color.White, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Text("${logs.size} entries", color = Color(0xFF8FA4B9), fontSize = 11.sp)
                        }
                        if (logs.isEmpty()) Text("No operations yet.", color = Color(0xFF9AA9BA), fontSize = 12.sp)
                        else logs.take(15).forEach { line ->
                            Text(line, color = Color(0xFFB8C4D2), fontSize = 11.sp, lineHeight = 16.sp)
                        }
                    }
                }
            }
            item {
                Text("Fast OTA 1.2.0  •  com.nevruz.system.ota",
                    color = Color(0xFF647386), fontSize = 11.sp, modifier = Modifier.padding(bottom = 18.dp))
            }
        }
    }
}
