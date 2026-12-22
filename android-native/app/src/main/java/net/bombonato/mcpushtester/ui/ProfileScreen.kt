package net.bombonato.mcpushtester.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import net.bombonato.mcpushtester.AppState
import net.bombonato.mcpushtester.KeyValue
import net.bombonato.mcpushtester.ProfileSettings
import net.bombonato.mcpushtester.SdkBridge
import net.bombonato.mcpushtester.SettingsStore

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen() {
    val ctx = LocalContext.current
    val store = remember { SettingsStore(ctx) }
    val initial = remember { store.loadProfile() }

    var contactKey by remember { mutableStateOf(initial.contactKey) }
    val standard = remember { mutableStateListOf<KeyValue>().apply { addAll(initial.standard) } }
    val custom = remember { mutableStateListOf<KeyValue>().apply { addAll(initial.custom) } }
    val tags = remember { mutableStateListOf<String>().apply { addAll(initial.tags) } }
    var newTag by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    fun current() = ProfileSettings(contactKey, standard.toList(), custom.toList(), tags.toList())

    // Autosave do perfil a cada alteração (o botão "Salvar" continua existindo, mas não é obrigatório).
    val draft = current()
    LaunchedEffect(draft) { store.saveProfile(draft) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Cliente / contato", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Estes dados são enviados ao Marketing Cloud no registro do dispositivo. Os nomes dos campos " +
                "devem existir como atributos do MobilePush/Contact Builder para aparecerem na plataforma.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SectionCard("Identificação") {
            AppTextField(contactKey, { contactKey = it }, "SubscriberKey (contact key)")
        }

        SectionCard("Campos padrão") {
            standard.forEachIndexed { i, kv ->
                KeyValueRow(kv, { standard[i] = it }, onRemove = null, keyEditable = true)
            }
        }

        SectionCard("Campos customizados") {
            custom.forEachIndexed { i, kv ->
                KeyValueRow(kv, { custom[i] = it }, onRemove = { custom.removeAt(i) })
            }
            OutlinedButton(onClick = { custom.add(KeyValue("", "")) }) { Text("+ Adicionar campo") }
            Text(
                "Dica: valor vazio remove o atributo do contato ao enviar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionCard("Tags") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.forEachIndexed { i, t ->
                    AssistChip(onClick = { tags.removeAt(i) }, label = { Text("$t ✕") })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                AppTextField(newTag, { newTag = it }, "Nova tag", modifier = Modifier.weight(1f))
                OutlinedButton(onClick = {
                    val t = newTag.trim()
                    if (t.isNotEmpty() && t !in tags) tags.add(t)
                    newTag = ""
                }) { Text("Adicionar") }
            }
        }

        result?.let { (ok, msg) ->
            Text(msg, color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        }
        AppState.lastRegistration.value?.let {
            Text("Último registro confirmado: $it", style = MaterialTheme.typography.bodySmall)
        }

        OutlinedButton(
            onClick = {
                store.saveProfile(current())
                result = true to "Salvo localmente."
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Salvar") }

        Button(
            onClick = {
                val p = current()
                store.saveProfile(p)
                SdkBridge.sendRegistration(ctx, p) { ok, msg -> result = ok to msg }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Enviar ao Marketing Cloud (registrar dispositivo)") }
    }
}
