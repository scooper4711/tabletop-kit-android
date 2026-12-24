package io.github.scooper4711.tabletopkit.about

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The About screen (tabletop-kit's `AboutView`): the app's version, Paizo's notices, credits, licenses and links. */
@Composable
fun AboutDialog(info: AboutInfo, onDismiss: () -> Unit) {
    val assets = LocalContext.current.assets
    val licenses = remember(assets, info.licensesFolder) { Licenses(assets, info.licensesFolder) }
    var shown by rememberSaveable { mutableStateOf<String?>(null) }
    ScrollingDialog(stringResource(R.string.tabletopkit_about_title, info.appName), onDismiss) {
        Notices(info)
        Credits(info.credits)
        LicenseList(licenses.files, onShow = { shown = it })
        Tip(info.tipUrl)
        Links(info)
    }
    shown?.let { file -> LicenseDialog(licenses, file, onDismiss = { shown = null }) }
}

@Composable
private fun Notices(info: AboutInfo) {
    val context = LocalContext.current
    val version = remember(context) { AppVersion.of(context) }
    Paragraph(info.tagline)
    version?.let { Paragraph(stringResource(R.string.tabletopkit_about_version, it.name, it.build)) }
    Paragraph(stringResource(R.string.tabletopkit_about_community_use, info.appName))
    Paragraph(stringResource(R.string.tabletopkit_about_trademark))
}

@Composable
private fun Credits(credits: List<String>) {
    if (credits.isEmpty()) return
    Heading(R.string.tabletopkit_about_credits)
    credits.forEach { Paragraph(it) }
}

@Composable
private fun LicenseList(files: List<String>, onShow: (String) -> Unit) {
    if (files.isEmpty()) return
    Heading(R.string.tabletopkit_about_licenses)
    files.forEach { file -> TextButton(onClick = { onShow(file) }) { Text(Licenses.title(file)) } }
}

@Composable
private fun Tip(url: String) {
    if (url.isEmpty()) return
    Paragraph(stringResource(R.string.tabletopkit_about_tip_note))
    OutsideLink(R.string.tabletopkit_about_tip, url)
}

@Composable
private fun Links(info: AboutInfo) {
    Heading(R.string.tabletopkit_about_links)
    OutsideLink(R.string.tabletopkit_about_policy, stringResource(R.string.tabletopkit_about_policy_url))
    OutsideLink(R.string.tabletopkit_about_paizo, stringResource(R.string.tabletopkit_about_paizo_url))
    OutsideLink(R.string.tabletopkit_about_contact, info.contactUrl)
    OutsideLink(R.string.tabletopkit_about_privacy, info.privacyUrl)
}

/** One license's full text, read off the main thread. */
@Composable
private fun LicenseDialog(licenses: Licenses, file: String, onDismiss: () -> Unit) {
    val unreadable = stringResource(R.string.tabletopkit_about_license_unreadable)
    val text by produceState(initialValue = "", licenses, file) {
        value = withContext(Dispatchers.IO) { licenses.text(file) } ?: unreadable
    }
    ScrollingDialog(Licenses.title(file), onDismiss) { Paragraph(text, MaterialTheme.typography.bodySmall) }
}

@Composable
private fun ScrollingDialog(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.tabletopkit_about_done)) }
        },
        title = { Text(title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { content() } },
    )
}

/** Text that can be selected and copied, as in the Swift's. */
@Composable
private fun Paragraph(text: String, style: TextStyle = MaterialTheme.typography.bodyMedium) {
    SelectionContainer { Text(text, Modifier.padding(bottom = 8.dp), style = style) }
}

/** A part's title, which TalkBack can jump to. */
@Composable
private fun Heading(title: Int) {
    Text(
        stringResource(title),
        Modifier.padding(top = 8.dp, bottom = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
    )
}

@Composable
private fun OutsideLink(label: Int, url: String) {
    val browser = LocalUriHandler.current
    TextButton(onClick = { open(browser, url) }) { Text(stringResource(label)) }
}

/** Opens a web page in the device's browser; without one, nothing happens. */
private fun open(browser: UriHandler, url: String) {
    try {
        browser.openUri(url)
    } catch (_: IllegalArgumentException) {
        // What Compose throws when no app opens it: the link stays a link.
    }
}
