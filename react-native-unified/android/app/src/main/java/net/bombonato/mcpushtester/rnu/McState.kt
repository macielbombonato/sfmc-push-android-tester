package net.bombonato.mcpushtester.rnu

import android.app.Application
import android.util.Log
import com.salesforce.marketingcloud.MarketingCloudConfig
import com.salesforce.marketingcloud.inappmessagingfeature.config.InAppMessagingFeatureConfig
import com.salesforce.marketingcloud.inboxfeature.config.InboxFeatureConfig
import com.salesforce.marketingcloud.pushfeature.config.PushFeatureConfig
import com.salesforce.marketingcloud.pushfeature.notifications.NotificationCustomizationOptions
import com.salesforce.marketingcloud.sfmcsdk.InitializationStatus
import com.salesforce.marketingcloud.sfmcsdk.SFMCSdk
import com.salesforce.marketingcloud.sfmcsdk.SFMCSdkModuleConfig
import java.util.UUID

/**
 * Estado/inicialização do SDK neste processo (Application.onCreate).
 *
 * No plugin unificado do React Native o SDK NÃO é configurado pelo JavaScript: o init nativo
 * precisa acontecer aqui, antes do JS. Depois, o JS chama `Módulo.requestSdk()` e usa a API.
 * Referência: https://developer.salesforce.com/docs/marketing/mobile-unified-sdk/guide/configure-react-native-android.html
 */
object McState {
    const val TAG = "MCTesterRNU"

    @Volatile var sdkConfigured = false
    @Volatile var initMessage = "não iniciado"
    @Volatile var applied: String = "{}"   // sdk json aplicado neste processo
    @Volatile var importedAtBoot = false
    @Volatile var senderId = ""
    val logs = java.util.concurrent.CopyOnWriteArrayList<String>()

    fun log(tag: String, msg: String) {
        Log.i(TAG, "[$tag] $msg")
        logs.add("${java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())} [$tag] $msg")
        while (logs.size > 300) logs.removeAt(0)
    }

    /** O Sender ID (project_number) vem do google-services.json, via plugin do Google Services. */
    private fun firebaseSenderId(app: Application): String {
        val id = app.resources.getIdentifier("gcm_defaultSenderId", "string", app.packageName)
        return if (id != 0) app.getString(id) else ""
    }

    fun init(app: Application) {
        val store = McSettings(app)
        importedAtBoot = store.importPendingFiles()
        if (importedAtBoot) log("SDK", "Config atualizada a partir do .env (run-android.sh)")

        val sdk = store.sdkJson()
        applied = sdk.toString()
        senderId = firebaseSenderId(app)
        if (senderId.isEmpty()) {
            log("FCM", "google-services.json ausente no build — push (FCM) não funcionará. Coloque-o na raiz do repo e rode o run-android.sh.")
        }

        val appId = sdk.optString("appId").trim()
        val token = sdk.optString("accessToken").trim()
        val server = sdk.optString("serverUrl").trim()
        if (appId.isEmpty() || token.isEmpty() || server.isEmpty()) {
            initMessage = "SDK NÃO configurado (preencha a aba SDK e toque em 'Salvar e aplicar')"
            log("SDK", initMessage)
            return
        }

        // Credenciais inválidas (App ID que não é UUID, token != 24 chars) lançam exceção no build();
        // nunca podemos derrubar o app, senão não dá para abrir a tela e corrigir.
        val moduleConfig = runCatching { buildConfig(app, sdk) }.getOrElse {
            initMessage = "CONFIG INVÁLIDA: ${it.message}"
            log("SDK", initMessage)
            return
        }
        sdkConfigured = true
        initMessage = "inicializando..."
        SFMCSdk.configure(app, moduleConfig) { status ->
            when (status.status) {
                InitializationStatus.SUCCESS -> {
                    initMessage = "OK (inicializado)"
                    log("SDK", "SFMCSdk (Engagement + Push + In-App + Inbox) inicializado com sucesso")
                }
                else -> {
                    initMessage = "FALHA na inicialização — confira App ID / Token / MID / URL"
                    log("SDK", initMessage)
                }
            }
        }
    }

    private fun buildConfig(app: Application, s: org.json.JSONObject): SFMCSdkModuleConfig {
        val appId = s.optString("appId").trim()
        runCatching { UUID.fromString(appId) }.getOrElse { throw IllegalArgumentException("App ID deve ser um UUID") }
        return SFMCSdkModuleConfig.build {
            // Engagement (MobilePush / Marketing Cloud) — credenciais do app no MC.
            engagementModuleConfig = MarketingCloudConfig.builder().apply {
                setApplicationId(appId)
                setAccessToken(s.optString("accessToken").trim())
                setMid(s.optString("mid").trim())
                setMarketingCloudServerUrl(s.optString("serverUrl").trim())
                setAnalyticsEnabled(s.optBoolean("analyticsEnabled", true))
                setPiAnalyticsEnabled(s.optBoolean("piAnalyticsEnabled", false))
                setDelayRegistrationUntilContactKeyIsSet(s.optBoolean("delayRegistrationUntilContactKeyIsSet", true))
            }.build(app)
            // Push — FCM: o Sender ID é o project_number do Firebase.
            pushFeatureModuleConfig = PushFeatureConfig.builder().apply {
                setSenderId(senderId)
                setNotificationCustomizationOptions(NotificationCustomizationOptions.create(R.drawable.ic_notification))
            }.build()
            // In-App Messages (módulo separado).
            inAppMessagingFeatureModuleConfig = InAppMessagingFeatureConfig.builder().build()
            // Inbox (módulo separado no SDK v12).
            inboxFeatureModuleConfig = InboxFeatureConfig.builder().apply {
                setInboxEnabled(s.optBoolean("inboxEnabled", true))
                setMarkMessageReadOnInboxNotificationOpen(s.optBoolean("markInboxReadOnNotificationOpen", true))
            }.build()
        }
    }
}
