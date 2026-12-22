package net.bombonato.mcpushtester.ui

import android.app.ActivityManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import net.bombonato.mcpushtester.FirebaseSettings
import net.bombonato.mcpushtester.RestartActivity
import net.bombonato.mcpushtester.SdkSettings
import net.bombonato.mcpushtester.SettingsStore

@Composable
fun SdkConfigScreen() {
    val ctx = LocalContext.current
    val store = remember { SettingsStore(ctx) }
    var sdk by remember { mutableStateOf(store.loadSdk()) }
    var fb by remember { mutableStateOf(store.loadFirebase()) }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmWipe by remember { mutableStateOf(false) }

    // Rascunho sempre persistido: o que você digita sobrevive a troca de aba, fechar o app e novos testes.
    LaunchedEffect(sdk, fb) {
        store.saveSdk(sdk)
        store.saveFirebase(fb)
    }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        message = runCatching {
            val text = ctx.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
            val result = store.parseImport(text, sdk, fb)
            result.sdk?.let { sdk = it }
            result.firebase?.let { fb = it }
            result.summary
        }.getOrElse { "Falha ao ler o JSON: ${it.message}" }
    }

    fun validate(): String? = when {
        !sdk.isComplete -> "Preencha App ID, Access Token, MID e Server URL."
        runCatching { java.util.UUID.fromString(sdk.appId.trim()) }.isFailure ->
            "O Application ID deve ser um UUID (ex.: xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx)."
        sdk.accessToken.trim().length != 24 ->
            "O Access Token deve ter exatamente 24 caracteres (tem ${sdk.accessToken.trim().length})."
        !sdk.serverUrl.trim().startsWith("https://") -> "A Server URL deve começar com https://"
        !fb.isComplete -> "Preencha os 4 campos do Firebase (sem eles o push não funciona)."
        else -> null
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Configuração do SDK", style = MaterialTheme.typography.headlineSmall)
        Text(
            "O MobilePush SDK só pode ser inicializado uma vez por processo. Por isso, depois de salvar, " +
                "o app reinicia sozinho para aplicar os valores.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedButton(onClick = { importer.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
            Text("Importar JSON (google-services.json ou config do MC)")
        }

        SectionCard("Marketing Cloud Engagement (MobilePush)") {
            AppTextField(sdk.appId, { sdk = sdk.copy(appId = it) }, "Application ID")
            AppTextField(sdk.accessToken, { sdk = sdk.copy(accessToken = it) }, "Access Token", secret = true)
            AppTextField(sdk.mid, { sdk = sdk.copy(mid = it) }, "MID (Member ID da conta/BU)", keyboardType = KeyboardType.Number)
            AppTextField(
                sdk.serverUrl,
                { sdk = sdk.copy(serverUrl = it) },
                "Server URL (app endpoint)",
                keyboardType = KeyboardType.Uri,
            )
            Text(
                "Exemplo: https://SEU_SUBDOMINIO.device.marketingcloudapis.com/",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionCard("Firebase Cloud Messaging (FCM)") {
            AppTextField(fb.projectId, { fb = fb.copy(projectId = it) }, "Project ID")
            AppTextField(fb.applicationId, { fb = fb.copy(applicationId = it) }, "Application ID (mobilesdk_app_id, 1:...:android:...)")
            AppTextField(fb.apiKey, { fb = fb.copy(apiKey = it) }, "API Key (current_key)", secret = true)
            AppTextField(fb.senderId, { fb = fb.copy(senderId = it) }, "Sender ID (project number)", keyboardType = KeyboardType.Number)
        }

        SectionCard("Recursos do SDK") {
            SwitchRow("Inbox", sdk.inboxEnabled, { sdk = sdk.copy(inboxEnabled = it) })
            SwitchRow("Analytics", sdk.analyticsEnabled, { sdk = sdk.copy(analyticsEnabled = it) })
            SwitchRow("PI Analytics (Personalization)", sdk.piAnalyticsEnabled, { sdk = sdk.copy(piAnalyticsEnabled = it) })
            SwitchRow(
                "Geofence",
                sdk.geofencingEnabled,
                { sdk = sdk.copy(geofencingEnabled = it) },
                hint = "Exige permissão de localização.",
            )
            SwitchRow(
                "Proximity (beacons)",
                sdk.proximityEnabled,
                { sdk = sdk.copy(proximityEnabled = it) },
                hint = "Exige Bluetooth/localização; não funciona no emulador.",
            )
            SwitchRow(
                "Adiar registro até definir a contact key",
                sdk.delayRegistrationUntilContactKeyIsSet,
                { sdk = sdk.copy(delayRegistrationUntilContactKeyIsSet = it) },
                hint = "O dispositivo só se registra depois que você enviar a SubscriberKey.",
            )
            SwitchRow(
                "Marcar inbox como lida ao abrir a notificação",
                sdk.markInboxReadOnNotificationOpen,
                { sdk = sdk.copy(markInboxReadOnNotificationOpen = it) },
            )
        }

        message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

        Button(
            onClick = {
                val err = validate()
                if (err != null) {
                    message = err
                } else {
                    store.saveSdk(sdk)
                    store.saveFirebase(fb)
                    message = "Salvo. Reiniciando o app para aplicar..."
                    RestartActivity.restart(ctx)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Salvar e aplicar (reinicia o app)") }

        OutlinedButton(
            onClick = {
                store.saveSdk(sdk)
                store.saveFirebase(fb)
                message = "Salvo. Será aplicado na próxima abertura do app (ou use 'Salvar e aplicar')."
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Salvar sem reiniciar") }

        TextButton(onClick = { confirmWipe = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Reset total (apaga SDK e todas as configurações)")
        }
    }

    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            title = { Text("Apagar tudo?") },
            text = {
                Text(
                    "Remove todos os dados do app (configurações, registro do SDK, inbox). " +
                        "Ao reabrir, o dispositivo terá um novo Device ID.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmWipe = false
                    val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
                    am.clearApplicationUserData()
                }) { Text("Apagar") }
            },
            dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("Cancelar") } },
        )
    }
}
