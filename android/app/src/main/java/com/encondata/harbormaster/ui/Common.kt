package com.encondata.harbormaster.ui

import android.content.Context
import android.net.Uri
import android.text.method.LinkMovementMethod
import android.util.TypedValue
import android.widget.TextView
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.encondata.harbormaster.data.Api
import com.encondata.harbormaster.data.ApiException
import io.noties.markwon.AbstractMarkwonPlugin
import io.noties.markwon.Markwon
import io.noties.markwon.MarkwonConfiguration
import io.noties.markwon.ext.strikethrough.StrikethroughPlugin
import io.noties.markwon.ext.tables.TablePlugin
import io.noties.markwon.ext.tasklist.TaskListPlugin
import io.noties.markwon.image.ImagesPlugin
import io.noties.markwon.image.destination.ImageDestinationProcessorRelativeToAbsolute
import io.noties.markwon.image.network.OkHttpNetworkSchemeHandler
import io.noties.markwon.linkify.LinkifyPlugin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** The API, for any screen. */
val LocalApi = staticCompositionLocalOf<Api> { error("No Api") }

/** Shows a short message at the bottom of the screen. */
val LocalNotify = staticCompositionLocalOf<(String) -> Unit> { {} }

/** Loads [block] on first show and on [reload]; keeps the last data while reloading. */
class Loader<T>(private val scope: CoroutineScope, private val block: suspend () -> T) {
    var data by mutableStateOf<T?>(null)
        private set
    var error by mutableStateOf<Throwable?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    private var job: Job? = null

    fun reload() {
        job?.cancel()
        job = scope.launch {
            loading = true
            try {
                data = block()
                error = null
            } catch (c: CancellationException) {
                throw c
            } catch (e: Throwable) {
                error = e
            } finally {
                loading = false
            }
        }
    }
}

@Composable
fun <T> rememberLoader(vararg keys: Any?, block: suspend () -> T): Loader<T> {
    val scope = rememberCoroutineScope()
    val current by rememberUpdatedState(block)
    val loader = remember(*keys) { Loader(scope) { current() } }
    LaunchedEffect(loader) { loader.reload() }
    return loader
}

/** Runs a write, then [after]; shows the server's message if it fails. Returns a launcher. */
@Composable
fun rememberAction(): (suspend () -> Unit) -> Unit {
    val scope = rememberCoroutineScope()
    val notify = LocalNotify.current
    return { work ->
        scope.launch {
            try {
                work()
            } catch (c: CancellationException) {
                throw c
            } catch (e: Throwable) {
                notify(e.friendly())
            }
        }
    }
}

fun Throwable.friendly(): String = when (this) {
    is ApiException -> message ?: "Something went wrong"
    is java.net.UnknownHostException, is java.net.ConnectException, is java.net.SocketTimeoutException ->
        "Couldn't reach Harbor Master. Check your connection."
    else -> message ?: "Something went wrong"
}

/** Spinner while the first load runs, the error with a retry button if it fails, else [content]. */
@Composable
fun <T> Loaded(loader: Loader<T>, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val data = loader.data
    when {
        data != null -> content(data)
        loader.error != null -> ErrorState(loader.error!!.friendly(), modifier) { loader.reload() }
        else -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    }
}

@Composable
fun ErrorState(message: String, modifier: Modifier = Modifier, retry: (() -> Unit)? = null) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(message, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (retry != null) {
            Spacer(Modifier.height(16.dp))
            OutlinedButton(onClick = retry) { Text("Try again") }
        }
    }
}

@Composable
fun EmptyState(message: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(message, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun Dot(color: Color, size: Int = 10) {
    Box(Modifier.size(size.dp).background(color, CircleShape))
}

/** A small rounded label, e.g. a tag or a status. */
@Composable
fun Pill(text: String, color: Color = MaterialTheme.colorScheme.surfaceContainerHighest, textColor: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Surface(color = color, shape = RoundedCornerShape(50)) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 12.sp, color = textColor, maxLines = 1)
    }
}

@Composable
fun KeyText(key: String) {
    Text(key, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier.padding(top = 20.dp, bottom = 8.dp),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 0.8.sp,
    )
}

/** A label above a value, for card and request details. */
@Composable
fun Field(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.ifBlank { "—" }, style = MaterialTheme.typography.bodyMedium)
    }
}

/** A comment: author, when, and its markdown body. */
@Composable
fun CommentItem(author: String?, at: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(author ?: "Someone", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.width(8.dp))
            Text(relativeTime(at), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Markdown(body)
    }
}

// ---------- markdown ----------

private var markwonFor: Pair<String, Markwon>? = null

/** One Markwon per server: images and relative links resolve against it, and load with the session. */
private fun markwon(context: Context, api: Api): Markwon {
    val server = runCatching { api.server }.getOrDefault("")
    markwonFor?.let { (s, m) -> if (s == server) return m }
    val m = Markwon.builder(context)
        .usePlugin(StrikethroughPlugin.create())
        .usePlugin(TablePlugin.create(context))
        .usePlugin(TaskListPlugin.create(context))
        .usePlugin(LinkifyPlugin.create())
        .usePlugin(ImagesPlugin.create { it.addSchemeHandler(OkHttpNetworkSchemeHandler.create(api.http)) })
        .usePlugin(object : AbstractMarkwonPlugin() {
            override fun configureConfiguration(builder: MarkwonConfiguration.Builder) {
                if (server.isNotEmpty()) builder.imageDestinationProcessor(ImageDestinationProcessorRelativeToAbsolute.create(server))
                builder.linkResolver { view, link ->
                    val absolute = if (link.startsWith("/") && server.isNotEmpty()) server + link else link
                    openInBrowser(view.context, absolute)
                }
            }
        })
        .build()
    markwonFor = server to m
    return m
}

@Composable
fun Markdown(text: String, modifier: Modifier = Modifier) {
    if (text.isBlank()) return
    val api = LocalApi.current
    val color = MaterialTheme.colorScheme.onSurface.toArgb()
    val link = MaterialTheme.colorScheme.primary.toArgb()
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { ctx ->
            TextView(ctx).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                movementMethod = LinkMovementMethod.getInstance()
                setLineSpacing(0f, 1.15f)
            }
        },
        update = { tv ->
            tv.setTextColor(color)
            tv.setLinkTextColor(link)
            markwon(tv.context, api).setMarkdown(tv, text)
        },
    )
}

fun openInBrowser(context: Context, url: String) {
    runCatching { CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, Uri.parse(url)) }
}

// ---------- dates ----------

private val dateFmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

/** "2026-12-07" or an ISO timestamp → "7 Dec 2026" in the phone's locale. */
fun formatDate(s: String?): String {
    if (s.isNullOrBlank()) return ""
    // A timestamp is shown as the local day it fell on; a plain date as itself.
    if (s.length > 10) runCatching { OffsetDateTime.parse(s).atZoneSameInstant(ZoneId.systemDefault()).toLocalDate().format(dateFmt) }.getOrNull()?.let { return it }
    return runCatching { LocalDate.parse(s.take(10)).format(dateFmt) }.getOrDefault(s)
}

/** An ISO timestamp → "just now", "5 min ago", "3 h ago", "2 d ago", or the date. */
fun relativeTime(s: String?): String {
    if (s.isNullOrBlank()) return ""
    val t = runCatching { OffsetDateTime.parse(s).atZoneSameInstant(ZoneId.systemDefault()) }.getOrNull() ?: return formatDate(s)
    val mins = java.time.Duration.between(t.toInstant(), java.time.Instant.now()).toMinutes()
    return when {
        mins < 1 -> "just now"
        mins < 60 -> "$mins min ago"
        mins < 24 * 60 -> "${mins / 60} h ago"
        mins < 7 * 24 * 60 -> "${mins / (24 * 60)} d ago"
        else -> t.toLocalDate().format(dateFmt)
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)) { Text(text) }
}

/** A custom field's value as text: booleans as Yes/No, lists joined, nothing as "". */
fun fieldText(v: kotlinx.serialization.json.JsonElement?): String = when (v) {
    null, is kotlinx.serialization.json.JsonNull -> ""
    is kotlinx.serialization.json.JsonPrimitive -> when (v.content) {
        "true" -> if (v.isString) v.content else "Yes"
        "false" -> if (v.isString) v.content else "No"
        else -> v.content
    }
    is kotlinx.serialization.json.JsonArray -> v.joinToString(", ") { fieldText(it) }
    else -> v.toString()
}

/** A text box with a Send button. [onSend] gets the text and a callback that clears the box. */
@Composable
fun Composer(placeholder: String, onSend: (String, () -> Unit) -> Unit) {
    var text by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        androidx.compose.material3.OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text(placeholder) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) {
            Button(
                onClick = {
                    sending = true
                    onSend(text.trim()) { text = ""; sending = false }
                },
                enabled = text.isNotBlank() && !sending,
            ) { Text(if (sending) "Sending…" else "Send") }
        }
    }
    // A failed send leaves the text so it can be tried again.
    LaunchedEffect(sending) {
        if (sending) {
            kotlinx.coroutines.delay(15_000)
            sending = false
        }
    }
}
