package com.nucmed.caselib.ui

import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Check
import androidx.compose.animation.AnimatedContent
import com.nucmed.caselib.data.inOrder
import androidx.compose.foundation.layout.heightIn
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.nucmed.caselib.LibraryViewModel
import com.nucmed.caselib.data.ImageEntity
import com.nucmed.caselib.data.categoryList
import com.nucmed.caselib.data.patientLine
import com.nucmed.caselib.data.tagList
import kotlinx.coroutines.launch
import java.io.File

private val STUDY_LABELS = listOf("Baseline", "Interim", "Restaging", "Follow-up", "Post-therapy", "Pre-therapy")

private data class StudyGroup(val label: String, val date: Long, val ids: List<Long>, val note: String)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CaseDetailScreen(
    vm: LibraryViewModel,
    caseId: Long,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onCamera: (caseId: Long, label: String, date: Long, note: String) -> Unit,
    onAnnotate: (Long) -> Unit,
    onView: (Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val flow = remember(caseId) { vm.observeCase(caseId) }
    val data by flow.collectAsStateWithLifecycle(initialValue = null)

    var menu by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var confirmDeleteCase by remember { mutableStateOf(false) }
    var confirmDeleteImage by remember { mutableStateOf<ImageEntity?>(null) }
    var pending by remember { mutableStateOf<Triple<String, Long, String>?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { uris ->
        val p = pending
        if (p != null && uris.isNotEmpty()) vm.addImagesFromUris(caseId, uris, p.first, p.second, p.third)
    }

    val c = data
    if (c == null) {
        Box(Modifier.fillMaxSize().background(Bg))
        return
    }
    val e = c.item
    // Arranged order (same order as the PPT)
    val images = c.images.inOrder()
    val pager = rememberPagerState(pageCount = { images.size })
    val current = images.getOrNull(pager.currentPage.coerceAtMost((images.size - 1).coerceAtLeast(0)))

    var arranging by remember { mutableStateOf(false) }

    // Follow-up timeline: studies newest first, whatever order the images are arranged in
    val groups = remember(images) {
        images.groupBy { it.studyLabel to fmtDate(it.studyDate) }.values
            .map { list -> StudyGroup(list.first().studyLabel, list.first().studyDate, list.map { it.id }, list.firstOrNull { it.note.isNotBlank() }?.note ?: "") }
            .sortedByDescending { it.date }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(CardBg)
            .verticalScroll(rememberScrollState())
    ) {
        // ---------- Image header ----------
        Box(
            Modifier
                .fillMaxWidth()
                .height(360.dp)
                .background(Dark)
        ) {
            if (images.isEmpty()) {
                Column(
                    Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Image, null, tint = Muted, modifier = Modifier.size(40.dp))
                    Text("No images yet", color = Color(0xFFC5CCD8))
                    Button(
                        onClick = { showAdd = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Fill, contentColor = OnNavy),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("Add first study") }
                }
            } else {
                HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                    AsyncImage(
                        model = File(images[page].path),
                        contentDescription = images[page].studyLabel,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 64.dp, bottom = 28.dp)
                            .clickable { onView(images[page].id) }
                    )
                }
                current?.let { cur ->
                    Text(
                        "${cur.studyLabel} · ${fmtDate(cur.studyDate)}",
                        color = Color.White,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 16.dp, bottom = 30.dp)
                            .background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    "${pager.currentPage + 1} / ${images.size}",
                    color = Color(0xFFC5CCD8),
                    fontSize = 14.sp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 30.dp)
                        .background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack)
                Spacer(Modifier.weight(1f))
                if (current != null) {
                    GlassIconButton(Icons.Outlined.Edit, "Annotate image") { onAnnotate(current.id) }
                    Spacer(Modifier.width(8.dp))
                }
                GlassIconButton(Icons.Outlined.Share, "Share case") { shareCase(context, c) }
                Spacer(Modifier.width(8.dp))
                Box {
                    GlassIconButton(Icons.Outlined.MoreVert, "More options") { menu = true }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Edit case details") }, onClick = { menu = false; onEdit(e.id) })
                        if (current != null && current.originalPath != null) {
                            DropdownMenuItem(
                                text = { Text("Restore original image") },
                                onClick = { menu = false; vm.revertImage(current) })
                        }
                        if (current != null) {
                            DropdownMenuItem(
                                text = { Text("Delete this image") },
                                onClick = { menu = false; confirmDeleteImage = current })
                        }
                        DropdownMenuItem(
                            text = { Text("Delete case", color = MaterialTheme.colorScheme.error) },
                            onClick = { menu = false; confirmDeleteCase = true })
                    }
                }
            }
        }

        // ---------- Details sheet ----------
        Column(
            Modifier
                .offset(y = (-20).dp)
                .background(CardBg, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    e.categoryList().forEach { CategoryPill(it) }
                }
                if (e.patientName.isNotBlank()) {
                    Text(e.patientLine(), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Navy)
                    Text(e.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Teal)
                    val sub = listOf(e.modality, fmtDate(e.caseDate)).filter { it.isNotBlank() }.joinToString(" · ")
                    Text(sub, fontSize = 14.sp, color = Muted)
                } else {
                    Text(e.title.ifBlank { "Untitled case" }, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Navy)
                    val sub = listOf(e.patientInfo, e.modality, fmtDate(e.caseDate)).filter { it.isNotBlank() }
                        .joinToString(" · ")
                    Text(sub, fontSize = 14.sp, color = Muted)
                }
            }

            if (e.description.isNotBlank()) {
                Text(e.description, fontSize = 15.sp, lineHeight = 22.sp, color = Ink)
            }

            val tags = e.tagList()
            if (tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tags.forEach { t ->
                        Text(
                            "#$t", fontSize = 14.sp, color = Ink,
                            modifier = Modifier
                                .border(1.dp, Line, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (images.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Images (${images.size})", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Navy,
                        modifier = Modifier.weight(1f))
                    TextButton(onClick = { arranging = !arranging }) {
                        Icon(if (arranging) Icons.Outlined.Check else Icons.Outlined.SwapVert, null, Modifier.size(16.dp))
                        Text(if (arranging) "  Done" else "  Arrange", fontWeight = FontWeight.SemiBold)
                    }
                }
                AnimatedContent(targetState = arranging, label = "arrange") { arrangeNow ->
                  if (arrangeNow) {
                    // Reorder and delete; the PPT uses exactly this order
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        images.forEachIndexed { idx, img ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .background(Bg, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("${idx + 1}", fontWeight = FontWeight.SemiBold, color = Muted, fontSize = 14.sp)
                                AsyncImage(
                                    model = File(img.path),
                                    contentDescription = img.studyLabel,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(Dark)
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(img.studyLabel, fontWeight = FontWeight.SemiBold, color = Navy, fontSize = 14.sp, maxLines = 1)
                                    Text(fmtDate(img.studyDate), color = Muted, fontSize = 14.sp, maxLines = 1)
                                }
                                IconButton(onClick = { vm.moveImage(caseId, img.id, -1) }, enabled = idx > 0) {
                                    Icon(Icons.Outlined.KeyboardArrowUp, "Move up", tint = if (idx > 0) Navy else Line)
                                }
                                IconButton(onClick = { vm.moveImage(caseId, img.id, +1) }, enabled = idx < images.lastIndex) {
                                    Icon(Icons.Outlined.KeyboardArrowDown, "Move down", tint = if (idx < images.lastIndex) Navy else Line)
                                }
                                IconButton(onClick = { confirmDeleteImage = img }) {
                                    Icon(Icons.Outlined.DeleteOutline, "Delete image", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        Text("The presentation uses this order.", fontSize = 14.sp, color = Muted)
                    }
                  } else {
                   Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    images.forEachIndexed { idx, img ->
                        val active = idx == pager.currentPage
                        Box(
                            Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Dark)
                                .border(
                                    if (active) 2.dp else 0.dp,
                                    if (active) Teal else Color.Transparent,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { scope.launch { pager.animateScrollToPage(idx) } }
                        ) {
                            AsyncImage(
                                model = File(img.path),
                                contentDescription = img.studyLabel,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (img.originalPath != null) {
                                Box(
                                    Modifier
                                        .align(Alignment.TopStart)
                                        .padding(5.dp)
                                        .size(8.dp)
                                        .background(Amber, CircleShape)
                                )
                            }
                            Box(
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                                    .size(28.dp)
                                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                    .clickable { onAnnotate(img.id) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Edit, "Annotate ${img.studyLabel}", tint = Color.White, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("● = edited", fontSize = 13.sp, color = Muted, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onAnnotate(images.first().id) }) {
                        Icon(Icons.Outlined.Edit, null, Modifier.size(16.dp))
                        Text("  Annotate all", fontWeight = FontWeight.SemiBold)
                    }
                }
                   }
                  }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Follow-up timeline", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Navy,
                    modifier = Modifier.weight(1f))
                TextButton(onClick = { showAdd = true }) { Text("+ Add study", fontWeight = FontWeight.SemiBold) }
            }

            if (groups.isEmpty()) {
                Text("Add baseline and follow-up studies to see the timeline.", fontSize = 14.sp, color = Muted)
            }
            Column {
                groups.forEachIndexed { gi, g ->
                    val firstIndex = images.indexOfFirst { it.id in g.ids }.coerceAtLeast(0)
                    val active = current != null && current.id in g.ids
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { scope.launch { pager.animateScrollToPage(firstIndex) } }
                            .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            Modifier.width(14.dp).fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                Modifier
                                    .padding(top = 4.dp)
                                    .size(12.dp)
                                    .background(if (active) Teal else CardBg, CircleShape)
                                    .border(2.dp, Teal, CircleShape)
                            )
                            if (gi < groups.lastIndex) {
                                Box(Modifier.width(2.dp).weight(1f).background(Line))
                            }
                        }
                        Column(Modifier.weight(1f).padding(bottom = 16.dp)) {
                            Text(g.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Navy)
                            Text(
                                "${fmtDate(g.date)} · ${g.ids.size} image${if (g.ids.size == 1) "" else "s"}",
                                fontSize = 14.sp, color = Muted
                            )
                            if (g.note.isNotBlank()) Text(g.note, fontSize = 14.sp, color = Ink)
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { shareCase(context, c) },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Line),
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp)
                ) { Text("Share case", color = Navy, fontWeight = FontWeight.SemiBold) }
                Button(
                    onClick = { showAdd = true },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Fill, contentColor = OnNavy),
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp)
                ) { Text("Add study", fontWeight = FontWeight.SemiBold) }
            }
        }
    }

    if (showAdd) {
        AddStudyDialog(
            onDismiss = { showAdd = false },
            onCamera = { label, date, note -> showAdd = false; onCamera(caseId, label, date, note) },
            onGallery = { label, date, note ->
                showAdd = false
                pending = Triple(label, date, note)
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )
    }



    if (confirmDeleteCase) {
        AlertDialog(
            onDismissRequest = { confirmDeleteCase = false },
            title = { Text("Delete this case?") },
            text = { Text("The case and all ${images.size} images will be removed from this phone.") },
            confirmButton = {
                TextButton(onClick = { confirmDeleteCase = false; vm.deleteCase(e); onBack() }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteCase = false }) { Text("Cancel") } }
        )
    }

    confirmDeleteImage?.let { img ->
        AlertDialog(
            onDismissRequest = { confirmDeleteImage = null },
            title = { Text("Delete this image?") },
            confirmButton = {
                TextButton(onClick = { confirmDeleteImage = null; vm.deleteImage(img) }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteImage = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AddStudyDialog(
    onDismiss: () -> Unit,
    onCamera: (String, Long, String) -> Unit,
    onGallery: (String, Long, String) -> Unit
) {
    var label by remember { mutableStateOf("Follow-up") }
    var date by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var note by remember { mutableStateOf("") }
    var pickDate by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add study") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label, onValueChange = { label = it },
                    label = { Text("Study") }, singleLine = true,
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    STUDY_LABELS.forEach { s ->
                        AssistChip(onClick = { label = s }, label = { Text(s, fontSize = 14.sp) })
                    }
                }
                OutlinedButton(onClick = { pickDate = true }, shape = RoundedCornerShape(12.dp)) {
                    Text("Study date: ${fmtDate(date)}")
                }
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text("Note (e.g. SUVmax 6.1, PMR)") },
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onCamera(label.ifBlank { "Study" }, date, note.trim()) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Fill, contentColor = OnNavy),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.PhotoCamera, null, Modifier.size(18.dp)); Text("  Camera")
                    }
                    Button(
                        onClick = { onGallery(label.ifBlank { "Study" }, date, note.trim()) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(18.dp)); Text("  Gallery")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (pickDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = date)
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = { state.selectedDateMillis?.let { date = it }; pickDate = false }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}

/**
 * Full-screen viewer (its own screen, so it sits correctly above the phone's navigation buttons):
 * pinch to zoom, drag to pan, double-tap to reset, Edit opens the annotation tools.
 */
@Composable
fun ViewerScreen(vm: LibraryViewModel, imageId: Long, onEdit: (Long) -> Unit, onClose: () -> Unit) {
    val flow = remember(imageId) { vm.observeImage(imageId) }
    val image by flow.collectAsStateWithLifecycle(initialValue = null)
    val img = image
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    if (img == null) {
        Box(Modifier.fillMaxSize().background(Color.Black))
        return
    }
    run {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AsyncImage(
                model = File(img.path),
                contentDescription = img.studyLabel,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { scale = 1f; offset = Offset.Zero })
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 8f)
                            offset = if (scale > 1f) offset + pan * scale else Offset.Zero
                        }
                    }
                    .graphicsLayer {
                        scaleX = scale; scaleY = scale
                        translationX = offset.x; translationY = offset.y
                    }
            )
            Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp)) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.background(Color.White.copy(alpha = 0.12f), CircleShape)
                ) { Icon(Icons.Outlined.Close, "Close", tint = Color.White) }
            }
            // Bottom bar sits above the phone's navigation buttons
            Row(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(img.studyLabel, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        listOf(fmtDate(img.studyDate), img.note).filter { it.isNotBlank() }.joinToString("  ·  "),
                        color = Color(0xFFC5CCD8), fontSize = 14.sp
                    )
                }
                Button(
                    onClick = { onEdit(img.id) },
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Fill, contentColor = OnNavy)
                ) {
                    Icon(Icons.Outlined.Edit, null, Modifier.size(18.dp))
                    Text("  Edit", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
