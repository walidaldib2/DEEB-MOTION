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
import androidx.compose.material3.Switch
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Timeline controls for selecting and editing individual text layers. */
@Composable
fun TimelineEditorPanel(
    layers: List<TimelineLayer>,
    playheadMs: Long,
    projectDurationMs: Long,
    onPlayheadChange: (Long) -> Unit,
    onAddTextLayer: (String) -> Unit,
    onUpdateLayer: (TimelineLayer) -> Unit
) {
    var draftText by remember { mutableStateOf("") }
    var selectedId by remember { mutableStateOf<String?>(null) }
    val selected = layers.firstOrNull { it.id == selectedId }
    val safeDuration = projectDurationMs.coerceAtLeast(1000L)

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("المخطط الزمني والطبقات", style = MaterialTheme.typography.titleMedium)
            Text("موضع التشغيل: ${"%.2f".format(playheadMs / 1000f)} ث")
            Slider(
                value = playheadMs.toFloat().coerceIn(0f, safeDuration.toFloat()),
                onValueChange = { onPlayheadChange(it.toLong()) },
                valueRange = 0f..safeDuration.toFloat()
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
            ) { Text("إضافة طبقة نص") }

            Text("المس طبقة لاختيارها وتحريرها", style = MaterialTheme.typography.labelMedium)
            if (layers.isEmpty()) {
                Text("لا توجد طبقات بعد.")
            } else {
                layers.forEachIndexed { index, layer ->
                    Button(
                        onClick = { selectedId = layer.id },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            (if (selectedId == layer.id) "✓ " else "") +
                                "${index + 1}. ${layer.name}  •  ${layer.startMs / 1000f}–${layer.endMs / 1000f} ث"
                        )
                    }
                }
            }

            if (selected != null) {
                Text("تحرير: ${selected.name}", style = MaterialTheme.typography.titleSmall)
                val localKeyframeTime = (playheadMs - selected.startMs).coerceIn(0L, selected.durationMs)
                val currentTransform = TimelineMath.transformAt(selected, playheadMs)
                fun updateTransformAtPlayhead(transform: MotionTransform) {
                    val frame = MotionKeyframe(
                        timeMs = localKeyframeTime,
                        x = transform.x.coerceIn(0f, 1f),
                        y = transform.y.coerceIn(0f, 1f),
                        scale = transform.scale.coerceIn(0.1f, 5f),
                        rotationDegrees = transform.rotationDegrees.coerceIn(-360f, 360f),
                        opacity = transform.opacity.coerceIn(0f, 1f)
                    )
                    val updatedFrames = (selected.keyframes.filterNot { it.timeMs == localKeyframeTime } + frame)
                        .sortedBy { it.timeMs }
                    onUpdateLayer(selected.copy(keyframes = updatedFrames))
                }
                Text("تحريك الطبقة عند المؤشر الحالي", style = MaterialTheme.typography.titleSmall)
                Text("الموضع الأفقي: ${(currentTransform.x * 100).toInt()}٪")
                Slider(
                    value = currentTransform.x,
                    onValueChange = { updateTransformAtPlayhead(currentTransform.copy(x = it)) },
                    valueRange = 0f..1f
                )
                Text("الموضع الرأسي: ${(currentTransform.y * 100).toInt()}٪")
                Slider(
                    value = currentTransform.y,
                    onValueChange = { updateTransformAtPlayhead(currentTransform.copy(y = it)) },
                    valueRange = 0f..1f
                )
                Text("الحجم: ${"%.2f".format(currentTransform.scale)}")
                Slider(
                    value = currentTransform.scale.coerceIn(0.1f, 5f),
                    onValueChange = { updateTransformAtPlayhead(currentTransform.copy(scale = it)) },
                    valueRange = 0.1f..5f
                )
                Text("الدوران: ${currentTransform.rotationDegrees.toInt()}°")
                Slider(
                    value = currentTransform.rotationDegrees.coerceIn(-180f, 180f),
                    onValueChange = { updateTransformAtPlayhead(currentTransform.copy(rotationDegrees = it)) },
                    valueRange = -180f..180f
                )
                Text("الشفافية: ${(currentTransform.opacity * 100).toInt()}٪")
                Slider(
                    value = currentTransform.opacity,
                    onValueChange = { updateTransformAtPlayhead(currentTransform.copy(opacity = it)) },
                    valueRange = 0f..1f
                )
                Text("نقاط الحركة: ${selected.keyframes.size}")
                if (selected.kind == LayerKind.TEXT) {
                    TextField(
                        value = selected.text.orEmpty(),
                        onValueChange = { onUpdateLayer(selected.copy(text = it)) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("محتوى النص") }
                    )
                    Text("حجم الخط: " + selected.textSizeSp.toInt())
                    Slider(value = selected.textSizeSp, onValueChange = {
                        onUpdateLayer(selected.copy(textSizeSp = it))
                    }, valueRange = 8f..80f)
                    Text("لون النص")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "أبيض" to android.graphics.Color.WHITE,
                            "ذهبي" to android.graphics.Color.rgb(212, 168, 63),
                            "أحمر" to android.graphics.Color.rgb(220, 45, 45),
                            "أسود" to android.graphics.Color.BLACK,
                            "أزرق" to android.graphics.Color.rgb(35, 105, 210)
                        ).forEach { (label, color) ->
                            FilterChip(selected = selected.textColor == color,
                                onClick = { onUpdateLayer(selected.copy(textColor = color)) },
                                label = { Text(label) })
                        }
                    }
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("خط عريض", modifier = Modifier.weight(1f))
                        Switch(checked = selected.textBold, onCheckedChange = {
                            onUpdateLayer(selected.copy(textBold = it))
                        })
                    }
                    Text("محاذاة النص")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            LayerTextAlignment.START to "بداية",
                            LayerTextAlignment.CENTER to "وسط",
                            LayerTextAlignment.END to "نهاية"
                        ).forEach { (alignment, label) ->
                            FilterChip(selected = selected.textAlignment == alignment,
                                onClick = { onUpdateLayer(selected.copy(textAlignment = alignment)) },
                                label = { Text(label) })
                        }
                    }
                    Text("نوع الخط")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            LayerFontFamily.SANS to "حديث",
                            LayerFontFamily.SERIF to "كلاسيكي",
                            LayerFontFamily.MONOSPACE to "ثابت"
                        ).forEach { (family, label) ->
                            FilterChip(selected = selected.fontFamily == family,
                                onClick = { onUpdateLayer(selected.copy(fontFamily = family)) },
                                label = { Text(label) })
                        }
                    }
                } else if (selected.kind == LayerKind.IMAGE) {
                    Text("طبقة صورة: يمكن تعديل موضعها وحجمها ودورانها وشفافيتها من عناصر التحكم أعلاه.")
                }
                Text("بداية الظهور: ${selected.startMs / 1000f} ث")
                Slider(
                    value = selected.startMs.toFloat().coerceIn(0f, (safeDuration - 1000L).toFloat()),
                    onValueChange = {
                        val start = it.toLong().coerceIn(0L, safeDuration - 1L)
                        val length = selected.durationMs.coerceAtMost(safeDuration - start).coerceAtLeast(1L)
                        onUpdateLayer(selected.copy(startMs = start, durationMs = length))
                    },
                    valueRange = 0f..(safeDuration - 1L).toFloat()
                )
                Text("مدة العرض: ${selected.durationMs / 1000f} ث")
                Slider(
                    value = selected.durationMs.toFloat().coerceIn(1f, (safeDuration - selected.startMs).coerceAtLeast(1L).toFloat()),
                    onValueChange = {
                        val maxLength = (safeDuration - selected.startMs).coerceAtLeast(1L)
                        onUpdateLayer(selected.copy(durationMs = it.toLong().coerceIn(1L, maxLength)))
                    },
                    valueRange = 1f..(safeDuration - selected.startMs).coerceAtLeast(1L).toFloat()
                )
                Text("منحنى الحركة")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    MotionEasing.values().forEach { easing ->
                        FilterChip(
                            selected = selected.easing == easing,
                            onClick = { onUpdateLayer(selected.copy(easing = easing)) },
                            label = { Text(when (easing) {
                                MotionEasing.LINEAR -> "خطي"
                                MotionEasing.EASE_IN -> "دخول"
                                MotionEasing.EASE_OUT -> "خروج"
                                MotionEasing.EASE_IN_OUT -> "ناعم"
                            }) }
                        )
                    }
                }
            }
        }
    }
}
