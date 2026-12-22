package net.bombonato.mcpushtester.rn

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.facebook.react.ReactPackage
import com.facebook.react.bridge.NativeModule
import com.facebook.react.bridge.Promise
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.bridge.ReactContextBaseJavaModule
import com.facebook.react.bridge.ReactMethod
import com.facebook.react.uimanager.ViewManager
import com.google.firebase.messaging.FirebaseMessaging
import com.salesforce.marketingcloud.MarketingCloudSdk
import org.json.JSONArray
import org.json.JSONObject

/**
 * Ponte nativa do app de teste: persistência das configs, estado da inicialização, restart do
 * processo e token FCM. O resto da API do SDK (contato, tags, inbox...) vem do plugin oficial
 * `react-native-marketingcloudsdk`.
 */
class McBridgeModule(private val ctx: ReactApplicationContext) : ReactContextBaseJavaModule(ctx) {
    private val store get() = McSettings(ctx)

    override fun getName() = "McBridge"

    @ReactMethod
    fun getState(promise: Promise) {
        val o = JSONObject()
            .put("sdk", store.sdkJson())
            .put("firebase", store.firebaseJson())
            .put("applied", JSONObject(McState.applied))
            .put("appliedFirebase", JSONObject(McState.appliedFirebase))
            .put("initMessage", McState.initMessage)
            .put("sdkConfigured", McState.sdkConfigured)
            .put("firebaseReady", McState.firebaseReady)
            .put("lastRegistration", McState.lastRegistration)
            .put("importedAtBoot", McState.importedAtBoot)
            .put("packageName", ctx.packageName)
            .put("androidApi", Build.VERSION.SDK_INT)
            .put("sdkVersion", runCatching { MarketingCloudSdk.getSdkVersionName() }.getOrDefault(""))
        promise.resolve(o.toString())
    }

    @ReactMethod fun saveSdk(json: String, promise: Promise) { store.saveSdk(json); promise.resolve(true) }
    @ReactMethod fun saveFirebase(json: String, promise: Promise) { store.saveFirebase(json); promise.resolve(true) }

    @ReactMethod fun getItem(key: String, promise: Promise) = promise.resolve(store.getItem(key))
    @ReactMethod fun setItem(key: String, value: String, promise: Promise) { store.setItem(key, value); promise.resolve(true) }

    @ReactMethod
    fun getLogs(promise: Promise) {
        promise.resolve(JSONArray(McState.logs.toList()).toString())
    }

    /** Interpreta um google-services.json colado/importado. */
    @ReactMethod
    fun parseGoogleServices(text: String, promise: Promise) {
        try {
            promise.resolve(store.parseGoogleServices(text)?.toString())
        } catch (e: Exception) {
            promise.reject("PARSE", e.message, e)
        }
    }

    @ReactMethod
    fun restartApp(promise: Promise) {
        promise.resolve(true)
        RestartActivity.restart(ctx)
    }

    /** Apaga TODOS os dados do app (config, perfil, SDK) — o sistema encerra o processo. */
    @ReactMethod
    fun resetAll(promise: Promise) {
        promise.resolve(true)
        (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).clearApplicationUserData()
    }

    @ReactMethod
    fun getFcmToken(promise: Promise) {
        if (!McState.firebaseReady) return promise.reject("NO_FIREBASE", "Firebase não inicializado")
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { promise.resolve(it) }
            .addOnFailureListener { promise.reject("FCM", it.message, it) }
    }

    /** Busca o token FCM e o entrega ao SDK — isso dispara um registro atualizado no Marketing Cloud. */
    @ReactMethod
    fun syncRegistration(promise: Promise) {
        if (!McState.sdkConfigured) return promise.reject("NO_SDK", "SDK não configurado neste processo")
        if (!McState.firebaseReady) return promise.reject("NO_FIREBASE", "Firebase não inicializado")
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { token ->
                MarketingCloudSdk.requestSdk { it.pushMessageManager.setPushToken(token) }
                McState.log("Registro", "Token FCM entregue ao SDK (${token.take(12)}…) — registro enviado")
                promise.resolve(token)
            }
            .addOnFailureListener { promise.reject("FCM", it.message, it) }
    }

    @ReactMethod
    fun requestNotificationPermission(promise: Promise) {
        if (Build.VERSION.SDK_INT < 33) return promise.resolve("granted")
        val perm = Manifest.permission.POST_NOTIFICATIONS
        if (ContextCompat.checkSelfPermission(ctx, perm) == PackageManager.PERMISSION_GRANTED) {
            return promise.resolve("granted")
        }
        val activity = ctx.currentActivity ?: return promise.reject("NO_ACTIVITY", "Sem Activity")
        ActivityCompat.requestPermissions(activity, arrayOf(perm), 4242)
        promise.resolve("requested")
    }

    @ReactMethod
    fun hasNotificationPermission(promise: Promise) {
        promise.resolve(
            Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
        )
    }
}

class McBridgePackage : ReactPackage {
    override fun createNativeModules(reactContext: ReactApplicationContext): List<NativeModule> =
        listOf(McBridgeModule(reactContext))

    override fun createViewManagers(reactContext: ReactApplicationContext): List<ViewManager<*, *>> = emptyList()
}
