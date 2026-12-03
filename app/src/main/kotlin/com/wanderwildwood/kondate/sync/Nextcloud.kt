package com.wanderwildwood.kondate.sync

import okhttp3.Credentials
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * A Nextcloud account as its login page hands it over: the server, the user's login name and an
 * app password made for this phone alone, which can be revoked from the server's security
 * settings without touching the real one. [user] (the login name) is what the app signs in with;
 * [uid] is the Nextcloud user id, which can differ from it (an email address, another case) and
 * is what the file paths are built with (`/remote.php/dav/files/<uid>/`).
 */
data class Account(val server: String, val user: String, val password: String, val uid: String = user) {
    fun toJson(): JSONObject = JSONObject().put("server", server).put("user", user).put("password", password).put("uid", uid)

    /** Without the password, so it cannot end up in a log. */
    override fun toString(): String = "Account(server=$server, user=$user, uid=$uid)"

    companion object {
        /** An account kept before the user id was kept reads with the login name as its user id. */
        fun fromJson(o: JSONObject): Account {
            val user = o.getString("user")
            return Account(o.getString("server"), user, o.getString("password"), o.optString("uid").ifEmpty { user })
        }
    }
}

/**
 * [server] as it is shown: without "https://" or "http://", without a default port (one that is
 * not the default is kept) or a slash at the end. The same for Home's account and the app's own.
 */
fun shownServer(server: String): String = HomeAccount.sameServer(server).substringAfter("://")

/**
 * What to do with the stored account text: the sealed form is opened; the plain JSON an older
 * version wrote is read as it is and handed back sealed ([migrated]) so the caller can replace it
 * once. [seal] and [open] are the keystore's, passed in so this part can be tested on its own.
 */
data class StoredAccount(val account: Account?, val migrated: String?)

fun readStoredAccount(stored: String?, seal: (String) -> String?, open: (String) -> String?): StoredAccount {
    if (stored.isNullOrEmpty()) return StoredAccount(null, null)
    val json = open(stored) ?: return StoredAccount(null, null)
    val account = runCatching { Account.fromJson(JSONObject(json)) }.getOrNull() ?: return StoredAccount(null, null)
    val plainBefore = stored.trimStart().startsWith("{")
    return StoredAccount(account, if (plainBefore) seal(json) else null)
}

/** The server could not be reached, or its certificate could not be trusted: nothing was sent. */
class Unreachable(message: String) : IOException(message)

/** The server would not let this account in: signed out on the server, or a wrong password. */
class Refused(message: String) : IOException(message)

internal const val AGENT = "Recipes (kondate)"

/**
 * Stops any request that would go out in plain http, whatever a saved account or a redirect
 * names. Asked twice: before a connection is opened, and again for each address a redirect
 * leads to. Android is told the same (res/xml/network_security_config.xml).
 */
private val httpsOnly = Interceptor { chain ->
    if (!chain.request().url.isHttps) throw Unreachable("plain http")
    chain.proceed(chain.request())
}

internal val http = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(30, TimeUnit.SECONDS)
    .addInterceptor(httpsOnly)
    .addNetworkInterceptor(httpsOnly)
    .build()

/**
 * Nextcloud's own sign-in, the one its apps use: the phone asks the server for a login page,
 * the reader signs in there in the browser, and the server hands this phone an app password.
 * Nobody types a password into this app that way, and two-factor works because it is the
 * server's own page. A phone with no browser takes an app password typed in instead.
 */
object LoginFlow {

    data class Started(val loginUrl: String, val pollUrl: String, val token: String)

    fun start(server: String): Started {
        if (!httpsAddress(normalise(server))) throw Refused("needs https")
        val request = Request.Builder()
            .url("${normalise(server)}/index.php/login/v2")
            .post(FormBody.Builder().build())
            .header("User-Agent", AGENT)
            .build()
        val json = try {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw Refused("${response.code}")
                JSONObject(response.body!!.string())
            }
        } catch (e: IOException) {
            if (e is Refused) throw e
            throw Unreachable(e.message ?: "no answer")
        }
        val poll = json.getJSONObject("poll")
        return Started(json.getString("login"), poll.getString("endpoint"), poll.getString("token"))
    }

    /** The account, once the reader has finished in the browser, or null while they have not. */
    fun poll(started: Started): Account? {
        val request = Request.Builder()
            .url(started.pollUrl)
            .post(FormBody.Builder().add("token", started.token).build())
            .header("User-Agent", AGENT)
            .build()
        return try {
            http.newCall(request).execute().use { response ->
                if (response.code == 404) return null
                if (!response.isSuccessful) throw Refused("${response.code}")
                val json = JSONObject(response.body!!.string())
                Account(
                    server = json.getString("server").trimEnd('/'),
                    user = json.getString("loginName"),
                    password = json.getString("appPassword"),
                )
            }
        } catch (e: IOException) {
            if (e is Refused) throw e
            null
        }?.also { if (!httpsAddress(it.server)) throw Refused("needs https") }
    }

    /** Whether [address] may be used: an https one only. Plain http is never used, at home or anywhere. */
    fun httpsAddress(address: String): Boolean = address.trim().toHttpUrlOrNull()?.isHttps == true

    /** What was typed, as an address: "cloud.example" becomes "https://cloud.example". */
    fun normalise(server: String): String {
        val trimmed = server.trim().trimEnd('/')
        return if (trimmed.startsWith("https://", ignoreCase = true) || isPlain(trimmed)) trimmed else "https://$trimmed"
    }

    /** True when what was typed names plain http, which is refused. */
    fun isPlain(server: String): Boolean = server.trim().startsWith("http://", ignoreCase = true)
}

/**
 * The two things asked of Cookbook itself rather than of the files, both only to be helpful and
 * neither needed: which folder it keeps its recipes in, so this app can start from the same one,
 * and a fresh look at that folder after a sync, so what was sent shows in Cookbook at once rather
 * than at its next look. A server without Cookbook answers neither, and nothing comes of it.
 */
object CookbookApp {

    private fun api(account: Account, path: String) =
        "${account.server.trimEnd('/')}/index.php/apps/cookbook/api/v1/$path"

    private fun request(account: Account, url: String) = Request.Builder().url(url)
        .header("Authorization", Credentials.basic(account.user, account.password, Charsets.UTF_8))
        .header("User-Agent", AGENT)
        .header("Accept", "application/json")

    /** Cookbook's folder, as "Recipes", or null when there is no Cookbook to say. */
    fun folder(account: Account): String? = runCatching {
        http.newCall(request(account, api(account, "config")).get().build()).execute().use { r ->
            if (!r.isSuccessful) return null
            JSONObject(r.body!!.string()).optString("folder").trim('/', ' ').takeIf { it.isNotEmpty() }
        }
    }.getOrNull()

    fun reindex(account: Account) {
        runCatching {
            http.newCall(request(account, api(account, "reindex")).post(FormBody.Builder().build()).build()).execute().close()
        }
    }
}

/**
 * The Nextcloud user id of [account], from OCS (`/ocs/v2.php/cloud/user`, `ocs.data.id`), signed
 * in with the login name; null when the server does not say. The login name can be an email
 * address or differ in case from the user id, and the file paths take the user id.
 */
fun userId(account: Account, client: OkHttpClient = http): String? = runCatching {
    val request = Request.Builder().url("${account.server.trimEnd('/')}/ocs/v2.php/cloud/user?format=json")
        .header("Authorization", Credentials.basic(account.user, account.password, Charsets.UTF_8))
        .header("OCS-APIRequest", "true")
        .header("User-Agent", AGENT)
        .header("Accept", "application/json")
        .build()
    client.newCall(request).execute().use { r ->
        if (!r.isSuccessful) return null
        JSONObject(r.body!!.string()).getJSONObject("ocs").getJSONObject("data").optString("id").trim().takeIf { it.isNotEmpty() }
    }
}.getOrNull()
