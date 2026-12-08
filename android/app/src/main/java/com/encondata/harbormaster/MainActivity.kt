package com.encondata.harbormaster

import android.content.Intent
import android.os.Bundle
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.encondata.harbormaster.ui.HarborTheme
import com.encondata.harbormaster.ui.LocalApi
import com.encondata.harbormaster.ui.LocalNotify
import com.encondata.harbormaster.ui.ProjectsScreen
import com.encondata.harbormaster.ui.SignInScreen
import com.encondata.harbormaster.ui.board.CardScreen
import com.encondata.harbormaster.ui.project.ProjectScreen
import com.encondata.harbormaster.ui.requests.RequestScreen
import com.encondata.harbormaster.ui.wiki.WikiFolderScreen
import com.encondata.harbormaster.ui.wiki.WikiPageScreen
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handle(intent)
        setContent {
            val session by vm.api.session.collectAsState()
            val snackbar = remember { SnackbarHostState() }
            val saved = rememberSaveableStateHolder()
            val scope = rememberCoroutineScope()
            val notify: (String) -> Unit = remember { { msg -> scope.launch { snackbar.showSnackbar(msg) } } }

            // Status and navigation bar icons follow the app's theme, not the system's.
            LaunchedEffect(vm.darkTheme) {
                val style = if (vm.darkTheme) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            HarborTheme(dark = vm.darkTheme) {
                CompositionLocalProvider(LocalApi provides vm.api, LocalNotify provides notify) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Box(Modifier.fillMaxSize()) {
                            if (session == null) {
                                SignInScreen(vm) { uri ->
                                    CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(this@MainActivity, uri)
                                }
                            } else {
                                LaunchedEffect(session?.server) { vm.loadMe() }
                                BackHandler(enabled = vm.stack.size > 1) { vm.back() }
                                // Each screen keeps its own saved state (tab, board, search, scroll) while
                                // another screen is on top of it, so Back returns to it as it was.
                                val s = vm.current
                                saved.SaveableStateProvider("${vm.stack.size}:$s") {
                                    when (s) {
                                        Screen.Projects -> ProjectsScreen(vm)
                                        is Screen.Project -> ProjectScreen(vm, s.key)
                                        is Screen.Card -> CardScreen(vm, s.key)
                                        is Screen.Request -> RequestScreen(vm, s.ref)
                                        is Screen.WikiFolder -> WikiFolderScreen(vm, s.id, s.name)
                                        is Screen.WikiPage -> WikiPageScreen(vm, s.id)
                                    }
                                }
                            }
                            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 72.dp))
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** The browser handing back the sign-in (com.encondata.harbormaster:/oauth/callback?code=…). */
    private fun handle(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "com.encondata.harbormaster" && data.path == "/oauth/callback") {
            vm.completeSignIn(data)
            intent.data = null
        }
    }
}
