package dev.skroot.warden.feature.module

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.skroot.warden.contract.model.ModuleState
import dev.skroot.warden.ds.LocalWardenStatusColors
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.icon.extended.Update
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun InstalledCard(
    module: InstalledModuleUi,
    busy: Boolean,
    onWebUi: () -> Unit,
    onUpdate: () -> Unit,
    onUninstall: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    val descriptor = module.descriptor
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = descriptor.name,
                            modifier = Modifier.weight(1f, fill = false),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.size(6.dp))
                        StatusLabel(state = module.state)
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = metaLine("v${descriptor.version}", descriptor.author),
                        fontSize = 13.sp,
                        color = scheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (descriptor.description.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = descriptor.description,
                    fontSize = 13.sp,
                    color = scheme.onSurfaceVariantSummary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (descriptor.supportsWebUi) {
                    IconAction(
                        icon = Icons.Outlined.Language,
                        description = "打开 WebUI",
                        enabled = !busy,
                        onClick = onWebUi,
                    )
                }
                Spacer(Modifier.weight(1f))
                if (module.update != null) {
                    IconAction(
                        icon = MiuixIcons.Update,
                        description = "更新模块",
                        enabled = !busy,
                        tint = scheme.primary,
                        onClick = onUpdate,
                    )
                }
                IconAction(
                    icon = MiuixIcons.Delete,
                    description = "卸载模块",
                    enabled = !busy,
                    tint = scheme.error,
                    onClick = onUninstall,
                )
            }
        }
    }
}

@Composable
internal fun IconAction(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    tint: Color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    onClick: () -> Unit,
) {
    IconAction(
        painter = rememberVectorPainter(icon),
        description = description,
        enabled = enabled,
        tint = tint,
        onClick = onClick,
    )
}

@Composable
internal fun IconAction(
    painter: Painter,
    description: String,
    enabled: Boolean,
    tint: Color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painter,
            contentDescription = description,
            modifier = Modifier.size(20.dp),
            tint = if (enabled) tint else scheme.disabledOnSurface,
        )
    }
}


@Composable
internal fun StatusLabel(state: ModuleState) {
    val scheme = MiuixTheme.colorScheme
    val success = LocalWardenStatusColors.current.success
    val (label, color) = when (state) {
        ModuleState.RUNNING -> "运行中" to success
        ModuleState.ABNORMAL -> "异常" to scheme.error
        ModuleState.REMOVED_PENDING_REBOOT -> "待重启" to scheme.onSurfaceVariantSummary
        ModuleState.NOT_RUNNING -> "未运行" to scheme.onSurfaceVariantSummary
        ModuleState.UNKNOWN -> "未知" to scheme.onSurfaceVariantSummary
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.size(4.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = color,
        )
    }
}

internal fun metaLine(version: String, author: String): String =
    if (author.isBlank()) version else "$version · $author"

