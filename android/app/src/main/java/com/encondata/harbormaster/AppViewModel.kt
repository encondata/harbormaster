package com.encondata.harbormaster

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.encondata.harbormaster.auth.OAuth
import com.encondata.harbormaster.data.Me
import com.encondata.harbormaster.ui.friendly
import kotlinx.coroutines.launch

/** Where the person is in the app. The stack's last entry is on screen; Back pops it. */
sealed interface Screen {
    data object Projects : Screen
    data class Project(val key: String) : Screen
    data class Card(val key: String) : Screen
    data class Request(val ref: String) : Screen
    /** A wiki folder (null: the top). */
    data class WikiFolder(val id: String?, val name: String) : Screen
    data class WikiPage(val id: String) : Screen
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val harbor = app as HarborApp
    val api = harbor.api
    val store = harbor.store

    val stack = mutableStateListOf<Screen>(Screen.Projects)
    val current: Screen get() = stack.last()

    var me by mutableStateOf<Me?>(null)
        private set
    var darkTheme by mutableStateOf(store.darkTheme)
        private set

    /** Sign-in progress and its last error, for the sign-in screen. */
    var signingIn by mutableStateOf(false)
        private set
    var signInError by mutableStateOf<String?>(null)

    fun open(screen: Screen) {
        stack.add(screen)
    }

    fun back(): Boolean {
        if (stack.size <= 1) return false
        stack.removeAt(stack.lastIndex)
        return true
    }

    fun home() {
        stack.clear()
        stack.add(Screen.Projects)
    }

    fun toggleTheme() {
        darkTheme = !darkTheme
        store.darkTheme = darkTheme
    }

    fun loadMe() = viewModelScope.launch {
        runCatching { api.me() }.onSuccess { me = it }
    }

    /** Registers this install with the server if needed, then returns the page to open in the browser. */
    fun beginSignIn(serverInput: String, open: (Uri) -> Unit) = viewModelScope.launch {
        signInError = null
        signingIn = true
        try {
            val server = OAuth.normalizeServer(serverInput, allowHttp = BuildConfig.DEBUG)
            val clientId = store.clientIdFor(server) ?: OAuth.register(api.plain, server).also { store.setClientId(server, it) }
            val (uri, pending) = OAuth.begin(server, clientId)
            store.pending = pending
            store.lastServer = server
            open(uri)
        } catch (e: Exception) {
            signInError = e.friendly()
        } finally {
            signingIn = false
        }
    }

    /** The browser came back to com.encondata.harbormaster:/oauth/callback. */
    fun completeSignIn(callback: Uri) = viewModelScope.launch {
        val pending = store.pending
        if (pending == null) {
            signInError = "That sign-in had already finished or expired. Try again."
            return@launch
        }
        store.pending = null
        signingIn = true
        try {
            val session = OAuth.complete(api.plain, pending, callback)
            api.setSession(session)
            home()
            loadMe()
        } catch (e: OAuth.OAuthException) {
            // The server forgot this install (e.g. its database was reset): register again next time.
            if (e.error == "invalid_client") store.setClientId(pending.server, null)
            signInError = e.message
        } catch (e: Exception) {
            signInError = e.friendly()
        } finally {
            signingIn = false
        }
    }

    fun signOut() = viewModelScope.launch {
        val s = api.session.value
        api.setSession(null)
        me = null
        home()
        if (s != null) OAuth.revoke(api.plain, s)
    }
}
