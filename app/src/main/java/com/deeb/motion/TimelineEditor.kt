package com.deeb.motion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * First usable timeline controls. State remains owned by the screen so preview
 * and export can consume the same project model.
 */
@Composable
fun TimelineEditorPanel(
    layers: List<TimelineLayer>,
    playheadMs: Long,
    projectDurationMs: Long,
    onPlayheadChange: (Long) -> Unit,
    onAddTextLayer: (String) -> Unit
) {
    var draftText by remember { mutableStateOf("") }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("المخطط الزمني والطبقات", style = MaterialTheme.typography.titleMedium)
            Text("موضع التشغيل: ${playheadMs / 1000f} ث")
            Slider(
                value = playheadMs.toFloat().coerceIn(0f, projectDurationMs.toFloat()),
                onValueChange = { onPlayheadChange(it.toLong()) },
                valueRange = 0f..projectDurationMs.toFloat()
            )
            TextField(
                value = draftText,
                onValueChange = { draftText = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("نص الطبقة الجديدة") },
                placeholder = { Text("اكتب العنوان أو الجملة") },
                singleLine = false
            )
            Button(
                onClick = {
                    val value = draftText.trim()
                    if (value.isNotEmpty()) {
                        onAddTextLayer(value)
                        draftText = ""
                    }
                },
                enabled = draftText.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("إضافة طبقة نص")
            }
            if (layers.isEmpty()) {
                Text("لا توجد طبقات بعد. أضف طبقة نص لبدء بناء الحركة.")
            } else {
                layers.forEachIndexed { index, layer ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${index + 1}. ${layer.name}")
                        Text("${layer.startMs / 1000f}–${layer.endMs / 1000f} ث")
                    }
                    if (layer.kind == LayerKind.TEXT && layer.typewriter) {
                        Text("كتابة تدريجية من اليمين لليسار", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
