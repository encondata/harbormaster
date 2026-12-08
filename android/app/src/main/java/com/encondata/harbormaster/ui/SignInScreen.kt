package com.encondata.harbormaster.ui

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.encondata.harbormaster.AppViewModel
import com.encondata.harbormaster.BuildConfig

/**
 * Asks for the Harbor Master address, then signs in on the server's own page in a Custom Tab
 * (password, HackSpaceLabs or Google, whichever the server offers) and asks to allow this app.
 */
@Composable
fun SignInScreen(vm: AppViewModel, openBrowser: (Uri) -> Unit) {
    var server by rememberSaveable { mutableStateOf(vm.store.lastServer ?: BuildConfig.DEFAULT_SERVER) }
    val go = { if (!vm.signingIn) vm.beginSignIn(server, openBrowser) }

    Column(
        Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Spacer(Modifier.height(48.dp))
        HarborMark(size = 72.dp)
        Spacer(Modifier.height(16.dp))
        Text("Harbor Master", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Sign in with your Harbor Master account. You'll sign in on the server's own page, then allow this app.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(max = 420.dp),
        )
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(
            value = server,
            onValueChange = { server = it; vm.signInError = null },
            label = { Text("Harbor Master address") },
            placeholder = { Text("https://kanban.example.com") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onGo = { go() }),
            modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
        )
        vm.signInError?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(20.dp))
        if (vm.signingIn) {
            CircularProgressIndicator()
        } else {
            PrimaryButton("Sign in", onClick = go, modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp), enabled = server.isNotBlank())
        }
        Spacer(Modifier.height(48.dp))
    }
}
