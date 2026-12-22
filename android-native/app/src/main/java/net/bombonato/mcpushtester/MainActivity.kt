package net.bombonato.mcpushtester

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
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
                    darkColorScheme(primary = Color(0xFF68B5F5))
                } else {
                    lightColorScheme(primary = Color(0xFF0176D3))
                },
            ) {
                var selected by rememberSaveable { mutableIntStateOf(0) }
                Scaffold(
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
