package com.encondata.harbormaster.auth

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import android.util.Base64

/**
 * Sign-in against Harbor Master's own OAuth 2.1 server (api/src/routes/oauth.ts), the one Claude's
 * connector uses: dynamic client registration, Authorization Code with PKCE (S256) in a Custom Tab,
 * refresh with rotation, and revocation. The person signs in on the server's own page (password,
 * HackSpaceLabs or Google), so the app never sees a password.
 */
object OAuth {
    /** Must match ANDROID_REDIRECT in api/src/oauth-redirect.ts and the intent filter in the manifest. */
    const val REDIRECT_URI = "com.encondata.harbormaster:/oauth/callback"
    const val CLIENT_NAME = "Harbor Master for Android"

    private val json = Json { ignoreUnknownKeys = true }
    private val random = SecureRandom()

    class OAuthException(message: String, val error: String? = null) : IOException(message)

    /** "https://hm.example.com/" or "hm.example.com" → "https://hm.example.com". */
    fun normalizeServer(input: String, allowHttp: Boolean): String {
        var s = input.trim().trimEnd('/')
        if (s.isEmpty()) throw OAuthException("Enter your Harbor Master address.")
        if (!s.contains("://")) s = "https://$s"
        val uri = Uri.parse(s)
        val scheme = uri.scheme?.lowercase()
        if (uri.host.isNullOrBlank() || (scheme != "https" && scheme != "http")) throw OAuthException("That isn't a web address.")
        if (scheme == "http" && !allowHttp) throw OAuthException("Use an https:// address.")
        return "$scheme://${uri.encodedAuthority}${uri.encodedPath.orEmpty().trimEnd('/')}"
    }

    private fun randomString(bytes: Int): String {
        val b = ByteArray(bytes).also(random::nextBytes)
        return Base64.encodeToString(b, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    private fun challenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    /** RFC 7591: registers this install as a public client. Returns the client id. */
    suspend fun register(http: OkHttpClient, server: String): String = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("client_name", CLIENT_NAME)
            putJsonArray("redirect_uris") { add(REDIRECT_URI) }
            put("token_endpoint_auth_method", "none")
            putJsonArray("grant_types") { add("authorization_code"); add("refresh_token") }
            putJsonArray("response_types") { add("code") }
        }
        val req = Request.Builder().url("$server/api/oauth/register")
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        val obj = try {
            call(http, req, "register")
        } catch (e: OAuthException) {
            // Servers from before the Android app refuse its return address (api/src/oauth-redirect.ts).
            if (e.error == "invalid_redirect_uri") {
                throw OAuthException("This Harbor Master server doesn't support the Android app yet. It needs updating to a version that accepts the app's sign-in.", e.error)
            }
            throw e
        }
        obj["client_id"]?.jsonPrimitive?.contentOrNull ?: throw OAuthException("The server didn't return a client id.")
    }

    /** Starts a sign-in: the page to open in the browser, and what to remember until it comes back. */
    fun begin(server: String, clientId: String): Pair<Uri, PendingSignIn> {
        val verifier = randomString(48)
        val state = randomString(24)
        val uri = Uri.parse("$server/oauth/authorize").buildUpon()
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("code_challenge", challenge(verifier))
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("state", state)
            .build()
        return uri to PendingSignIn(server, clientId, state, verifier, System.currentTimeMillis())
    }

    /** Finishes a sign-in from the return address: checks state, swaps the code for tokens. */
    suspend fun complete(http: OkHttpClient, pending: PendingSignIn, callback: Uri): Session {
        val error = callback.getQueryParameter("error")
        if (error != null) {
            throw OAuthException(if (error == "access_denied") "Sign-in was cancelled." else callback.getQueryParameter("error_description") ?: error, error)
        }
        if (callback.getQueryParameter("state") != pending.state) throw OAuthException("This sign-in didn't come from this app. Try again.")
        val code = callback.getQueryParameter("code") ?: throw OAuthException("The server returned no sign-in code.")
        val form = FormBody.Builder()
            .add("grant_type", "authorization_code")
            .add("code", code)
            .add("redirect_uri", REDIRECT_URI)
            .add("code_verifier", pending.verifier)
            .add("client_id", pending.clientId)
            .build()
        return tokens(http, pending.server, pending.clientId, form)
    }

    /** Swaps the refresh token for new tokens (the server rotates both). Blocking; call off the main thread. */
    fun refreshBlocking(http: OkHttpClient, session: Session): Session {
        val form = FormBody.Builder()
            .add("grant_type", "refresh_token")
            .add("refresh_token", session.refreshToken)
            .add("client_id", session.clientId)
            .build()
        return tokensBlocking(http, session.server, session.clientId, form)
    }

    /** Ends the connection on the server (either token revokes the whole connection). */
    suspend fun revoke(http: OkHttpClient, session: Session) = withContext(Dispatchers.IO) {
        val form = FormBody.Builder().add("token", session.refreshToken).add("client_id", session.clientId).build()
        runCatching { http.newCall(Request.Builder().url("${session.server}/api/oauth/revoke").post(form).build()).execute().close() }
    }

    private suspend fun tokens(http: OkHttpClient, server: String, clientId: String, form: FormBody) =
        withContext(Dispatchers.IO) { tokensBlocking(http, server, clientId, form) }

    private fun tokensBlocking(http: OkHttpClient, server: String, clientId: String, form: FormBody): Session {
        val obj = call(http, Request.Builder().url("$server/api/oauth/token").post(form).build(), "sign in")
        val access = obj["access_token"]?.jsonPrimitive?.contentOrNull ?: throw OAuthException("The server returned no access token.")
        val refresh = obj["refresh_token"]?.jsonPrimitive?.contentOrNull ?: throw OAuthException("The server returned no refresh token.")
        val expiresIn = obj["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600
        return Session(server, clientId, access, refresh, System.currentTimeMillis() + expiresIn * 1000)
    }

    private fun call(http: OkHttpClient, req: Request, what: String): JsonObject {
        val res = try {
            http.newCall(req).execute()
        } catch (e: IOException) {
            throw OAuthException("Couldn't reach ${req.url.host}. Check the address and your connection.")
        }
        res.use {
            val text = it.body?.string().orEmpty()
            val obj = runCatching { json.parseToJsonElement(text) as JsonObject }.getOrNull()
            if (!it.isSuccessful || obj == null) {
                val err = obj?.get("error")?.jsonPrimitive?.contentOrNull
                val desc = obj?.get("error_description")?.jsonPrimitive?.contentOrNull
                throw OAuthException(desc ?: err ?: "Couldn't $what (HTTP ${it.code}). Is this a Harbor Master address?", err)
            }
            return obj
        }
    }
}
