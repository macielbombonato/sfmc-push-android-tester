package net.bombonato.mcpushtester

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import net.bombonato.mcpushtester.ui.InboxScreen
import net.bombonato.mcpushtester.ui.ProfileScreen
import net.bombonato.mcpushtester.ui.SdkConfigScreen
import net.bombonato.mcpushtester.ui.StatusScreen
import net.bombonato.mcpushtester.ui.ToolsScreen

class MainActivity : ComponentActivity() {

    private data class Tab(val title: String, val icon: ImageVector)

    private val tabs = listOf(
        Tab("Estado", Icons.Filled.Info),
        Tab("SDK", Icons.Filled.Settings),
        Tab("Cliente", Icons.Filled.Person),
        Tab("Inbox", Icons.Filled.Email),
        Tab("Recursos", Icons.Filled.Build),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val dark = isSystemInDarkTheme()
            MaterialTheme(
                colorScheme = if (dark) {
                    darkColorScheme(primary = Color(0xFF68B5F5), secondary = Color(0xFFFE9339))
                } else {
                    // Identidade Salesforce (SLDS): azul da marca #0176D3, marinho #032D60, laranja Marketing Cloud #FE9339
                    lightColorScheme(
                        primary = Color(0xFF0176D3),
                        secondary = Color(0xFFFE9339),
                        background = Color(0xFFF3F3F3),
                        surface = Color(0xFFFFFFFF),
                    )
                },
            ) {
                var selected by rememberSaveable { mutableIntStateOf(0) }
                Scaffold(
                    topBar = { BrandHeader() },
                    bottomBar = {
                        NavigationBar {
                            tabs.forEachIndexed { index, tab ->
                                NavigationBarItem(
                                    selected = selected == index,
                                    onClick = { selected = index },
                                    icon = { Icon(tab.icon, contentDescription = tab.title) },
                                    label = { Text(tab.title) },
                                )
                            }
                        }
                    },
                ) { inner ->
                    Box(Modifier.padding(inner)) {
                        when (selected) {
                            0 -> StatusScreen()
                            1 -> SdkConfigScreen()
                            2 -> ProfileScreen()
                            3 -> InboxScreen()
                            else -> ToolsScreen()
                        }
                    }
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun BrandHeader() {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF032D60))
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(R.drawable.brand_cloud),
            contentDescription = "Salesforce Marketing Cloud",
            modifier = Modifier.width(44.dp),
        )
        androidx.compose.foundation.layout.Column(Modifier.padding(start = 12.dp)) {
            Text("Marketing Cloud", color = Color.White, style = MaterialTheme.typography.titleMedium)
            Text("Push Tester · Android nativo", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
        }
    }
}
