package net.bombonato.mcpushtester

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Parâmetros de inicialização do MobilePush SDK (Marketing Cloud Engagement). */
data class SdkSettings(
    val appId: String = "",
    val accessToken: String = "",
    val mid: String = "",
    val serverUrl: String = "",
    val inboxEnabled: Boolean = true,
    val analyticsEnabled: Boolean = true,
    val piAnalyticsEnabled: Boolean = false,
    val geofencingEnabled: Boolean = false,
    val proximityEnabled: Boolean = false,
    val delayRegistrationUntilContactKeyIsSet: Boolean = false,
    val markInboxReadOnNotificationOpen: Boolean = false,
) {
    val isComplete: Boolean
        get() = appId.isNotBlank() && accessToken.isNotBlank() && mid.isNotBlank() && serverUrl.isNotBlank()
}

/** Opções do projeto Firebase (equivalem ao conteúdo do google-services.json). */
data class FirebaseSettings(
    val projectId: String = "",
    val applicationId: String = "",
    val apiKey: String = "",
    val senderId: String = "",
) {
    val isComplete: Boolean
        get() = projectId.isNotBlank() && applicationId.isNotBlank() && apiKey.isNotBlank() && senderId.isNotBlank()
}

data class KeyValue(val key: String, val value: String)

/** Dados do cliente/contato enviados ao Marketing Cloud no registro do dispositivo. */
data class ProfileSettings(
    val contactKey: String = "",
    val standard: List<KeyValue> = DEFAULT_STANDARD,
    val custom: List<KeyValue> = emptyList(),
    val tags: List<String> = emptyList(),
) {
    companion object {
        val DEFAULT_STANDARD = listOf(
            KeyValue("FirstName", ""),
            KeyValue("LastName", ""),
            KeyValue("EmailAddress", ""),
        )
    }
}

data class ImportResult(val sdk: SdkSettings?, val firebase: FirebaseSettings?, val summary: String)

/** Persistência local (SharedPreferences privado do app). Uso apenas para testes. */
class SettingsStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("mc_tester", Context.MODE_PRIVATE)

    // ---- SDK ----
    fun loadSdk(): SdkSettings {
        val d = SdkSettings()
        val j = readJson("sdk")
        return SdkSettings(
            appId = j.optString("appId", d.appId),
            accessToken = j.optString("accessToken", d.accessToken),
            mid = j.optString("mid", d.mid),
            serverUrl = j.optString("serverUrl", d.serverUrl),
            inboxEnabled = j.optBoolean("inboxEnabled", d.inboxEnabled),
            analyticsEnabled = j.optBoolean("analyticsEnabled", d.analyticsEnabled),
            piAnalyticsEnabled = j.optBoolean("piAnalyticsEnabled", d.piAnalyticsEnabled),
            geofencingEnabled = j.optBoolean("geofencingEnabled", d.geofencingEnabled),
            proximityEnabled = j.optBoolean("proximityEnabled", d.proximityEnabled),
            delayRegistrationUntilContactKeyIsSet =
                j.optBoolean("delayRegistrationUntilContactKeyIsSet", d.delayRegistrationUntilContactKeyIsSet),
            markInboxReadOnNotificationOpen =
                j.optBoolean("markInboxReadOnNotificationOpen", d.markInboxReadOnNotificationOpen),
        )
    }

    fun saveSdk(s: SdkSettings) {
        val j = JSONObject()
            .put("appId", s.appId.trim())
            .put("accessToken", s.accessToken.trim())
            .put("mid", s.mid.trim())
            .put("serverUrl", s.serverUrl.trim())
            .put("inboxEnabled", s.inboxEnabled)
            .put("analyticsEnabled", s.analyticsEnabled)
            .put("piAnalyticsEnabled", s.piAnalyticsEnabled)
            .put("geofencingEnabled", s.geofencingEnabled)
            .put("proximityEnabled", s.proximityEnabled)
            .put("delayRegistrationUntilContactKeyIsSet", s.delayRegistrationUntilContactKeyIsSet)
            .put("markInboxReadOnNotificationOpen", s.markInboxReadOnNotificationOpen)
        prefs.edit().putString("sdk", j.toString()).apply()
    }

    // ---- Firebase ----
    fun loadFirebase(): FirebaseSettings {
        val j = readJson("firebase")
        return FirebaseSettings(
            projectId = j.optString("projectId"),
            applicationId = j.optString("applicationId"),
            apiKey = j.optString("apiKey"),
            senderId = j.optString("senderId"),
        )
    }

    fun saveFirebase(f: FirebaseSettings) {
        val j = JSONObject()
            .put("projectId", f.projectId.trim())
            .put("applicationId", f.applicationId.trim())
            .put("apiKey", f.apiKey.trim())
            .put("senderId", f.senderId.trim())
        prefs.edit().putString("firebase", j.toString()).apply()
    }

    // ---- Perfil do cliente ----
    fun loadProfile(): ProfileSettings {
        val j = readJson("profile")
        if (j.length() == 0) return ProfileSettings()
        return ProfileSettings(
            contactKey = j.optString("contactKey"),
            standard = readPairs(j.optJSONArray("standard")).ifEmpty { ProfileSettings.DEFAULT_STANDARD },
            custom = readPairs(j.optJSONArray("custom")),
            tags = readStrings(j.optJSONArray("tags")),
        )
    }

    fun saveProfile(p: ProfileSettings) {
        val j = JSONObject()
            .put("contactKey", p.contactKey.trim())
            .put("standard", writePairs(p.standard))
            .put("custom", writePairs(p.custom))
            .put("tags", JSONArray(p.tags))
        prefs.edit().putString("profile", j.toString()).apply()
    }

    /** Tags que este app já enviou ao SDK — usadas para saber quais remover quando o usuário as apaga. */
    fun loadSentTags(): Set<String> = readStrings(readArray("sentTags")).toSet()

    fun saveSentTags(tags: Collection<String>) {
        prefs.edit().putString("sentTags", JSONArray(tags.toList()).toString()).apply()
    }

    /**
     * Se o run.sh deixou `files/google-services.json` no app, importa os campos do Firebase
     * (sobrescrevendo os atuais) e apaga o arquivo. Retorna true se importou.
     */
    fun importPendingGoogleServices(): Boolean {
        // google-services.json (Firebase) e mc-config.json (gerado pelo run.sh a partir do .env).
        var imported = false
        for (name in listOf("google-services.json", "mc-config.json")) {
            val file = java.io.File(appContext.filesDir, name)
            if (!file.exists()) continue
            try {
                val result = parseImport(file.readText(), loadSdk(), loadFirebase())
                result.firebase?.let { saveFirebase(it); imported = true }
                result.sdk?.let { saveSdk(it); imported = true }
                if (name == "mc-config.json" && importProfile(JSONObject(file.readText()))) imported = true
            } catch (e: Exception) {
                // arquivo inválido: ignora
            } finally {
                file.delete()
            }
        }
        return imported
    }

    /** Bloco `profile` do mc-config.json (vem do .env): contactKey + FirstName/LastName/EmailAddress. */
    private fun importProfile(root: JSONObject): Boolean {
        val inc = root.optJSONObject("profile") ?: return false
        val cur = loadProfile()
        val std = cur.standard.toMutableList()
        for (k in listOf("FirstName", "LastName", "EmailAddress")) {
            if (!inc.has(k)) continue
            val i = std.indexOfFirst { it.key == k }
            if (i >= 0) std[i] = KeyValue(k, inc.getString(k)) else std += KeyValue(k, inc.getString(k))
        }
        saveProfile(cur.copy(contactKey = inc.optString("contactKey", cur.contactKey), standard = std))
        return true
    }

    // ---- Importação de JSON ----

    /**
     * Aceita dois formatos:
     *  - `google-services.json` do Firebase (preenche só a parte Firebase);
     *  - JSON de configuração do MC: `{ "appId", "accessToken", "mid", "serverUrl", ..., "firebase": {...} }`.
     */
    fun parseImport(text: String, currentSdk: SdkSettings, currentFirebase: FirebaseSettings): ImportResult {
        val root = JSONObject(text)
        val parts = mutableListOf<String>()
        var sdk: SdkSettings? = null
        var firebase: FirebaseSettings? = null

        if (root.has("project_info")) {
            val info = root.getJSONObject("project_info")
            val clients = root.optJSONArray("client") ?: JSONArray()
            var chosen: JSONObject? = null
            var chosenPkg = ""
            for (i in 0 until clients.length()) {
                val c = clients.getJSONObject(i)
                val pkg = c.optJSONObject("client_info")
                    ?.optJSONObject("android_client_info")
                    ?.optString("package_name").orEmpty()
                if (chosen == null || pkg == appContext.packageName) {
                    chosen = c
                    chosenPkg = pkg
                }
                if (pkg == appContext.packageName) break
            }
            val appId = chosen?.optJSONObject("client_info")?.optString("mobilesdk_app_id").orEmpty()
            val apiKey = chosen?.optJSONArray("api_key")?.optJSONObject(0)?.optString("current_key").orEmpty()
            firebase = FirebaseSettings(
                projectId = info.optString("project_id"),
                applicationId = appId,
                apiKey = apiKey,
                senderId = info.optString("project_number"),
            )
            parts += "google-services.json (pacote '$chosenPkg')"
            if (chosenPkg.isNotEmpty() && chosenPkg != appContext.packageName) {
                parts += "ATENÇÃO: pacote difere de ${appContext.packageName}"
            }
        }

        val hasMc = listOf("appId", "accessToken", "mid", "serverUrl").any { root.has(it) }
        if (hasMc) {
            sdk = currentSdk.copy(
                appId = root.optString("appId", currentSdk.appId),
                accessToken = root.optString("accessToken", currentSdk.accessToken),
                mid = root.optString("mid", currentSdk.mid),
                serverUrl = root.optString("serverUrl", currentSdk.serverUrl),
                inboxEnabled = root.optBoolean("inboxEnabled", currentSdk.inboxEnabled),
                analyticsEnabled = root.optBoolean("analyticsEnabled", currentSdk.analyticsEnabled),
                piAnalyticsEnabled = root.optBoolean("piAnalyticsEnabled", currentSdk.piAnalyticsEnabled),
                geofencingEnabled = root.optBoolean("geofencingEnabled", currentSdk.geofencingEnabled),
                proximityEnabled = root.optBoolean("proximityEnabled", currentSdk.proximityEnabled),
                delayRegistrationUntilContactKeyIsSet = root.optBoolean(
                    "delayRegistrationUntilContactKeyIsSet",
                    currentSdk.delayRegistrationUntilContactKeyIsSet,
                ),
            )
            parts += "config do Marketing Cloud"
        }

        root.optJSONObject("firebase")?.let { f ->
            val base = firebase ?: currentFirebase
            firebase = base.copy(
                projectId = f.optString("projectId", base.projectId),
                applicationId = f.optString("applicationId", base.applicationId),
                apiKey = f.optString("apiKey", base.apiKey),
                senderId = f.optString("senderId", base.senderId),
            )
            parts += "bloco firebase"
        }

        val summary = if (parts.isEmpty()) {
            "Nenhum campo reconhecido no JSON."
        } else {
            "Importado: ${parts.joinToString("; ")}. Revise e toque em Salvar."
        }
        return ImportResult(sdk, firebase, summary)
    }

    // ---- helpers ----
    private fun readJson(key: String): JSONObject =
        runCatching { JSONObject(prefs.getString(key, null) ?: "{}") }.getOrDefault(JSONObject())

    private fun readArray(key: String): JSONArray =
        runCatching { JSONArray(prefs.getString(key, null) ?: "[]") }.getOrDefault(JSONArray())

    private fun readStrings(a: JSONArray?): List<String> =
        if (a == null) emptyList() else (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }

    private fun readPairs(a: JSONArray?): List<KeyValue> {
        if (a == null) return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            a.optJSONObject(i)?.let { KeyValue(it.optString("key"), it.optString("value")) }
        }
    }

    private fun writePairs(list: List<KeyValue>): JSONArray {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("key", it.key).put("value", it.value)) }
        return a
    }
}
