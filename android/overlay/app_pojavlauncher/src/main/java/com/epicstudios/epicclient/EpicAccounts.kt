package com.epicstudios.epicclient

import android.annotation.SuppressLint
import android.graphics.Color
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.net.toUri
import net.kdt.pojavlaunch.value.MinecraftAccount

internal val MinecraftAccount.kind get() = if (isMicrosoft) "Microsoft account" else "Local account"

@Composable
fun EpicAccountsScreen() {
    val activity = epicActivity()
    val accounts by EpicGame.accounts.collectAsState()
    val current by EpicGame.account.collectAsState()
    var name by remember { mutableStateOf("") }
    var remove by remember { mutableStateOf<MinecraftAccount?>(null) }
    val valid = EpicGame.isNameValid(name)

    Row(Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (accounts.isEmpty()) item { Text("Add an account to start playing.", Modifier.epicEnter(), color = epicMuted()) }
            itemsIndexed(accounts, key = { _, it -> it.username }) { index, account ->
                EpicCard(Modifier.fillMaxWidth().animateItem().epicEnter(index), selected = account.username == current?.username, onClick = { EpicGame.useAccount(activity, account) }) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        EpicFace(account, Modifier.size(38.dp).clip(RoundedCornerShape(8.dp)))
                        Column(Modifier.weight(1f)) {
                            Text(account.username, style = MaterialTheme.typography.titleSmall)
                            Text(account.kind, color = epicMuted(), style = MaterialTheme.typography.bodySmall)
                        }
                        if (account.username == current?.username) EpicBadge("In use")
                        IconButton({ remove = account }) { Icon(Icons.Rounded.Delete, "Remove", Modifier.size(20.dp), tint = epicMuted()) }
                    }
                }
            }
        }
        Column(Modifier.width(290.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = 14.dp).epicEnter(1), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            EpicCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Microsoft account", style = MaterialTheme.typography.titleSmall)
                    Text("For every server, and your own skin.", color = epicMuted(), style = MaterialTheme.typography.bodySmall)
                    EpicButton("Sign in", Modifier.fillMaxWidth(), icon = Icons.Rounded.Login) { EpicNav.open(EpicScreen.MicrosoftLogin) }
                }
            }
            EpicCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Local account", style = MaterialTheme.typography.titleSmall)
                    Text("For singleplayer, LAN and servers that allow it.", color = epicMuted(), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        name, { name = it.take(16) }, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(12.dp),
                        label = { Text("Name") }, isError = name.isNotEmpty() && !valid,
                        supportingText = { Text("3 to 16 letters, numbers or _") }
                    )
                    EpicButton("Add local account", Modifier.fillMaxWidth(), icon = Icons.Rounded.PersonAdd, quiet = true, enabled = valid) {
                        if (accounts.any { it.username.equals(name, true) }) EpicWork.show("There is already an account named $name.")
                        else {
                            EpicGame.addLocal(activity, name)
                            EpicSound.play(EpicSound.Sound.Success)
                            name = ""
                        }
                    }
                }
            }
        }
    }
    remove?.let { account ->
        AlertDialog(
            onDismissRequest = { remove = null },
            title = { Text("Remove ${account.username}?") },
            text = { Text("Your worlds and instances stay.") },
            confirmButton = { TextButton({ EpicGame.removeAccount(activity, account); remove = null }) { Text("Remove", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton({ remove = null }) { Text("Cancel") } }
        )
    }
}

/** Microsoft's own sign-in page. Epic Client only gets the code that Microsoft sends back. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EpicMicrosoftScreen() {
    val activity = epicActivity()
    AndroidView(modifier = Modifier.fillMaxSize(), factory = { context ->
        WebView(context).apply {
            setBackgroundColor(Color.WHITE)
            settings.javaScriptEnabled = true
            webViewClient = object : WebViewClient() {
                private var done = false

                @Deprecated("Deprecated in Java")
                override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
                    val uri = url.toUri()
                    if (done) return true
                    if (url.startsWith("ms-xal-00000000402b5328") || url.startsWith("https://login.live.com/oauth20_desktop.srf")) {
                        done = true
                        val code = uri.getQueryParameter("code")
                        EpicNav.back()
                        if (code != null) EpicWork.run(activity.scope, "Signing in") { EpicGame.signIn(activity, code) }
                        else if (uri.getQueryParameter("error") != "access_denied") EpicWork.show("Microsoft didn't finish the sign-in. Please try again.")
                        return true
                    }
                    if (url.contains("res=cancel")) {
                        done = true
                        EpicNav.back()
                        return true
                    }
                    return false
                }
            }
            CookieManager.getInstance().removeAllCookies {
                loadUrl("https://login.live.com/oauth20_authorize.srf?client_id=00000000402b5328&response_type=code" +
                        "&scope=service%3A%3Auser.auth.xboxlive.com%3A%3AMBI_SSL&redirect_url=https%3A%2F%2Flogin.live.com%2Foauth20_desktop.srf")
            }
        }
    }, onRelease = { it.destroy() })
}
