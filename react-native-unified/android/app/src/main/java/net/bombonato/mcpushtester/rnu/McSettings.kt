package net.bombonato.mcpushtester.rnu

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Persistência nativa (SharedPreferences) das configurações. Precisa ser nativa porque o
 * `SFMCSdk.configure` roda no Application.onCreate, antes do JavaScript existir.
 * O JSON `sdk` é opaco para o JS (ele define o schema); aqui só lemos os campos de que o init
 * nativo precisa.
 */
class McSettings(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("mc_tester_rnu", Context.MODE_PRIVATE)

    fun sdkJson(): JSONObject = read("sdk")
    fun saveSdk(json: String) = prefs.edit().putString("sdk", json).apply()
    fun getItem(key: String): String? = prefs.getString("kv_$key", null)
    fun setItem(key: String, value: String) = prefs.edit().putString("kv_$key", value).apply()
    fun clearAll() = prefs.edit().clear().commit()

    private fun read(key: String): JSONObject =
        runCatching { JSONObject(prefs.getString(key, null) ?: "{}") }.getOrDefault(JSONObject())

    /**
     * Importa o `mc-config.json` (gerado pelo run-android.sh a partir do .env) deixado em `files/`
     * e o apaga. Só as chaves presentes sobrescrevem. Retorna true se algo foi importado.
     */
    fun importPendingFiles(): Boolean {
        val f = File(appContext.filesDir, "mc-config.json").takeIf { it.exists() } ?: return false
        return try {
            val incoming = JSONObject(f.readText())
            val merged = sdkJson()
            for (k in listOf("appId", "accessToken", "mid", "serverUrl")) {
                if (incoming.has(k)) merged.put(k, incoming.getString(k))
            }
            saveSdk(merged.toString())
            incoming.optJSONObject("profile")?.let { importProfile(it) }
            true
        } catch (_: Exception) {
            false
        } finally {
            f.delete()
        }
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
}
