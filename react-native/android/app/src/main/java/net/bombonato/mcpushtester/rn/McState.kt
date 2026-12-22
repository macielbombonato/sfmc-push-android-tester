package net.bombonato.mcpushtester.rn

import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.salesforce.marketingcloud.MarketingCloudConfig
import com.salesforce.marketingcloud.MarketingCloudSdk
import com.salesforce.marketingcloud.UrlHandler
import com.salesforce.marketingcloud.notifications.NotificationManager
import com.salesforce.marketingcloud.notifications.NotificationCustomizationOptions
import com.salesforce.marketingcloud.notifications.NotificationMessage
import com.salesforce.marketingcloud.sfmcsdk.InitializationStatus
import com.salesforce.marketingcloud.sfmcsdk.SFMCSdk
import com.salesforce.marketingcloud.sfmcsdk.SFMCSdkModuleConfig
import java.util.Random
import java.util.UUID

/** Estado/inicialização do SDK neste processo (Application.onCreate). */
object McState {
    const val TAG = "MCTesterRN"

    @Volatile var sdkConfigured = false
    @Volatile var firebaseReady = false
    @Volatile var initMessage = "não iniciado"
    @Volatile var applied: String = "{}"          // sdk json aplicado neste processo
    @Volatile var appliedFirebase: String = "{}"  // firebase json aplicado neste processo
    @Volatile var lastRegistration = ""
    @Volatile var importedAtBoot = false
    val logs = java.util.concurrent.CopyOnWriteArrayList<String>()

    fun log(tag: String, msg: String) {
        Log.i(TAG, "[$tag] $msg")
        logs.add("${java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())} [$tag] $msg")
        while (logs.size > 300) logs.removeAt(0)
    }

    fun init(app: Application) {
        val store = McSettings(app)
        importedAtBoot = store.importPendingFiles()
        if (importedAtBoot) log("SDK", "Config atualizada a partir de google-services.json / .env (run.sh)")

        val sdk = store.sdkJson()
        val fb = store.firebaseJson()
        applied = sdk.toString()
        appliedFirebase = fb.toString()

        // O FirebaseApp precisa existir ANTES de inicializar o SDK do Marketing Cloud.
        firebaseReady = initFirebase(app, fb)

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
        val moduleConfig = runCatching { buildConfig(app, sdk, fb) }.getOrElse {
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
                    log("SDK", "MobilePush SDK inicializado com sucesso")
                    onSdkReady()
                }
                else -> {
                    initMessage = "FALHA na inicialização — confira App ID / Token / MID / URL"
                    log("SDK", initMessage)
                }
            }
        }
    }

    private fun initFirebase(app: Application, fb: org.json.JSONObject): Boolean {
        if (FirebaseApp.getApps(app).isNotEmpty()) return true
        val projectId = fb.optString("projectId")
        val applicationId = fb.optString("applicationId")
        val apiKey = fb.optString("apiKey")
        val senderId = fb.optString("senderId")
        if (listOf(projectId, applicationId, apiKey, senderId).any { it.isBlank() }) {
            log("FCM", "Firebase não configurado — o push não funcionará até preencher a aba SDK")
            return false
        }
        return runCatching {
            FirebaseApp.initializeApp(
                app,
                FirebaseOptions.Builder().setProjectId(projectId).setApplicationId(applicationId)
                    .setApiKey(apiKey).setGcmSenderId(senderId).build(),
            )
            true
        }.onFailure { log("FCM", "Falha ao inicializar o Firebase: ${it.message}") }.getOrDefault(false)
    }

    private fun buildConfig(app: Application, s: org.json.JSONObject, fb: org.json.JSONObject): SFMCSdkModuleConfig {
        val appId = s.optString("appId").trim()
        runCatching { UUID.fromString(appId) }.getOrElse { throw IllegalArgumentException("App ID deve ser um UUID") }
        return SFMCSdkModuleConfig.build {
            pushModuleConfig = MarketingCloudConfig.builder().apply {
                setApplicationId(appId)
                setAccessToken(s.optString("accessToken").trim())
                setSenderId(fb.optString("senderId").trim())
                setMid(s.optString("mid").trim())
                setMarketingCloudServerUrl(s.optString("serverUrl").trim())
                setInboxEnabled(s.optBoolean("inboxEnabled", true))
                setAnalyticsEnabled(s.optBoolean("analyticsEnabled", true))
                setPiAnalyticsEnabled(s.optBoolean("piAnalyticsEnabled", false))
                setDelayRegistrationUntilContactKeyIsSet(s.optBoolean("delayRegistrationUntilContactKeyIsSet", true))
                setMarkMessageReadOnInboxNotificationOpen(s.optBoolean("markInboxReadOnNotificationOpen", true))
                setUrlHandler(notificationHandler)
                setNotificationCustomizationOptions(
                    NotificationCustomizationOptions.create(R.drawable.ic_notification, notificationHandler, notificationHandler),
                )
            }.build(app)
        }
    }

    private fun onSdkReady() {
        MarketingCloudSdk.requestSdk { mce ->
            mce.registrationManager.registerForRegistrationEvents { reg ->
                lastRegistration = "${java.text.SimpleDateFormat("dd/MM HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())} — deviceId=${reg.deviceId} sdk=${reg.sdkVersion}"
                log("Registro", "Marketing Cloud confirmou o registro: $lastRegistration")
            }
        }
        // Se o token FCM já existia (reinício do app), onNewToken NÃO dispara: repassamos manualmente.
        if (firebaseReady) {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token ->
                    log("FCM", "Token FCM obtido (${token.take(12)}…)")
                    MarketingCloudSdk.requestSdk { it.pushMessageManager.setPushToken(token) }
                }
                .addOnFailureListener { log("FCM", "Falha ao obter token FCM: ${it.message}") }
        }
    }

    private fun flags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

    /** Ao tocar numa notificação / link: abre a URL (se houver) ou o próprio app. */
    private val notificationHandler = object : UrlHandler,
        NotificationManager.NotificationChannelIdProvider,
        NotificationManager.NotificationLaunchIntentProvider {

        override fun getNotificationChannelId(context: Context, notificationMessage: NotificationMessage): String =
            NotificationManager.createDefaultNotificationChannel(context)

        override fun handleUrl(context: Context, url: String, urlSource: String): PendingIntent? = pending(context, url)

        override fun getNotificationPendingIntent(context: Context, notificationMessage: NotificationMessage): PendingIntent =
            pending(context, notificationMessage.url)

        private fun pending(context: Context, url: String?): PendingIntent {
            val intent = if (url.isNullOrBlank()) {
                context.packageManager.getLaunchIntentForPackage(context.packageName)
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
            }
            return PendingIntent.getActivity(context, Random().nextInt(), intent, flags())
        }
    }
}
