package app.tablepokerchips.ui

import android.content.pm.PackageManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import app.tablepokerchips.ui.components.ScreenHeader

const val AUTHOR = "benqsz"
private const val SOURCE_URL = "https://github.com/benqsz/table-poker-chips"
private const val LICENSE_URL = "$SOURCE_URL/blob/main/LICENSE"
private const val PRIVACY_URL = "$SOURCE_URL/blob/main/PRIVACY.md"

/** Something made by others that ships in the app, and the license it comes under. */
private class ThirdParty(
    val name: String,
    val license: String,
    val url: String,
)

private const val APACHE = "Apache License 2.0"
private const val APACHE_URL = "https://www.apache.org/licenses/LICENSE-2.0"

/** Kept by hand, next to gradle/libs.versions.toml. */
private val THIRD_PARTY =
    listOf(
        ThirdParty("AndroidX, Jetpack Compose", APACHE, APACHE_URL),
        ThirdParty("Kotlin, kotlinx.coroutines, kotlinx.serialization", APACHE, APACHE_URL),
    )

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val version =
        remember {
            try {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(title = "About", onBack = onBack)
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Table Poker Chips", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (version != null) Text("Version $version")
            Text(
                "Table Poker Chips is free software under the GNU General Public License, version 3. It comes with no warranty.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LinkText("Text of the license", LICENSE_URL)
            LinkText("Source code", SOURCE_URL)
            LinkText("Privacy policy", PRIVACY_URL)

            Text(
                "Uses the work of others",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 16.dp),
            )
            THIRD_PARTY.sortedBy { it.name.lowercase() }.forEach { item ->
                Column(Modifier.padding(vertical = 4.dp)) {
                    Text(item.name)
                    LinkText(item.license, item.url)
                }
            }
        }
    }
}

/** A link that opens in the browser; the app itself never goes online. */
@Composable
private fun LinkText(
    text: String,
    url: String,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    Text(
        text,
        color = MaterialTheme.colorScheme.primary,
        textDecoration = TextDecoration.Underline,
        // Without a browser there is nothing to open the link with.
        modifier = modifier.clickable { runCatching { uriHandler.openUri(url) } },
    )
}
