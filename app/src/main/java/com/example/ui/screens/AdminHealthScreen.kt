package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.Formatters
import com.example.data.AppPreferences
import com.example.data.ErrorLogEntity
import com.example.data.ServiceHealthReport
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalAjmeriColors

@Composable
fun AdminHealthScreen(
    preferences: AppPreferences,
    healthReport: ServiceHealthReport,
    isChecking: Boolean,
    errorLogs: List<ErrorLogEntity>,
    onRunHealthCheck: () -> Unit,
    onSetRateLimit: (Int) -> Unit,
    onSetTimeoutSeconds: (Int) -> Unit,
    onSetMaxConcurrent: (Int) -> Unit,
    onSetMaxFileSizeMb: (Int) -> Unit,
    onSaveBackendUrl: (String) -> Boolean,
    onClearErrorLogs: () -> Unit,
    exportLogsJson: () -> String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val extras = LocalAjmeriColors.current
    var backendInput by remember(preferences.authorizedBackendUrl) { mutableStateOf(preferences.authorizedBackendUrl) }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Admin & Service Health", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Ajmeri Downloader v10.0.0 · Diagnostics Console", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StatusPill("SSRF ON", extras.success)
            Spacer(Modifier.width(8.dp))
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Health Monitor Card
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Service Health Monitor", style = MaterialTheme.typography.titleMedium)
                            Button(
                                onClick = onRunHealthCheck,
                                enabled = !isChecking,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("run_health_check_button")
                            ) {
                                if (isChecking) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                } else {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Check")
                            }
                        }

                        Text(
                            text = healthReport.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricPill("NET", "${healthReport.networkTransport}", healthReport.isOnline, Modifier.weight(1f))
                            MetricPill("DNS", if (healthReport.dnsCheckPassed) "${healthReport.dnsLatencyMs}ms" else "FAIL", healthReport.dnsCheckPassed, Modifier.weight(1f))
                            MetricPill("TLS", if (healthReport.tlsReady) "1.2/1.3" else "WARN", healthReport.tlsReady, Modifier.weight(1f))
                        }

                        val usedFraction = if (healthReport.totalStorageBytes > 0L) {
                            1f - (healthReport.freeStorageBytes.toFloat() / healthReport.totalStorageBytes.toFloat())
                        } else 0f
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Storage Free", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "${Formatters.formatBytes(healthReport.freeStorageBytes)} / ${Formatters.formatBytes(healthReport.totalStorageBytes)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extras.cyanAccent
                                )
                            }
                            LinearProgressIndicator(
                                progress = { usedFraction.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = if (usedFraction > 0.9f) MaterialTheme.colorScheme.error else extras.cyanAccent
                            )
                        }

                        Text(
                            text = "Rate Limit Bucket: ${healthReport.rateLimitRemaining}/${healthReport.rateLimitMax} remaining this min · Active transfers: ${healthReport.activeConnections}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // API Configuration & Rate Limiting
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = extras.cyanAccent)
                            Text("API Config & Rate Limiting", style = MaterialTheme.typography.titleMedium)
                        }

                        SliderSetting(
                            label = "Rate Limit (requests/min)",
                            valueText = "${preferences.rateLimitPerMinute}/min",
                            value = preferences.rateLimitPerMinute.toFloat(),
                            range = 5f..120f,
                            onChange = { onSetRateLimit(it.toInt()) }
                        )
                        SliderSetting(
                            label = "Request Timeout",
                            valueText = "${preferences.timeoutSeconds}s",
                            value = preferences.timeoutSeconds.toFloat(),
                            range = 10f..90f,
                            onChange = { onSetTimeoutSeconds(it.toInt()) }
                        )
                        SliderSetting(
                            label = "Max File Size Cap",
                            valueText = "${preferences.maxFileSizeMb} MB",
                            value = preferences.maxFileSizeMb.toFloat(),
                            range = 32f..2048f,
                            onChange = { onSetMaxFileSizeMb(it.toInt()) }
                        )
                        SliderSetting(
                            label = "Max Concurrent (when Sequential OFF)",
                            valueText = "${preferences.maxConcurrentDownloads}",
                            value = preferences.maxConcurrentDownloads.toFloat(),
                            range = 1f..3f,
                            steps = 1,
                            onChange = { onSetMaxConcurrent(it.toInt()) }
                        )

                        OutlinedTextField(
                            value = backendInput,
                            onValueChange = { backendInput = it },
                            label = { Text("Optional Authorized HTTPS Backend URL") },
                            placeholder = { Text("https://api.yourdomain.com/v1") },
                            supportingText = { Text("Store private platform API keys strictly on your backend server — never inside the APK.") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_backend_url_input")
                        )
                        Button(
                            onClick = { onSaveBackendUrl(backendInput) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("save_backend_url_button")
                        ) {
                            Text("Validate & Save Endpoint")
                        }
                    }
                }
            }

            // Sanitized Error Logs
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sanitized Error Logs (${errorLogs.size})", style = MaterialTheme.typography.titleMedium)
                    Row {
                        IconButton(
                            onClick = {
                                val json = exportLogsJson()
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(Intent.EXTRA_TEXT, json)
                                }
                                context.startActivity(Intent.createChooser(intent, "Export Sanitized Logs"))
                            },
                            enabled = errorLogs.isNotEmpty()
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Export logs")
                        }
                        IconButton(
                            onClick = onClearErrorLogs,
                            enabled = errorLogs.isNotEmpty(),
                            modifier = Modifier.testTag("clear_error_logs_button")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear logs")
                        }
                    }
                }
            }

            if (errorLogs.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = extras.success)
                            Text("No errors logged. Diagnostics exclude query tokens and private URLs.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            } else {
                items(errorLogs, key = { it.id }) { log ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = extras.warning, modifier = Modifier.size(16.dp))
                                    StatusPill(log.errorCode, extras.warning)
                                    StatusPill(log.category, extras.cyanAccent)
                                }
                                Text(Formatters.formatTimestamp(log.timestamp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(log.summary, style = MaterialTheme.typography.bodySmall)
                            Text(log.redactedHost, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun MetricPill(label: String, value: String, ok: Boolean, modifier: Modifier = Modifier) {
    val extras = LocalAjmeriColors.current
    GlassCard(
        modifier = modifier,
        borderColor = (if (ok) extras.success else MaterialTheme.colorScheme.error).copy(alpha = 0.5f)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                style = MaterialTheme.typography.titleSmall,
                color = if (ok) extras.success else MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun SliderSetting(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = LocalAjmeriColors.current.cyanAccent)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
    }
}
