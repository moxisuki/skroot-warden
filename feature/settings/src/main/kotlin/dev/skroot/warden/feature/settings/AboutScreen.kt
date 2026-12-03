package dev.skroot.warden.feature.settings

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun AboutScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scheme = MiuixTheme.colorScheme
    var showLicenses by remember { mutableStateOf(false) }

    val packageInfo = remember(context) { loadPackageInfo(context) }
    val versionName = packageInfo?.versionName ?: "—"
    val versionCode = packageInfo?.let {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            it.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            it.versionCode.toLong()
        }
    } ?: 0L

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(scheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "W",
                        fontSize = 30.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onPrimaryContainer,
                    )
                }
                Spacer(Modifier.size(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SKRoot Warden",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "v$versionName ($versionCode)",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = scheme.onSurfaceVariantSummary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "SKRoot 环境管理端",
                        style = MiuixTheme.textStyles.footnote1,
                        color = scheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        SmallTitle("项目")
        Card(modifier = Modifier.fillMaxWidth()) {
            SettingsArrowRow(
                title = "SKRoot 上游项目",
                summary = "abcz316/SKRoot-linuxKernelRoot",
                onClick = { openUrl(context, SKROOT_REPO) },
            )
            HorizontalDivider()
            SettingsArrowRow(
                title = "GitHub 仓库",
                summary = "moxisuki/skroot-warden",
                onClick = { openUrl(context, WARDEN_REPO) },
            )
        }

        SmallTitle("开源")
        Card(modifier = Modifier.fillMaxWidth()) {
            SettingsArrowRow(
                title = "开源许可",
                summary = "Miuix · Compose · Hilt · Kotlin",
                onClick = { showLicenses = true },
            )
        }

        Spacer(Modifier.height(112.dp))
    }

    if (showLicenses) {
        LicenseDialog(onDismiss = { showLicenses = false })
    }
}

@Composable
private fun LicenseDialog(onDismiss: () -> Unit) {
    val scheme = MiuixTheme.colorScheme
    WindowDialog(
        show = true,
        title = "开源许可",
        summary = "主要依赖与许可证",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                LICENSES.forEachIndexed { index, (name, license) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = name,
                            modifier = Modifier.weight(1f),
                            style = MiuixTheme.textStyles.body2,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = license,
                            fontSize = 12.sp,
                            color = scheme.onSurfaceVariantSummary,
                        )
                    }
                    if (index != LICENSES.lastIndex) HorizontalDivider()
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "各组件版权归其作者所有。",
                    style = MiuixTheme.textStyles.footnote2,
                    color = scheme.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.height(16.dp))
            TextButton(
                text = "关闭",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun loadPackageInfo(context: Context): PackageInfo? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.PackageInfoFlags.of(0),
        )
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(context.packageName, 0)
    }
}.getOrNull()

private fun openUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, "无法打开链接", Toast.LENGTH_SHORT).show() }
}

private const val SKROOT_REPO = "https://github.com/abcz316/SKRoot-linuxKernelRoot"
private const val WARDEN_REPO = "https://github.com/moxisuki/skroot-warden"

private val LICENSES = listOf(
    "Miuix" to "Apache-2.0",
    "Jetpack Compose / AndroidX" to "Apache-2.0",
    "Hilt / Dagger" to "Apache-2.0",
    "Kotlin / kotlinx.coroutines" to "Apache-2.0",
    "smali / dexlib2" to "BSD-3-Clause",
    "Android apksig" to "Apache-2.0",
    "SKRoot SDK" to "上游项目许可",
)
