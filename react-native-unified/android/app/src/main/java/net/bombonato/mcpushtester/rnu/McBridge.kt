package net.bombonato.mcpushtester.rnu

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
import org.json.JSONArray
import org.json.JSONObject

/**
 * Ponte nativa do app de teste: persistência das configs, estado da inicialização e restart do
 * processo. O resto da API do SDK (contato, tags, inbox, push...) vem dos pacotes oficiais
 * `@sfmc/react-native-*`.
 */
class McBridgeModule(private val ctx: ReactApplicationContext) : ReactContextBaseJavaModule(ctx) {
    private val store get() = McSettings(ctx)

    override fun getName() = "McBridge"

    @ReactMethod
    fun getState(promise: Promise) {
        val o = JSONObject()
            .put("sdk", store.sdkJson())
            .put("applied", JSONObject(McState.applied))
            .put("initMessage", McState.initMessage)
            .put("sdkConfigured", McState.sdkConfigured)
            .put("firebaseReady", McState.senderId.isNotEmpty())
            .put("senderId", McState.senderId)
            .put("importedAtBoot", McState.importedAtBoot)
            .put("packageName", ctx.packageName)
            .put("platformVersion", "Android API ${Build.VERSION.SDK_INT}")
        promise.resolve(o.toString())
    }

    @ReactMethod fun saveSdk(json: String, promise: Promise) { store.saveSdk(json); promise.resolve(true) }

    @ReactMethod fun getItem(key: String, promise: Promise) = promise.resolve(store.getItem(key))
    @ReactMethod fun setItem(key: String, value: String, promise: Promise) { store.setItem(key, value); promise.resolve(true) }

    @ReactMethod
    fun getLogs(promise: Promise) {
        promise.resolve(JSONArray(McState.logs.toList()).toString())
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
