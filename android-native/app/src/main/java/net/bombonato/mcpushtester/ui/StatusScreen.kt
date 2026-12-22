package net.bombonato.mcpushtester.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import net.bombonato.mcpushtester.AppState
import net.bombonato.mcpushtester.SdkBridge

private fun mask(value: String): String =
    if (value == "—") value else "••••••••" + value.takeLast(4)

@Composable
fun StatusScreen() {
    val ctx = LocalContext.current
    var items by remember { mutableStateOf<List<SdkBridge.StatusItem>>(emptyList()) }
    var rawJson by remember { mutableStateOf("") }
    var reveal by remember { mutableStateOf(false) }
    var showJson by remember { mutableStateOf(false) }
    var tick by remember { mutableStateOf(0) }

    fun refresh() {
        SdkBridge.collectStatus(ctx) { list, json ->
            items = list
            rawJson = json
        }
    }

    // Atualiza ao abrir, a cada 5 s, e quando chega confirmação de registro.
    LaunchedEffect(tick, AppState.lastRegistration.value) {
        refresh()
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000)
            tick++
        }
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Estado ativo do app", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Valores que o SDK está usando agora. Toque num valor para copiá-lo.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { refresh() }) { Text("Atualizar") }
            OutlinedButton(onClick = {
                val text = items.joinToString("\n") { "${it.group} | ${it.label}: ${it.value}" }
                copyText(ctx, "estado completo", text)
            }) { Text("Copiar tudo") }
        }
        SwitchRow("Mostrar segredos (token, API key)", reveal, { reveal = it })

        items.groupBy { it.group }.forEach { (group, list) ->
            SectionCard(group) {
                list.forEachIndexed { index, item ->
                    if (index > 0) HorizontalDivider()
                    val shown = if (item.secret && !reveal) mask(item.value) else item.value
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable { copyText(ctx, item.label, item.value) },
                    ) {
                        Text(item.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(shown, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        SectionCard("Estado bruto do SDK (getSdkState)") {
            TextButton(onClick = { showJson = !showJson }) { Text(if (showJson) "Ocultar JSON" else "Mostrar JSON") }
            if (showJson) {
                Text(rawJson, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { copyText(ctx, "JSON do SDK", rawJson) }) { Text("Copiar JSON") }
            }
        }
    }
}
