package net.bombonato.mcpushtester.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.salesforce.marketingcloud.MarketingCloudSdk
import com.salesforce.marketingcloud.inappmessagingfeature.InAppMessagingFeature
import com.salesforce.marketingcloud.pushfeature.PushFeature
import com.salesforce.marketingcloud.sfmcsdk.SFMCSdk
import com.salesforce.marketingcloud.sfmcsdk.components.events.EventManager
import net.bombonato.mcpushtester.AppLog
import net.bombonato.mcpushtester.AppState
import net.bombonato.mcpushtester.KeyValue
import net.bombonato.mcpushtester.SdkBridge

@Composable
fun ToolsScreen() {
    val ctx = LocalContext.current
    var pushOn by remember { mutableStateOf(false) }
    var analyticsOn by remember { mutableStateOf(false) }
    var piOn by remember { mutableStateOf(false) }
    var geoOn by remember { mutableStateOf(false) }
    var proxOn by remember { mutableStateOf(false) }
    var iamId by remember { mutableStateOf("") }
    var eventName by remember { mutableStateOf("") }
    val eventAttrs = remember { mutableStateOf(listOf(KeyValue("", ""))) }
    var info by remember { mutableStateOf<String?>(null) }

    fun reload() {
        if (!SdkBridge.isSdkReady()) return
        val mce = MarketingCloudSdk.getInstance() ?: return
        runCatching {
            analyticsOn = mce.analyticsManager.areAnalyticsEnabled()
            piOn = mce.analyticsManager.arePiAnalyticsEnabled()
            geoOn = mce.regionMessageManager.isGeofenceMessagingEnabled
            proxOn = mce.regionMessageManager.isProximityMessagingEnabled
        }
        if (PushFeature.isReady()) {
            runCatching { pushOn = PushFeature.getInstance().getPushMessageManager().isPushEnabled() }
        }
    }
    LaunchedEffect(Unit) { reload() }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        info = if (granted) "Permissão de notificações concedida." else "Permissão de notificações NEGADA."
        if (granted && PushFeature.isReady()) {
            PushFeature.requestSdk { it.getPushMessageManager().enablePush() }
            pushOn = true
        }
    }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        info = "Localização: " + r.entries.joinToString { "${it.key.substringAfterLast('.')}=${it.value}" }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Recursos do SDK", style = MaterialTheme.typography.headlineSmall)
        info?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

        SectionCard("Push e permissões") {
            SwitchRow("Push habilitado no SDK", pushOn, { on ->
                pushOn = on
                PushFeature.requestSdk {
                    val pm = it.getPushMessageManager()
                    if (on) pm.enablePush() else pm.disablePush()
                }
            }, enabled = PushFeature.isReady())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Button(onClick = { notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                    Text("Pedir permissão de notificações (Android 13+)")
                }
            }
            OutlinedButton(onClick = {
                locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION))
            }) { Text("Pedir permissão de localização") }
        }

        SectionCard("Analytics e mensagens por região") {
            SwitchRow("Analytics", analyticsOn, { on ->
                analyticsOn = on
                MarketingCloudSdk.requestSdk { sdk ->
                    if (on) sdk.analyticsManager.enableAnalytics() else sdk.analyticsManager.disableAnalytics()
                }
            }, enabled = SdkBridge.isSdkReady())
            SwitchRow("PI Analytics", piOn, { on ->
                piOn = on
                MarketingCloudSdk.requestSdk { sdk ->
                    if (on) sdk.analyticsManager.enablePiAnalytics() else sdk.analyticsManager.disablePiAnalytics()
                }
            }, enabled = SdkBridge.isSdkReady())
            SwitchRow("Geofence", geoOn, { on ->
                geoOn = on
                MarketingCloudSdk.requestSdk { sdk ->
                    if (on) sdk.regionMessageManager.enableGeofenceMessaging() else sdk.regionMessageManager.disableGeofenceMessaging()
                }
            }, enabled = SdkBridge.isSdkReady())
            SwitchRow("Proximity", proxOn, { on ->
                proxOn = on
                MarketingCloudSdk.requestSdk { sdk ->
                    if (on) sdk.regionMessageManager.enableProximityMessaging() else sdk.regionMessageManager.disableProximityMessaging()
                }
            }, enabled = SdkBridge.isSdkReady())
        }

        SectionCard("In-app messages") {
            Text(
                "As mensagens in-app chegam por push silencioso/sincronização e aparecem sozinhas quando o app " +
                    "está aberto. Abaixo você pode forçar a exibição por ID ou suprimir a próxima.",
                style = MaterialTheme.typography.bodySmall,
            )
            SwitchRow(
                "Suprimir a próxima in-app",
                AppState.suppressNextInApp.value,
                { AppState.suppressNextInApp.value = it },
            )
            AppTextField(iamId, { iamId = it }, "ID da in-app message")
            Button(onClick = {
                if (iamId.isBlank()) {
                    info = "Informe o ID."
                } else {
                    InAppMessagingFeature.requestSdk { it.getInAppMessageManager().showMessage(iamId.trim()) }
                    info = "showMessage(${iamId.trim()}) chamado."
                }
            }) { Text("Exibir por ID") }
            AppState.lastInAppEvent.value?.let { Text("Último evento: $it", style = MaterialTheme.typography.bodySmall) }
        }

        SectionCard("Evento customizado") {
            AppTextField(eventName, { eventName = it }, "Nome do evento")
            eventAttrs.value.forEachIndexed { i, kv ->
                KeyValueRow(
                    kv,
                    { n -> eventAttrs.value = eventAttrs.value.toMutableList().also { it[i] = n } },
                    onRemove = if (eventAttrs.value.size > 1) {
                        { eventAttrs.value = eventAttrs.value.toMutableList().also { it.removeAt(i) } }
                    } else {
                        null
                    },
                    keyLabel = "Atributo",
                )
            }
            OutlinedButton(onClick = { eventAttrs.value = eventAttrs.value + KeyValue("", "") }) { Text("+ Atributo") }
            Button(onClick = {
                val name = eventName.trim()
                if (name.isEmpty() || !SdkBridge.isSdkReady()) {
                    info = "Informe o nome do evento e configure o SDK."
                } else {
                    val attrs = eventAttrs.value.filter { it.key.isNotBlank() }.associate { it.key.trim() to it.value }
                    EventManager.customEvent(name, attrs)?.let { SFMCSdk.track(it) }
                    AppLog.i("Evento", "Evento '$name' enviado com ${attrs.size} atributos")
                    info = "Evento '$name' enviado."
                }
            }) { Text("Enviar evento") }
        }

        SectionCard("Log do app") {
            OutlinedButton(onClick = { AppLog.clear() }) { Text("Limpar log") }
            if (AppLog.entries.isEmpty()) Text("(vazio)")
            AppLog.entries.take(100).forEach {
                Text("${it.time} [${it.tag}] ${it.message}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
