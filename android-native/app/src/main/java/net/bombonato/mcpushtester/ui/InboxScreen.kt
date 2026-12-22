package net.bombonato.mcpushtester.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.salesforce.marketingcloud.MarketingCloudSdk
import com.salesforce.marketingcloud.messages.inbox.InboxMessage
import com.salesforce.marketingcloud.messages.inbox.InboxMessageManager
import net.bombonato.mcpushtester.AppLog
import net.bombonato.mcpushtester.SdkBridge
import java.text.DateFormat

@Composable
fun InboxScreen() {
    val ctx = LocalContext.current
    var messages by remember { mutableStateOf<List<InboxMessage>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<InboxMessage?>(null) }

    fun load() {
        if (!SdkBridge.isSdkReady()) {
            status = "SDK não está pronto — configure a aba SDK."
            return
        }
        MarketingCloudSdk.requestSdk { sdk ->
            val list = sdk.inboxMessageManager.messages
            messages = list.sortedByDescending { it.sendDateUtc }
            status = "${list.size} mensagem(ns)"
        }
    }

    DisposableEffect(Unit) {
        var listener: InboxMessageManager.InboxResponseListener? = null
        if (SdkBridge.isSdkReady()) {
            MarketingCloudSdk.requestSdk { sdk ->
                val l = InboxMessageManager.InboxResponseListener { list ->
                    messages = list.sortedByDescending { it.sendDateUtc }
                    status = "${list.size} mensagem(ns)"
                }
                listener = l
                sdk.inboxMessageManager.registerInboxResponseListener(l)
            }
        }
        load()
        onDispose {
            val l = listener
            if (l != null && SdkBridge.isSdkReady()) {
                MarketingCloudSdk.requestSdk { it.inboxMessageManager.unregisterInboxResponseListener(l) }
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Inbox", style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (!SdkBridge.isSdkReady()) {
                    status = "SDK não está pronto."
                } else {
                    MarketingCloudSdk.requestSdk { sdk ->
                        sdk.inboxMessageManager.refreshInbox { ok ->
                            status = if (ok) "Inbox atualizada" else "Falha/limite: o refresh é limitado a 1 por minuto"
                            AppLog.i("Inbox", status)
                            load()
                        }
                    }
                }
            }) { Text("Atualizar do servidor") }
        }
        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (messages.isEmpty()) {
            Text(
                "Sem mensagens. Envie um push do tipo 'Alert + Inbox' pelo Marketing Cloud, " +
                    "depois toque em 'Atualizar do servidor'.",
            )
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(messages, key = { it.id }) { msg ->
                Card(Modifier.fillMaxWidth().clickable { selected = msg }) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            (if (msg.read) "" else "● ") + (msg.title ?: msg.subject ?: "(sem título)"),
                            fontWeight = if (msg.read) FontWeight.Normal else FontWeight.Bold,
                        )
                        msg.subject?.takeIf { it != msg.title }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        msg.alert?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                        msg.sendDateUtc?.let {
                            Text(
                                DateFormat.getDateTimeInstance().format(it),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    selected?.let { msg ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(msg.title ?: msg.subject ?: "Mensagem") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    msg.subject?.let { Text(it) }
                    msg.alert?.let { Text(it) }
                    msg.url?.let { Text("URL: $it", style = MaterialTheme.typography.bodySmall) }
                    val keys = msg.customKeys
                    if (!keys.isNullOrEmpty()) {
                        Text(
                            "Chaves: " + keys.entries.joinToString { "${it.key}=${it.value}" },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Text("ID: ${msg.id}", style = MaterialTheme.typography.labelSmall)
                }
            },
            confirmButton = {
                Row {
                    msg.url?.takeIf { it.isNotBlank() }?.let { url ->
                        TextButton(onClick = {
                            runCatching {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }) { Text("Abrir URL") }
                    }
                    TextButton(onClick = {
                        MarketingCloudSdk.requestSdk { sdk ->
                            sdk.inboxMessageManager.setMessageRead(msg)
                            sdk.analyticsManager.trackInboxOpenEvent(msg)
                        }
                        selected = null
                        load()
                    }) { Text("Marcar lida") }
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        MarketingCloudSdk.requestSdk { it.inboxMessageManager.deleteMessage(msg) }
                        selected = null
                        load()
                    }) { Text("Excluir") }
                    TextButton(onClick = { selected = null }) { Text("Fechar") }
                }
            },
        )
    }
}
