package com.deeb.motion

import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors
import kotlinx.coroutines.delay
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import coil.compose.rememberAsyncImagePainter

private val Navy = Color(0xFF102B50)
private val Gold = Color(0xFFD4A83F)
private val Cream = Color(0xFFFFF5DF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { DeebMotionApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeebMotionApp() {
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var aspect by remember { mutableStateOf("TikTok / Reels / Shorts 9:16") }
    var customWidth by remember { mutableStateOf("1080") }
    var customHeight by remember { mutableStateOf("1920") }
    var dimensionsError by remember { mutableStateOf<String?>(null) }
    var duration by remember { mutableFloatStateOf(8f) }
    var timelineLayers by remember { mutableStateOf(emptyList<TimelineLayer>()) }
    var playheadMs by remember { mutableLongStateOf(0L) }
    var typing by remember { mutableStateOf(true) }
    var cinematic by remember { mutableStateOf(true) }
    var goldShine by remember { mutableStateOf(true) }
    var previewRunning by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("ارفع سلايد للبدء") }
    var exportProgress by remember { mutableIntStateOf(0) }
    var exporting by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val exportExecutor = remember { Executors.newSingleThreadExecutor() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            catch (_: SecurityException) { status = "مزود الملفات لا يدعم حفظ صلاحية الصورة بشكل دائم." }
            imageUri = uri
            previewRunning = false
            status = "تم تحميل السلايد. المعاينة تعرض التصميم كاملًا دون قص."
        }
    }
    val imageLayerPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Some document providers do not offer persistable permissions.
            }
            val index = timelineLayers.count { it.kind == LayerKind.IMAGE } + 1
            val layerDuration = (duration.toLong() * 1000L - playheadMs).coerceAtLeast(1000L)
            val imageLayer = TimelineLayer(
                id = java.util.UUID.randomUUID().toString(),
                name = "صورة $index",
                kind = LayerKind.IMAGE,
                startMs = playheadMs,
                durationMs = layerDuration,
                assetUri = uri.toString(),
                keyframes = listOf(
                    MotionKeyframe(0L, 0.5f, 0.5f),
                    MotionKeyframe(layerDuration, 0.5f, 0.5f)
                )
            )
            timelineLayers = timelineLayers + imageLayer
            status = "تمت إضافة الصورة كطبقة مستقلة."
        }
    }
    val saveVideo = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("video/mp4")) { destination ->
        val source = imageUri
        if (destination != null && source != null && !exporting) {
            exporting = true
            exportProgress = 0
            status = "جارٍ إنشاء ملف MP4..."
            val preset = if (aspect == "مخصص") VideoGeometry.custom(customWidth, customHeight) else VideoGeometry.preset(aspect)
            val dimensions = preset.width to preset.height
            exportExecutor.execute {
                try {
                    VideoExporter.export(context, source, destination, dimensions.first, dimensions.second, duration.toInt(), timelineLayers.toList()) { value ->
                        mainHandler.post { exportProgress = value }
                    }
                    mainHandler.post { exporting = false; status = "اكتمل تصدير MP4 بنجاح." }
                } catch (error: Exception) {
                    mainHandler.post { exporting = false; status = "فشل التصدير: ${error.message ?: "خطأ غير معروف"}" }
                }
            }
        }
    }
    val saveProject = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { destination ->
        if (destination != null) {
            try {
                val json = ProjectCodec.encode(imageUri?.toString().orEmpty(), aspect, customWidth, customHeight, duration, typing, cinematic, goldShine, timelineLayers)
                context.contentResolver.openOutputStream(destination)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    ?: throw java.io.IOException("تعذر الكتابة إلى ملف المشروع")
                status = "تم حفظ ملف المشروع بكل الطبقات والتوقيتات والإعدادات."
            } catch (error: Exception) { status = "تعذر حفظ المشروع: " + (error.message ?: "خطأ غير معروف") }
        }
    }
    val loadProject = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { projectUri ->
        if (projectUri != null) {
            try {
                val json = context.contentResolver.openInputStream(projectUri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: throw java.io.IOException("تعذر قراءة ملف المشروع")
                val project = ProjectCodec.decode(json)
                val restoredSource = project.sourceUri?.let(Uri::parse)
                val allUris = listOfNotNull(restoredSource) + project.layers.mapNotNull { it.assetUri?.let(Uri::parse) }
                allUris.forEach { uri -> try { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: SecurityException) { } }
                if (restoredSource != null) context.contentResolver.openInputStream(restoredSource)?.use { } ?: throw java.io.IOException("صورة السلايد الأصلية غير متاحة")
                project.layers.filter { it.kind == LayerKind.IMAGE }.forEach { layer ->
                    context.contentResolver.openInputStream(Uri.parse(layer.assetUri))?.use { } ?: throw java.io.IOException("الصورة التابعة للطبقة " + layer.name + " غير متاحة")
                }
                imageUri = restoredSource; aspect = project.aspect; customWidth = project.customWidth; customHeight = project.customHeight
                duration = project.durationSeconds; typing = project.typing; cinematic = project.cinematic; goldShine = project.goldShine
                timelineLayers = project.layers; playheadMs = 0L; previewRunning = false
                status = "تم استعادة المشروع والطبقات بنجاح."
            } catch (error: Exception) { status = "تعذر فتح المشروع: " + (error.message ?: "ملف غير صالح") }
        }
    }
    LaunchedEffect(previewRunning, duration) {
        if (previewRunning) {
            val totalDuration = duration.toLong() * 1000L
            var lastTick = System.nanoTime()
            while (previewRunning && playheadMs < totalDuration) {
                delay(16)
                val now = System.nanoTime()
                val elapsed = ((now - lastTick) / 1_000_000L).coerceAtLeast(1L)
                lastTick = now
                playheadMs = (playheadMs + elapsed).coerceAtMost(totalDuration)
            }
            if (playheadMs >= totalDuration) {
                previewRunning = false
                status = "انتهت معاينة الخط الزمني."
            }
        }
    }

    val transition = rememberInfiniteTransition(label = "cinematicPreview")
    val fade by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "softFade"
    )

    MaterialTheme(colorScheme = lightColorScheme(primary = Navy, secondary = Gold, background = Cream, surface = Color.White)) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text("DEEB MOTION", fontWeight = FontWeight.Black, color = Navy) },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Cream)
                )
            },
            containerColor = Cream
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("حوّل السلايد الثابت إلى فيديو متحرك", color = Navy, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    BoxWithConstraints(
                        Modifier.fillMaxWidth().height(330.dp).padding(12.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFEDE5D5)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (imageUri != null) {
                            Image(
                                painter = rememberAsyncImagePainter(imageUri),
                                contentDescription = "السلايد الأصلي",
                                modifier = Modifier.fillMaxSize().graphicsLayer {
                                    alpha = if (previewRunning && cinematic) fade else 1f
                                },
                                contentScale = ContentScale.Fit
                            )
                            timelineLayers
                                .filter { it.kind == LayerKind.IMAGE && it.isVisibleAt(playheadMs) }
                                .forEach { layer ->
                                    val transform = TimelineMath.transformAt(layer, playheadMs)
                                    Image(
                                        painter = rememberAsyncImagePainter(Uri.parse(layer.assetUri)),
                                        contentDescription = layer.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .width(maxWidth * 0.42f)
                                            .height(maxHeight * 0.42f)
                                            .align(Alignment.Center)
                                            .offset(
                                                x = maxWidth * (transform.x - 0.5f),
                                                y = maxHeight * (transform.y - 0.5f)
                                            )
                                            .graphicsLayer {
                                                scaleX = transform.scale
                                                scaleY = transform.scale
                                                rotationZ = transform.rotationDegrees
                                                alpha = transform.opacity
                                                transformOrigin = TransformOrigin.Center
                                            }
                                    )
                                }
                            timelineLayers
                                .filter { it.kind == LayerKind.TEXT && it.isVisibleAt(playheadMs) }
                                .forEach { layer ->
                                    val progress = TimelineMath.easedProgress(
                                        TimelineMath.progressAt(layer, playheadMs),
                                        layer.easing
                                    )
                                    val visibleText = if (layer.typewriter) {
                                        TimelineMath.revealedText(layer.text.orEmpty(), progress)
                                    } else {
                                        layer.text.orEmpty()
                                    }
                                    val transform = TimelineMath.transformAt(layer, playheadMs)
                                    if (visibleText.isNotEmpty()) {
                                        Text(
                                            text = visibleText,
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .offset(
                                                    x = maxWidth * (transform.x - 0.5f),
                                                    y = maxHeight * (transform.y - 0.5f)
                                                )
                                                .graphicsLayer {
                                                    scaleX = transform.scale
                                                    scaleY = transform.scale
                                                    rotationZ = transform.rotationDegrees
                                                    alpha = transform.opacity
                                                    transformOrigin = TransformOrigin.Center
                                                }
                                                .padding(18.dp),
                                            color = Color(layer.textColor),
                                            fontSize = layer.textSizeSp.sp,
                                            fontWeight = if (layer.textBold) FontWeight.Bold else FontWeight.Normal,
                                            fontFamily = when (layer.fontFamily) {
                                                LayerFontFamily.SANS -> FontFamily.SansSerif
                                                LayerFontFamily.SERIF -> FontFamily.Serif
                                                LayerFontFamily.MONOSPACE -> FontFamily.Monospace
                                            },
                                            textAlign = when (layer.textAlignment) {
                                                LayerTextAlignment.START -> TextAlign.Start
                                                LayerTextAlignment.CENTER -> TextAlign.Center
                                                LayerTextAlignment.END -> TextAlign.End
                                            }
                                        )
                                    }
                                }
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("＋", fontSize = 48.sp, color = Gold)
                                Text("ارفع صورة السلايد", color = Navy, fontWeight = FontWeight.Bold)
                                Text("لن يتم قص الصورة أو تغيير نسبها", color = Color.DarkGray, fontSize = 12.sp)
                            }
                        }
                    }
                }
                Button(onClick = { picker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (imageUri == null) "اختيار سلايد من الهاتف" else "تغيير السلايد")
                }
                OutlinedButton(
                    onClick = { imageLayerPicker.launch(arrayOf("image/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = imageUri != null
                ) { Text("إضافة صورة كطبقة مستقلة") }
                SectionTitle("ملفات المشروع")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { saveProject.launch("DEEB-MOTION-project.json") }, modifier = Modifier.weight(1f), enabled = imageUri != null) { Text("حفظ المشروع") }
                    OutlinedButton(onClick = { loadProject.launch(arrayOf("application/json", "text/json", "*/*")) }, modifier = Modifier.weight(1f)) { Text("فتح مشروع") }
                }
                Text("ملف JSON يحفظ إعدادات الفيديو والطبقات والتوقيتات. احتفظ بالصور الأصلية في أماكنها حتى يمكن استعادتها.")
                SectionTitle("مقاس الفيديو والمنصة")
                Text("مقاسات جاهزة للنشر، أو أدخل أي أبعاد تريدها.", color = Color.DarkGray, fontSize = 12.sp)
                VideoGeometry.publishingPresets.chunked(2).forEach { rowPresets ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowPresets.forEach { preset ->
                            FilterChip(modifier = Modifier.weight(1f), selected = aspect == preset.first, onClick = { aspect = preset.first }, label = { Text(preset.first, fontSize = 11.sp) })
                        }
                    }
                }
                FilterChip(selected = aspect == "مخصص", onClick = { aspect = "مخصص" }, label = { Text("مقاس مخصص") })
                if (aspect == "مخصص") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = customWidth, onValueChange = { customWidth = it.filter(Char::isDigit) }, modifier = Modifier.weight(1f), label = { Text("العرض بالبكسل") }, singleLine = true)
                        OutlinedTextField(value = customHeight, onValueChange = { customHeight = it.filter(Char::isDigit) }, modifier = Modifier.weight(1f), label = { Text("الارتفاع بالبكسل") }, singleLine = true)
                    }
                    Text("الأبعاد الزوجية من 2 إلى 8192 بكسل لكل جانب.", color = Color.Gray, fontSize = 11.sp)
                }
                SectionTitle("التأثيرات")
                SettingSwitch("كتابة النص تدريجيًا من اليمين لليسار", typing) { typing = it }
                SettingSwitch("حركة سينمائية هادئة للصورة", cinematic) { cinematic = it }
                SettingSwitch("لمعة ذهبية وانتقالات", goldShine) { goldShine = it }
                SectionTitle("مدة الفيديو")
                Text("${duration.toInt()} ثوانٍ", color = Navy, fontWeight = FontWeight.Bold)
                Slider(value = duration, onValueChange = { duration = it }, valueRange = 4f..30f)
                TimelineEditorPanel(
                    layers = timelineLayers,
                    playheadMs = playheadMs,
                    projectDurationMs = duration.toLong() * 1000L,
                    onPlayheadChange = { playheadMs = it },
                    onUpdateLayer = { updated ->
                        timelineLayers = timelineLayers.map { if (it.id == updated.id) updated else it }
                    },
                    onAddTextLayer = { value ->
                        val index = timelineLayers.count { it.kind == LayerKind.TEXT } + 1
                        val layer = TimelineLayer(
                            id = java.util.UUID.randomUUID().toString(),
                            name = "نص $index",
                            kind = LayerKind.TEXT,
                            startMs = playheadMs,
                            durationMs = (duration.toLong() * 1000L - playheadMs).coerceAtLeast(1000L),
                            text = value,
                            typewriter = typing,
                            rtl = true,
                            easing = MotionEasing.EASE_IN_OUT
                        )
                        timelineLayers = timelineLayers + layer
                    }
                )
                OutlinedButton(
                    onClick = {
                        if (previewRunning) {
                            previewRunning = false
                            status = "تم إيقاف المعاينة."
                        } else {
                            if (playheadMs >= duration.toLong() * 1000L) playheadMs = 0L
                            previewRunning = true
                            status = "تشغيل معاينة الخط الزمني."
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = imageUri != null
                ) { Text(if (previewRunning) "إيقاف معاينة الحركة" else "تشغيل معاينة الحركة") }
                Button(onClick = { val check = runCatching { if (aspect == "مخصص") VideoGeometry.custom(customWidth, customHeight) else VideoGeometry.preset(aspect) }; if (check.isSuccess) saveVideo.launch("DEEB-MOTION.mp4") else status = check.exceptionOrNull()?.message ?: "أبعاد غير صالحة" }, modifier = Modifier.fillMaxWidth(), enabled = imageUri != null && !exporting) {
                    Text(if (exporting) "جارٍ التصدير $exportProgress%" else "تصدير فيديو MP4")
                }
                if (exporting) LinearProgressIndicator(progress = { exportProgress / 100f }, modifier = Modifier.fillMaxWidth())
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEFC8))) {
                    Text(status, modifier = Modifier.padding(14.dp), color = Navy)
                }
                Text(
                    "التصدير الحالي: فيديو MP4 بترميز H.264، مع احتواء السلايد كاملًا داخل الإطار دون قص. فصل العناصر وOCR العربي ما زالا قيد التطوير.",
                    color = Color.DarkGray,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = Navy, fontWeight = FontWeight.Bold, fontSize = 17.sp)
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = Navy, fontSize = 14.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
