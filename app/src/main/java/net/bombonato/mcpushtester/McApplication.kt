package net.bombonato.mcpushtester

import android.app.Application
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.salesforce.marketingcloud.MCLogListener
import com.salesforce.marketingcloud.MarketingCloudConfig
import com.salesforce.marketingcloud.MarketingCloudSdk
import com.salesforce.marketingcloud.inappmessaging.models.InAppMessage
import com.salesforce.marketingcloud.inappmessagingfeature.InAppMessageCloseAction
import com.salesforce.marketingcloud.inappmessagingfeature.InAppMessageManager
import com.salesforce.marketingcloud.inappmessagingfeature.InAppMessagingFeature
import com.salesforce.marketingcloud.pushfeature.PushFeature
import com.salesforce.marketingcloud.pushfeature.config.PushFeatureConfig
import com.salesforce.marketingcloud.pushfeature.notifications.NotificationCustomizationOptions
import com.salesforce.marketingcloud.sfmcsdk.InitializationStatus
import com.salesforce.marketingcloud.sfmcsdk.SFMCSdk
import com.salesforce.marketingcloud.sfmcsdk.SFMCSdkModuleConfig
import com.salesforce.marketingcloud.sfmcsdk.components.logging.LogLevel
import com.salesforce.marketingcloud.sfmcsdk.components.logging.LogListener
import java.util.Random
import com.salesforce.marketingcloud.pushmodels.NotificationMessage as PushNotificationMessage

class McApplication : Application() {

    companion object {
        /** true quando `SFMCSdk.configure` foi chamado neste processo. */
        @Volatile var sdkConfigured = false

        /** Configuração efetivamente aplicada neste processo (a salva pode ser mais nova). */
        @Volatile var applied: SdkSettings? = null
        @Volatile var appliedFirebase: FirebaseSettings? = null
        @Volatile var firebaseReady = false
        @Volatile var initMessage = "não iniciado"
    }

    override fun onCreate() {
        super.onCreate()

        val store = SettingsStore(this)
        // google-services.json injetado pelo run.sh: atualiza o Firebase antes de qualquer init.
        if (store.importPendingGoogleServices()) AppLog.i("SDK", "Config atualizada a partir de google-services.json / .env (run.sh)")
        val sdk = store.loadSdk()
        val firebase = store.loadFirebase()
        applied = sdk
        appliedFirebase = firebase

        // O FirebaseApp precisa existir ANTES de inicializar o SDK do Marketing Cloud.
        firebaseReady = initFirebase(firebase)

        if (!sdk.isComplete) {
            initMessage = "SDK NÃO configurado (preencha a aba SDK e toque em 'Salvar e aplicar')"
            AppLog.i("SDK", initMessage)
            return
        }

        if (BuildConfig.DEBUG) {
            SFMCSdk.setLogging(LogLevel.DEBUG, LogListener.AndroidLogger())
            MarketingCloudSdk.setLogLevel(MCLogListener.VERBOSE)
            MarketingCloudSdk.setLogListener(MCLogListener.AndroidLogListener())
        }

        // O SDK DEVE ser configurado no Application.onCreate para funcionar quando o app é
        // acordado em segundo plano (push, geofence...).
        // Credenciais inválidas (ex.: App ID que não é UUID) lançam exceção no build(); nunca podemos
        // deixar isso derrubar o app, senão o usuário não consegue abrir a tela para corrigir.
        val moduleConfig = runCatching { buildModuleConfig(sdk) }.getOrElse {
            initMessage = "CONFIG INVÁLIDA: ${it.message}"
            AppLog.e("SDK", initMessage, it)
            return
        }
        sdkConfigured = true
        initMessage = "inicializando..."
        SFMCSdk.configure(this, moduleConfig) { status ->
            when (status.status) {
                InitializationStatus.SUCCESS -> {
                    initMessage = "OK (inicializado)"
                    AppLog.i("SDK", "MobilePush SDK inicializado com sucesso")
                    onSdkReady()
                }
                InitializationStatus.FAILURE -> {
                    initMessage = "FALHA na inicialização — confira App ID / Token / MID / URL"
                    AppLog.e("SDK", initMessage)
                }
            }
        }
    }

    private fun initFirebase(fb: FirebaseSettings): Boolean {
        if (FirebaseApp.getApps(this).isNotEmpty()) return true
        if (!fb.isComplete) {
            AppLog.i("FCM", "Firebase não configurado — o push não funcionará até preencher a aba SDK")
            return false
        }
        return runCatching {
            val options = FirebaseOptions.Builder()
                .setProjectId(fb.projectId)
                .setApplicationId(fb.applicationId)
                .setApiKey(fb.apiKey)
                .setGcmSenderId(fb.senderId)
                .build()
            FirebaseApp.initializeApp(this, options)
            true
        }.onFailure { AppLog.e("FCM", "Falha ao inicializar o Firebase", it) }.getOrDefault(false)
    }

    private fun buildModuleConfig(s: SdkSettings): SFMCSdkModuleConfig = SFMCSdkModuleConfig.build {
        engagementModuleConfig = MarketingCloudConfig.builder().apply {
            setApplicationId(s.appId.trim())
            setAccessToken(s.accessToken.trim())
            setMid(s.mid.trim())
            setMarketingCloudServerUrl(s.serverUrl.trim())
            setInboxEnabled(s.inboxEnabled)
            setAnalyticsEnabled(s.analyticsEnabled)
            setPiAnalyticsEnabled(s.piAnalyticsEnabled)
            setGeofencingEnabled(s.geofencingEnabled)
            setProximityEnabled(s.proximityEnabled)
            setDelayRegistrationUntilContactKeyIsSet(s.delayRegistrationUntilContactKeyIsSet)
            setMarkMessageReadOnInboxNotificationOpen(s.markInboxReadOnNotificationOpen)
        }.build(this@McApplication)

        pushFeatureModuleConfig = PushFeatureConfig.builder().apply {
            setNotificationCustomizationOptions(
                NotificationCustomizationOptions.create(
                    R.drawable.ic_notification,
                    pushNotificationUrlHandler,
                    null, // canal de notificação padrão do SDK
                ),
            )
        }.build()
    }

    /** Chamado quando o SDK terminou de inicializar: listeners, token FCM e in-app. */
    private fun onSdkReady() {
        MarketingCloudSdk.requestSdk { mce ->
            mce.registrationManager.registerForRegistrationEvents { reg ->
                val summary = "deviceId=${reg.deviceId} sdk=${reg.sdkVersion} app=${reg.appVersion}"
                AppLog.i("Registro", "Marketing Cloud confirmou o registro: $summary")
                AppState.lastRegistration.value =
                    "${java.text.SimpleDateFormat("dd/MM HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())} — $summary"
            }
        }

        // Se o token FCM já existia (reinício do app), onNewToken NÃO dispara: repassamos manualmente.
        if (firebaseReady) {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token ->
                    AppLog.i("FCM", "Token FCM obtido (${token.take(12)}…)")
                    PushFeature.requestSdk { it.getPushMessageManager().setPushToken(token) }
                }
                .addOnFailureListener { AppLog.e("FCM", "Falha ao obter token FCM", it) }
        }

        InAppMessagingFeature.requestSdk { feature ->
            feature.getInAppMessageManager().setInAppMessageListener(object : InAppMessageManager.EventListener {
                override fun shouldShowMessage(message: InAppMessage): Boolean {
                    if (AppState.suppressNextInApp.value) {
                        AppState.suppressNextInApp.value = false
                        AppLog.i("In-app", "Mensagem ${message.id} SUPRIMIDA (use 'Exibir por ID' para mostrá-la)")
                        AppState.lastInAppEvent.value = "SUPRIMIDA [${message.id}]"
                        return false
                    }
                    return true
                }

                override fun didShowMessage(message: InAppMessage) {
                    AppLog.i("In-app", "Exibida: ${message.id} (tipo=${message.type}, prioridade=${message.priority})")
                    AppState.lastInAppEvent.value = "EXIBIDA [${message.id}] tipo=${message.type}"
                }

                override fun didCloseMessage(message: InAppMessage, action: InAppMessageCloseAction) {
                    AppLog.i("In-app", "Fechada: ${message.id} (${action.actionType.name})")
                    AppState.lastInAppEvent.value = "FECHADA [${message.id}] ${action.actionType.name}"
                }
            })
        }
    }

    private fun flags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

    /** Ao tocar numa notificação: abre a URL da mensagem (se houver) ou o próprio app. */
    private val pushNotificationUrlHandler = { context: Context, message: PushNotificationMessage ->
        val url = message.url
        val intent = if (url.isNullOrBlank()) {
            context.packageManager.getLaunchIntentForPackage(context.packageName)
        } else {
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
        }
        PendingIntent.getActivity(context, Random().nextInt(), intent, flags())
    }
}
