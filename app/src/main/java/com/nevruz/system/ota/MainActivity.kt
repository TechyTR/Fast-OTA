package com.nevruz.system.ota

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var rootResult by remember { mutableStateOf<RootCheckResult?>(null) }
    var accessMode by remember { mutableStateOf("Automatic") }
    var shizukuStatus by remember { mutableStateOf("Not checked") }
    var shizukuBusy by remember { mutableStateOf(false) }
    val logs = remember { mutableStateListOf<String>().apply { addAll(logStore.readLast(40)) } }

    fun addLog(message: String) {
        val stamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val line = "$stamp  $message"
        logs.add(0, line)
        while (logs.size > 80) logs.removeAt(logs.lastIndex)
        logStore.append(line)
    }

    fun refreshShizuku() {
        shizukuBusy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { ShizukuAccess.run("id") }
            shizukuStatus = when {
                result.success -> "Connected • ${result.output}"
                !ShizukuAccess.isBinderAvailable() -> "Shizuku service unavailable"
                else -> result.detail
            }
            addLog(if (result.success) "Shizuku shell verified: ${result.output}"
                else "Shizuku check failed: ${result.detail}")
            shizukuBusy = false
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { Spacer(Modifier.height(8.dp)) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("FAST OTA", color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    Text("System control", color = Color.White, fontSize = 30.sp,
                        fontWeight = FontWeight.Bold)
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
                            Button(onClick = { accessMode = "Automatic"; addLog("Access mode set to Automatic") },
                                modifier = Modifier.weight(1f)) { Text("Auto") }
                            Button(onClick = { accessMode = "Shizuku"; addLog("Access mode set to Shizuku") },
                                modifier = Modifier.weight(1f)) { Text("Shizuku") }
                            Button(onClick = { accessMode = "SU"; addLog("Access mode set to SU") },
                                modifier = Modifier.weight(1f)) { Text("SU") }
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
                            Button(onClick = { refreshShizuku() }, enabled = !shizukuBusy,
                                modifier = Modifier.weight(1f)) {
                                Text(if (shizukuBusy) "Checking…" else "Check")
                            }
                        }
                        Text("Shizuku runs with shell-level privileges, not UID 0. System audio replacement and protected systemless overlays require SU. Supported package operations may work through Shizuku.",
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
                            }, color = if (rootResult?.granted == true) Color(0xFF75D6A0)
                                else Color(0xFFFFB86B), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(rootResult?.detail ?: "Verify that Fast OTA receives real UID 0 privileges.",
                            color = Color(0xFFB8C4D2), fontSize = 13.sp)
                        rootResult?.output?.takeIf { it.isNotBlank() }?.let {
                            Text(it, color = Color(0xFF8FA4B9), fontSize = 11.sp)
                        }
                        Button(onClick = {
                            checking = true
                            addLog("Root check requested: executing su -c id")
                            scope.launch {
                                val result = RootChecker.check()
                                rootResult = result
                                checking = false
                                addLog(if (result.granted) "Root granted: UID 0 (${result.output})"
                                    else "Root check failed: ${result.detail} ${result.output}")
                            }
                        }, enabled = !checking, modifier = Modifier.fillMaxWidth()) {
                            Text(if (checking) "Checking…" else "Check root access")
                        }
                    }
                }
            }
            item { FeatureCard("Debloat Manager", "Package inventory, selected debloat actions and restore profiles.") }
            item { FeatureCard("Sound Studio", "Lock / Unlock OGG replacement with independent gain and backups. SU required to apply system files.") }
            item { FeatureCard("OTA Restore", "Verify saved customizations after firmware updates.") }
            item {
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("ACTIVITY LOG", color = Color.White, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Text("${logs.size} entries", color = Color(0xFF8FA4B9), fontSize = 11.sp)
                        }
                        if (logs.isEmpty()) Text("No operations yet. Actions and results will appear here.",
                            color = Color(0xFF9AA9BA), fontSize = 12.sp)
                        else logs.take(12).forEach { line ->
                            Text(line, color = Color(0xFFB8C4D2), fontSize = 11.sp, lineHeight = 16.sp)
                        }
                    }
                }
            }
            item {
                Text("Fast OTA 1.1.0  •  com.nevruz.system.ota", color = Color(0xFF647386),
                    fontSize = 11.sp, modifier = Modifier.padding(bottom = 18.dp))
            }
        }
    }
}

@Composable
private fun FeatureCard(title: String, description: String) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(description, color = Color(0xFF9AA9BA), fontSize = 12.sp)
        }
    }
}
