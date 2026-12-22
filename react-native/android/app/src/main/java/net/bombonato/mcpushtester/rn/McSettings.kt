package net.bombonato.mcpushtester.rn

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Persistência nativa (SharedPreferences) das configurações. Precisa ser nativa porque o
 * `SFMCSdk.configure` roda no Application.onCreate, antes do JavaScript existir.
 * Os JSONs `sdk` e `firebase` são opacos para o JS (ele define o schema); aqui só lemos os campos
 * de que o init nativo precisa.
 */
class McSettings(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("mc_tester_rn", Context.MODE_PRIVATE)

    fun sdkJson(): JSONObject = read("sdk")
    fun firebaseJson(): JSONObject = read("firebase")
    fun saveSdk(json: String) = prefs.edit().putString("sdk", json).apply()
    fun saveFirebase(json: String) = prefs.edit().putString("firebase", json).apply()
    fun getItem(key: String): String? = prefs.getString("kv_$key", null)
    fun setItem(key: String, value: String) = prefs.edit().putString("kv_$key", value).apply()
    fun clearAll() = prefs.edit().clear().commit()

    private fun read(key: String): JSONObject =
        runCatching { JSONObject(prefs.getString(key, null) ?: "{}") }.getOrDefault(JSONObject())

    /**
     * Importa os arquivos deixados pelo run.sh em `files/` (e os apaga):
     *  - google-services.json → campos do Firebase;
     *  - mc-config.json (gerado do .env) → campos do SDK (só as chaves presentes).
     * Retorna true se algo foi importado.
     */
    fun importPendingFiles(): Boolean {
        var imported = false
        File(appContext.filesDir, "google-services.json").takeIf { it.exists() }?.let { f ->
            try {
                parseGoogleServices(f.readText())?.let { saveFirebase(it.toString()); imported = true }
            } catch (_: Exception) {
            } finally {
                f.delete()
            }
        }
        File(appContext.filesDir, "mc-config.json").takeIf { it.exists() }?.let { f ->
            try {
                val incoming = JSONObject(f.readText())
                val merged = sdkJson()
                for (k in listOf("appId", "accessToken", "mid", "serverUrl")) {
                    if (incoming.has(k)) merged.put(k, incoming.getString(k))
                }
                saveSdk(merged.toString())
                incoming.optJSONObject("profile")?.let { importProfile(it) }
                imported = true
            } catch (_: Exception) {
            } finally {
                f.delete()
            }
        }
        return imported
    }

    /** Bloco `profile` (do .env): contactKey + FirstName/LastName/EmailAddress → perfil (kv "profile"). */
    private fun importProfile(inc: JSONObject) {
        val cur = runCatching { JSONObject(getItem("profile") ?: "{}") }.getOrDefault(JSONObject())
        val std = cur.optJSONArray("standard") ?: JSONArray()
        for (k in listOf("FirstName", "LastName", "EmailAddress")) {
            if (!inc.has(k)) continue
            var found = false
            for (i in 0 until std.length()) {
                val o = std.getJSONObject(i)
                if (o.optString("key") == k) { o.put("value", inc.getString(k)); found = true }
            }
            if (!found) std.put(JSONObject().put("key", k).put("value", inc.getString(k)))
        }
        cur.put("standard", std)
        if (inc.has("contactKey")) cur.put("contactKey", inc.getString("contactKey"))
        if (!cur.has("custom")) cur.put("custom", JSONArray())
        if (!cur.has("tags")) cur.put("tags", JSONArray())
        setItem("profile", cur.toString())
    }

    /** google-services.json → {projectId, applicationId, apiKey, senderId}; null se não for um. */
    fun parseGoogleServices(text: String): JSONObject? {
        val root = JSONObject(text)
        val info = root.optJSONObject("project_info") ?: return null
        val clients = root.optJSONArray("client") ?: JSONArray()
        var chosen: JSONObject? = null
        for (i in 0 until clients.length()) {
            val c = clients.getJSONObject(i)
            val pkg = c.optJSONObject("client_info")?.optJSONObject("android_client_info")
                ?.optString("package_name").orEmpty()
            if (chosen == null || pkg == appContext.packageName) chosen = c
            if (pkg == appContext.packageName) break
        }
        return JSONObject()
            .put("projectId", info.optString("project_id"))
            .put("applicationId", chosen?.optJSONObject("client_info")?.optString("mobilesdk_app_id").orEmpty())
            .put("apiKey", chosen?.optJSONArray("api_key")?.optJSONObject(0)?.optString("current_key").orEmpty())
            .put("senderId", info.optString("project_number"))
    }
}
