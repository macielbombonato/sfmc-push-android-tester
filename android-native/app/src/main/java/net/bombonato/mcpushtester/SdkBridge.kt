package net.bombonato.mcpushtester

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.salesforce.marketingcloud.MarketingCloudSdk
import com.salesforce.marketingcloud.pushfeature.PushFeature
import com.salesforce.marketingcloud.sfmcsdk.SFMCSdk
import com.salesforce.marketingcloud.sfmcsdk.components.identity.Identity

/** Camada fina entre a UI e o SDK: leitura de estado e envio do registro. */
object SdkBridge {

    data class StatusItem(
        val group: String,
        val label: String,
        val value: String,
        val secret: Boolean = false,
    )

    fun isSdkReady(): Boolean =
        McApplication.sdkConfigured && runCatching { MarketingCloudSdk.isReady() }.getOrDefault(false)

    // ------------------------------------------------------------------ estado

    fun collectStatus(ctx: Context, callback: (List<StatusItem>, String) -> Unit) {
        if (!isSdkReady()) {
            callback(buildItems(ctx, null), "{}")
            return
        }
        SFMCSdk.requestSdk { sdk ->
            val json = runCatching { sdk.getSdkState().toString(2) }.getOrElse { "erro: ${it.message}" }
            callback(buildItems(ctx, sdk.identity), json)
        }
    }

    private fun <T> safe(block: () -> T?): T? = runCatching(block).getOrNull()

    private fun buildItems(ctx: Context, identity: Identity?): List<StatusItem> {
        val out = mutableListOf<StatusItem>()
        fun add(group: String, label: String, value: Any?, secret: Boolean = false) {
            val text = value?.toString()?.takeIf { it.isNotBlank() } ?: "—"
            out += StatusItem(group, label, text, secret)
        }

        val applied = McApplication.applied
        val saved = SettingsStore(ctx).loadSdk()
        val savedFb = SettingsStore(ctx).loadFirebase()
        val ready = isSdkReady()

        // SDK
        add("SDK", "Versão do MobilePush SDK", safe { MarketingCloudSdk.getSdkVersionName() })
        add("SDK", "Inicialização", McApplication.initMessage)
        add("SDK", "Pronto (isReady)", ready)
        val pending = applied != saved || McApplication.appliedFirebase != savedFb
        add(
            "SDK",
            "Config salva = config aplicada?",
            if (pending) "NÃO — há alterações salvas que exigem 'Salvar e aplicar' (reinício)" else "sim",
        )

        // Conta
        add("Conta Marketing Cloud (aplicada)", "App ID", applied?.appId)
        add("Conta Marketing Cloud (aplicada)", "Access Token", applied?.accessToken, secret = true)
        add("Conta Marketing Cloud (aplicada)", "MID", applied?.mid)
        add("Conta Marketing Cloud (aplicada)", "Server URL (app endpoint)", applied?.serverUrl)

        // Firebase
        val fb = McApplication.appliedFirebase
        add("Firebase / FCM", "FirebaseApp inicializado", McApplication.firebaseReady)
        add("Firebase / FCM", "Project ID", fb?.projectId)
        add("Firebase / FCM", "Application ID (mobilesdk_app_id)", fb?.applicationId)
        add("Firebase / FCM", "API Key", fb?.apiKey, secret = true)
        add("Firebase / FCM", "Sender ID (project number)", fb?.senderId)

        if (ready) {
            val mce = MarketingCloudSdk.getInstance()!!
            val reg = mce.registrationManager

            add("Dispositivo e registro", "Device ID", safe { reg.deviceId })
            add("Dispositivo e registro", "Contact key (registro)", safe { reg.contactKey })
            add("Dispositivo e registro", "System token (token FCM no registro)", safe { reg.systemToken }, secret = true)
            add("Dispositivo e registro", "Push habilitado (registro)", safe { reg.isPushEnabled })
            add(
                "Dispositivo e registro",
                "Atributos (registro)",
                safe { reg.attributes.entries.sortedBy { it.key }.joinToString("\n") { "${it.key} = ${it.value}" } },
            )
            add("Dispositivo e registro", "Tags (registro)", safe { reg.tags.sorted().joinToString(", ") })
            add("Dispositivo e registro", "Último registro confirmado", AppState.lastRegistration.value)

            add("Identidade (SFMCSdk)", "profileId (contact key / SubscriberKey)", safe { identity?.profileId })
            add(
                "Identidade (SFMCSdk)",
                "Atributos",
                safe { identity?.attributes?.entries?.sortedBy { it.key }?.joinToString("\n") { "${it.key} = ${it.value}" } },
            )

            if (safe { PushFeature.isReady() } == true) {
                val pm = PushFeature.getInstance().getPushMessageManager()
                add("Push", "Push token (SDK)", safe { pm.getPushToken() }, secret = true)
                add("Push", "Push habilitado (SDK)", safe { pm.isPushEnabled() })
                add("Push", "Estado do push", safe { pm.getPushEnabledState() })
            }

            add("Recursos do SDK", "Inbox habilitada", safe { mce.inboxMessageManager.isInboxEnabled })
            add("Recursos do SDK", "Mensagens na inbox", safe { mce.inboxMessageManager.messages.size })
            add("Recursos do SDK", "Analytics", safe { mce.analyticsManager.areAnalyticsEnabled() })
            add("Recursos do SDK", "PI Analytics", safe { mce.analyticsManager.arePiAnalyticsEnabled() })
            add("Recursos do SDK", "Geofence", safe { mce.regionMessageManager.isGeofenceMessagingEnabled })
            add("Recursos do SDK", "Proximity (beacons)", safe { mce.regionMessageManager.isProximityMessagingEnabled })
        }

        // Permissões
        add("Permissões do Android", "Notificações habilitadas", NotificationManagerCompat.from(ctx).areNotificationsEnabled())
        add("Permissões do Android", "Localização (precisa)", granted(ctx, Manifest.permission.ACCESS_FINE_LOCATION))
        add("Permissões do Android", "Localização em segundo plano", granted(ctx, Manifest.permission.ACCESS_BACKGROUND_LOCATION))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add("Permissões do Android", "Bluetooth scan", granted(ctx, Manifest.permission.BLUETOOTH_SCAN))
        }

        // Aparelho / app
        val versionName = safe { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }
        add("Aparelho e app", "Aparelho", "${Build.MANUFACTURER} ${Build.MODEL}")
        add("Aparelho e app", "Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        add("Aparelho e app", "Pacote / versão", "${ctx.packageName} $versionName")

        return out
    }

    private fun granted(ctx: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(ctx, permission) == PackageManager.PERMISSION_GRANTED

    // ----------------------------------------------------------------- registro

    /**
     * Envia o perfil ao Marketing Cloud: contact key, atributos e tags são gravados no SDK e o
     * registro do dispositivo é disparado. O SDK agrupa e envia o registro em segundo plano
     * (normalmente em até ~1 minuto); a confirmação aparece em Estado → "Último registro confirmado".
     */
    fun sendRegistration(ctx: Context, profile: ProfileSettings, onResult: (Boolean, String) -> Unit) {
        if (!isSdkReady()) {
            onResult(false, "SDK não está pronto. Configure a aba SDK, toque em 'Salvar e aplicar' e confira a aba Estado.")
            return
        }
        val store = SettingsStore(ctx)
        val attrs = (profile.standard + profile.custom)
            .map { KeyValue(it.key.trim(), it.value.trim()) }
            .filter { it.key.isNotEmpty() }
        val sentBefore = store.loadSentTags()
        val tagsNow = profile.tags.map { it.trim() }.filter { it.isNotEmpty() }.toSet()

        SFMCSdk.requestSdk { sdk ->
            try {
                sdk.identity.edit {
                    if (profile.contactKey.isNotBlank()) profileId = profile.contactKey.trim()
                    // Atributos com valor vazio são removidos do contato.
                    attrs.filter { it.value.isEmpty() }.forEach { attributes.clear(it.key) }
                    attributes.putAll(attrs.filter { it.value.isNotEmpty() }.associate { it.key to it.value })
                }

                val mce = MarketingCloudSdk.getInstance()!!
                mce.registrationManager.edit().apply {
                    (sentBefore - tagsNow).forEach { removeTag(it) }
                    (tagsNow - sentBefore).forEach { addTag(it) }
                }.commit()
                store.saveSentTags(tagsNow)

                // Reenvia o token FCM: garante que o registro leve o token atual.
                if (McApplication.firebaseReady) {
                    FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                        PushFeature.requestSdk { it.getPushMessageManager().setPushToken(token) }
                    }
                }
                AppLog.i(
                    "Registro",
                    "Enviado ao SDK: contactKey='${profile.contactKey}', ${attrs.size} atributos, ${tagsNow.size} tags",
                )
                onResult(
                    true,
                    "Dados entregues ao SDK. O registro é enviado ao Marketing Cloud em segundo plano " +
                        "(até ~1 min). Acompanhe em Estado → 'Último registro confirmado'.",
                )
            } catch (t: Throwable) {
                AppLog.e("Registro", "Falha ao enviar", t)
                onResult(false, "Falha: ${t.message}")
            }
        }
    }
}
