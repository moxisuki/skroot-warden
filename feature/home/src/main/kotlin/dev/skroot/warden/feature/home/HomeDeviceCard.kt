package dev.skroot.warden.feature.home

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.skroot.warden.contract.model.SystemStatus
import dev.skroot.warden.ds.LocalWardenStatusColors
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun DeviceSystemCard(status: SystemStatus?) {
    val scheme = MiuixTheme.colorScheme
    val (selinuxText, selinuxOk) = when (status?.selinuxMode) {
        0 -> "宽容模式" to false
        null -> "未知" to null
        else -> "严格模式" to true
    }
    val (seccompText, seccompOk) = when (status?.seccompMode) {
        2 -> "过滤模式" to true
        1 -> "严格模式" to false
        0 -> "未开启" to false
        else -> "未知" to null
    }
    val adbEnabled = status?.adbEnabled
    val adbText = when (adbEnabled) {
        true -> "已开启"
        false -> "未开启"
        null -> "未知"
    }
    val adbOk = adbEnabled?.let { !it }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "设备与系统",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DeviceCell(
                    label = "机型",
                    value = Build.MODEL.orEmpty().ifEmpty { "—" },
                    modifier = Modifier.weight(1f),
                )
                DeviceCell(
                    label = "系统",
                    value = "Android ${Build.VERSION.RELEASE}",
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DeviceCell(
                    label = "内核",
                    value = System.getProperty("os.version") ?: "—",
                    modifier = Modifier.weight(1f),
                    mono = true,
                )
                DeviceCell(
                    label = "ABI",
                    value = Build.SUPPORTED_ABIS.firstOrNull() ?: "—",
                    modifier = Modifier.weight(1f),
                    mono = true,
                )
            }
            Spacer(Modifier.height(14.dp))
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                StatusCell(
                    label = "SELinux",
                    value = selinuxText,
                    ok = selinuxOk,
                    modifier = Modifier.weight(1f),
                )
                StatusCell(
                    label = "Seccomp",
                    value = seccompText,
                    ok = seccompOk,
                    modifier = Modifier.weight(1f),
                )
                StatusCell(
                    label = "ADB",
                    value = adbText,
                    ok = adbOk,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
internal fun DeviceCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    mono: Boolean = false,
) {
    val scheme = MiuixTheme.colorScheme
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = scheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = 13.sp,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun StatusCell(
    label: String,
    value: String,
    ok: Boolean?,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val statusColors = LocalWardenStatusColors.current
    val color = when (ok) {
        true -> statusColors.success
        false -> scheme.error
        null -> scheme.onSurfaceVariantSummary
    }
    Column(modifier = modifier) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = scheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(color = color, shape = CircleShape),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = value,
                fontSize = 12.sp,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
