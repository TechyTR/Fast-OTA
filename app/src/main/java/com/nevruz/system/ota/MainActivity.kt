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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFF9BCBFF),
                    secondary = Color(0xFFB6C8DC),
                    background = Color(0xFF0B1017),
                    surface = Color(0xFF151D27)
                )
            ) {
                FastOtaHome()
            }
        }
    }
}

@Composable
private fun FastOtaHome() {
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var rootResult by remember { mutableStateOf<RootCheckResult?>(null) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            Text(
                "FAST OTA",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp
            )
            Text(
                "System control",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Root tools and update recovery",
                color = Color(0xFF9AA9BA),
                fontSize = 14.sp
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("ROOT CHECKER", color = Color.White, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = when {
                                checking -> "CHECKING"
                                rootResult?.granted == true -> "UID 0"
                                rootResult != null -> "NOT GRANTED"
                                else -> "NOT CHECKED"
                            },
                            color = when {
                                rootResult?.granted == true -> Color(0xFF75D6A0)
                                rootResult != null && !checking -> Color(0xFFFFB86B)
                                else -> Color(0xFF9AA9BA)
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        rootResult?.detail
                            ?: "Check whether Fast OTA received actual root privileges.",
                        color = Color(0xFFB8C4D2),
                        fontSize = 13.sp
                    )
                    rootResult?.output?.takeIf { it.isNotBlank() }?.let { output ->
                        Text(output, color = Color(0xFF8FA4B9), fontSize = 11.sp)
                    }
                    Button(
                        onClick = {
                            checking = true
                            scope.launch {
                                rootResult = RootChecker.check()
                                checking = false
                            }
                        },
                        enabled = !checking,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (checking) CircularProgressIndicator()
                        else Text("Check root access")
                    }
                }
            }

            FeatureCard(
                "Debloat Manager",
                "Review packages, save a profile and restore selected changes."
            )
            FeatureCard(
                "Sound Studio",
                "Replace Lock / Unlock sounds and adjust each sound independently."
            )
            FeatureCard(
                "OTA Restore",
                "Verify saved customizations after a firmware update."
            )

            Spacer(Modifier.weight(1f))
            Text(
                "Fast OTA 1.0.0  •  com.nevruz.system.ota",
                color = Color(0xFF647386),
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun FeatureCard(title: String, description: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(description, color = Color(0xFF9AA9BA), fontSize = 12.sp)
        }
    }
}
