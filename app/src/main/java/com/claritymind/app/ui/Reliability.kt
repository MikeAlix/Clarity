package com.claritymind.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Short manufacturer-specific hints. Names of the menu items differ between ROM versions,
 * so the wording is intentionally generic.
 */
@Composable
fun OemHintsList(modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OemHintRow(
            title = "Xiaomi / Redmi / POCO",
            text = "«Автозапуск» → Clarity; «Батарея» → «Без ограничений»",
        )
        OemHintRow(
            title = "Huawei / Honor",
            text = "«Запуск приложений» → Clarity вручную; «Батарея» → не ограничивать",
        )
        OemHintRow(
            title = "Samsung",
            text = "«Батарея» → «Ограничения фоновой работы» → «Не ограничивать»",
        )
        OemHintRow(
            title = "OPPO / vivo / realme / OnePlus",
            text = "«Автозапуск» и «Фоновая активность» → разрешить",
        )
    }
}

@Composable
private fun OemHintRow(title: String, text: String) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun ReliabilityOnboardingDialog(
    onDismiss: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Notifications,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = "Чтобы напоминания не пропадали",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "Android и прошивки Xiaomi, Huawei, Samsung и других производителей могут задерживать фоновые уведомления или «усыплять» приложение.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Чтобы вопросы приходили вовремя:",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "1. Разреши уведомления.\n" +
                        "2. Включи автозапуск для Clarity.\n" +
                        "3. Выбери для батареи «Без ограничений» или «Не оптимизировать».",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Где искать на разных прошивках:",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                OemHintsList()
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Названия пунктов зависят от версии прошивки.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Понятно")
            }
        },
        dismissButton = {
            TextButton(onClick = onOpenAppSettings) {
                Text("Настройки")
            }
        },
    )
}

@Composable
fun ReliabilityCard(
    onOpenAppSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ClarityCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Notifications,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Чтобы напоминания не пропадали",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            text = "Android и прошивки могут задерживать фоновые вопросы. Если уведомления приходят с опозданием или не приходят, проверь настройки:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        Spacer(Modifier.height(12.dp))
        OemHintsList()
        Text(
            text = "Названия пунктов зависят от версии прошивки. В настройках приложения ищи разделы «Батарея» и «Автозапуск».",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onOpenAppSettings,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Открыть настройки приложения")
        }
    }
}
