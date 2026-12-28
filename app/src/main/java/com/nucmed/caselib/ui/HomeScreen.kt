package com.nucmed.caselib.ui

import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBar
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.material.icons.outlined.Download
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.outlined.Share
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.nucmed.caselib.export.TumourBoardExport
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.nucmed.caselib.LibraryViewModel
import com.nucmed.caselib.TimeFilter
import com.nucmed.caselib.data.CaseWithImages
import com.nucmed.caselib.data.Category
import com.nucmed.caselib.data.categoryList
import com.nucmed.caselib.data.patientLine
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    vm: LibraryViewModel,
    onOpenCase: (Long) -> Unit,
    onNewCase: () -> Unit,
    onBackup: () -> Unit,
    onQuickPhotos: () -> Unit,
    onQuickCreated: (Long) -> Unit
) {
    val cases by vm.filtered.collectAsStateWithLifecycle()
    val counts by vm.counts.collectAsStateWithLifecycle()
    val total by vm.total.collectAsStateWithLifecycle()
    val loadError by vm.loadError.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val category by vm.category.collectAsStateWithLifecycle()
    val tf by vm.timeFilter.collectAsStateWithLifecycle()
    val range by vm.range.collectAsStateWithLifecycle()
    var showRange by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(listOf<Long>()) } // keeps selection order
    var showPpt by remember { mutableStateOf(false) }
    var created by remember { mutableStateOf<File?>(null) }
    var showTheme by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var showNew by remember { mutableStateOf(false) }
    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { uris ->
        if (uris.isNotEmpty()) vm.quickCase(uris, onQuickCreated)
    }

    fun endSelection() { selecting = false; selected = emptyList() }
    fun toggle(id: Long) {
        selected = if (id in selected) selected - id else selected + id
    }
    BackHandler(enabled = selecting) { endSelection() }

    Scaffold(
        containerColor = Bg,
        bottomBar = {
            // Everything important is one tap away
            NavigationBar(containerColor = CardBg, tonalElevation = 0.dp) {
                val itemColors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Teal, selectedTextColor = Teal, indicatorColor = TealLight,
                    unselectedIconColor = Muted, unselectedTextColor = Muted
                )
                NavigationBarItem(
                    selected = !selecting, onClick = { endSelection() },
                    icon = { Icon(Icons.Outlined.Apps, null) }, label = { Text("Library") }, colors = itemColors
                )
                NavigationBarItem(
                    selected = selecting, onClick = { selecting = true },
                    icon = { Icon(Icons.Outlined.Slideshow, null) }, label = { Text("Make PPT") }, colors = itemColors
                )
                NavigationBarItem(
                    selected = false, onClick = onBackup,
                    icon = { Icon(Icons.Outlined.Backup, null) }, label = { Text("Backup") }, colors = itemColors
                )
                NavigationBarItem(
                    selected = false, onClick = { showTheme = true },
                    icon = { Icon(Icons.Outlined.Palette, null) }, label = { Text("Theme") }, colors = itemColors
                )
            }
        },
        floatingActionButton = {
          AnimatedContent(
            targetState = selecting,
            transitionSpec = {
                (fadeIn(tween(220)) + scaleIn(tween(260), initialScale = 0.85f)) togetherWith
                    (fadeOut(tween(150)) + scaleOut(tween(200), targetScale = 0.85f))
            },
            label = "fab"
          ) { selectingNow ->
            if (selectingNow) {
                ExtendedFloatingActionButton(
                    onClick = {
                        if (selected.isEmpty()) {
                            Toast.makeText(context, "Select at least one patient", Toast.LENGTH_SHORT).show()
                        } else {
                            showPpt = true
                        }
                    },
                    containerColor = Fill,
                    contentColor = OnNavy,
                    shape = RoundedCornerShape(20.dp),
                    icon = { Icon(Icons.Outlined.Slideshow, null) },
                    text = { Text("Make PPT (${selected.size})", fontWeight = FontWeight.SemiBold) }
                )
            } else {
                ExtendedFloatingActionButton(
                    onClick = { showNew = true },
                    containerColor = Teal,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(20.dp),
                    icon = { Icon(Icons.Filled.Add, null) },
                    text = { Text("New case", fontWeight = FontWeight.SemiBold) }
                )
            }
          }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            loadError?.let { err ->
                item {
                    // The library couldn't be opened: keep the app running and let the user send the details
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Your library couldn't be opened",
                                fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                "Your cases are safe on the phone. Please share this report so it can be fixed.",
                                fontSize = 14.sp, color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                err.lineSequence().take(3).joinToString("\n"),
                                fontSize = 13.sp, maxLines = 4, overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Button(onClick = {
                                val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(android.content.Intent.EXTRA_SUBJECT, "CaseLib library error")
                                    putExtra(android.content.Intent.EXTRA_TEXT, err)
                                }
                                context.startActivity(android.content.Intent.createChooser(send, "Share report"))
                            }) { Text("Share report") }
                        }
                    }
                }
            }
            if (selecting) item {
                Surface(shape = RoundedCornerShape(16.dp), color = Fill, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { endSelection() }) { Icon(Icons.Outlined.Close, "Cancel selection", tint = OnNavy) }
                        Column(Modifier.weight(1f)) {
                            Text("${selected.size} selected", color = OnNavy, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                            Text("Tap patients in the order you want them", color = SubOnNavy, fontSize = 14.sp)
                        }
                        TextButton(onClick = {
                            val ids = cases.map { it.item.id }
                            selected = if (selected.containsAll(ids)) emptyList() else selected + ids.filter { it !in selected }
                        }) { Text("All", color = AccentOnNavy, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
            if (!selecting) item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("NUCLEAR MEDICINE", style = LabelCaps)
                        Text("Case Library", style = MaterialTheme.typography.headlineMedium, color = Navy)
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { vm.query.value = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search diagnosis, tracer, label…") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null, tint = Muted) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = { vm.query.value = "" }) {
                            Icon(Icons.Outlined.Close, "Clear search")
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = CardBg,
                        focusedContainerColor = CardBg,
                        unfocusedBorderColor = Line
                    )
                )
            }
            item {
                val tiles: List<Category?> = listOf(null) + Category.entries
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    tiles.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { c ->
                                CategoryTile(
                                    category = c,
                                    count = if (c == null) total else counts[c] ?: 0,
                                    selected = category == c,
                                    modifier = Modifier.weight(1f),
                                    onClick = { vm.category.value = if (category == c) null else c }
                                )
                            }
                        }
                    }
                }
            }
            item {
              Column {
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Timeline", style = MaterialTheme.typography.titleMedium, color = Navy, modifier = Modifier.weight(1f))
                    if (!selecting && cases.isNotEmpty()) {
                        TextButton(onClick = { selecting = true }) {
                            Icon(Icons.Outlined.Slideshow, null, Modifier.size(18.dp))
                            Text("  Select for PPT", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimeChip("All", tf == TimeFilter.ALL) { vm.timeFilter.value = TimeFilter.ALL }
                    TimeChip("This month", tf == TimeFilter.MONTH) { vm.timeFilter.value = TimeFilter.MONTH }
                    TimeChip("This year", tf == TimeFilter.YEAR) { vm.timeFilter.value = TimeFilter.YEAR }
                    val r = range
                    val rangeLabel = if (tf == TimeFilter.RANGE && r != null)
                        "${fmtShort(r.first)} – ${fmtShort(r.second)}" else "Date range"
                    TimeChip(rangeLabel, tf == TimeFilter.RANGE, icon = true) { showRange = true }
                }
              }
            }

            if (cases.isEmpty()) {
                item { EmptyState(hasAny = total > 0) }
            }

            cases.groupBy { fmtMonth(it.item.caseDate) }.forEach { (month, list) ->
                item(key = "month-$month") {
                    Text(
                        month,
                        style = LabelCaps,
                        modifier = Modifier.animateItem().padding(top = 8.dp, bottom = 2.dp)
                    )
                }
                items(list, key = { it.item.id }) { c ->
                    val id = c.item.id
                    CaseRow(
                        modifier = Modifier.animateItem(),
                        c = c,
                        selecting = selecting,
                        order = selected.indexOf(id) + 1,
                        onClick = { if (selecting) toggle(id) else onOpenCase(id) },
                        onLongClick = { selecting = true; toggle(id) }
                    )
                }
            }
        }
    }

    if (showRange) {
        val state = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showRange = false },
            confirmButton = {
                TextButton(onClick = {
                    val s = state.selectedStartDateMillis
                    val e = state.selectedEndDateMillis
                    if (s != null) vm.setRange(s, (e ?: s) + 86_400_000L - 1)
                    showRange = false
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showRange = false }) { Text("Cancel") } }
        ) {
            DateRangePicker(state = state, modifier = Modifier.weight(1f))
        }
    }

    if (showTheme) ThemePicker(onDismiss = { showTheme = false })

    if (showNew) {
        NewCaseSheet(
            onDismiss = { showNew = false },
            onPhotos = { showNew = false; onQuickPhotos() },
            onGallery = {
                showNew = false
                galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDetails = { showNew = false; onNewCase() }
        )
    }

    if (showPpt) {
        PptDialogHost(
            count = selected.size,
            exporting = exporting,
            onDismiss = { showPpt = false },
            created = created,
            onDone = { showPpt = false; created = null; endSelection() },
            onCreate = { title, fileName, names, notes, perSlide, hospital ->
                TumourBoardExport.saveHospital(context, hospital)
                exporting = true
                scope.launch {
                    try {
                        created = TumourBoardExport.create(
                            context, vm.casesByIds(selected), title, names, notes, perSlide, hospital, fileName
                        )
                    } catch (e: Exception) {
                        Toast.makeText(context, "Could not create PPT: ${e.message}", Toast.LENGTH_LONG).show()
                    } finally {
                        exporting = false
                    }
                }
            }
        )
    }
}

@Composable
private fun PptDialogHost(
    count: Int,
    exporting: Boolean,
    created: File?,
    onDismiss: () -> Unit,
    onDone: () -> Unit,
    onCreate: (title: String, fileName: String, names: Boolean, notes: Boolean, perSlide: Int, hospital: String) -> Unit
) {
    val today = remember { SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date()) }
    var title by remember { mutableStateOf("Tumour Board — $today") }
    var fileName by remember { mutableStateOf("Tumour Board $today") }
    if (created != null) {
        PptReady(created, onDone)
        return
    }
    var names by remember { mutableStateOf(true) }
    var notes by remember { mutableStateOf(true) }
    var perSlide by remember { mutableStateOf(2) }
    val ctx = LocalContext.current
    var hospital by remember { mutableStateOf(TumourBoardExport.savedHospital(ctx)) }
    AlertDialog(
        onDismissRequest = { if (!exporting) onDismiss() },
        title = { Text("Presentation of $count patient${if (count == 1) "" else "s"}") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = fileName, onValueChange = { fileName = it },
                    label = { Text("File name") }, singleLine = true,
                    suffix = { Text(".pptx", color = Muted) },
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = title, onValueChange = { title = it },
                    label = { Text("Title on first slide") }, singleLine = true,
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hospital, onValueChange = { hospital = it },
                    label = { Text("Hospital name") },
                    placeholder = { Text("e.g. Command Hospital") },
                    supportingText = { Text("Shown as \"Nuclear Medicine · Hospital\" on the first slide. Remembered for next time.") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()
                )
                SwitchRow("Show patient names", names) { names = it }
                if (names) Text(
                    "Names will be visible to everyone the file is sent to.",
                    fontSize = 14.sp, color = if (LocalPalette.current.isDark) Amber else Color(0xFF8F3A0B)
                )
                SwitchRow("Include notes & descriptions", notes) { notes = it }
                Text("Images per slide", fontSize = 15.sp, color = Navy)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to "1 · full slide", 2 to "2 · side by side").forEach { (n, label) ->
                        FilterChip(
                            selected = perSlide == n,
                            onClick = { perSlide = n },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Fill,
                                selectedLabelColor = OnNavy
                            )
                        )
                    }
                }
                Text(
                    if (perSlide == 2) "Images are paired in the order arranged on each case page (1 beside 2, 3 beside 4 …)."
                    else "Each image gets its own full slide, in the order arranged on the case page.",
                    fontSize = 14.sp, color = Muted
                )
                if (exporting) Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Teal)
                    Text("   Building slides…", fontSize = 14.sp, color = Navy)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(title.ifBlank { "Tumour Board" }, fileName.ifBlank { "Tumour Board $today" }, names, notes, perSlide, hospital)
                },
                enabled = !exporting,
                shape = RoundedCornerShape(12.dp)
            ) { Text(if (exporting) "Creating…" else "Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !exporting) { Text("Cancel") } }
    )
}

/** Step 2: the presentation is ready — share, open or save a copy. */
@Composable
private fun PptReady(file: File, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(TumourBoardExport.PPTX_MIME)
    ) { uri ->
        if (uri != null) scope.launch {
            try {
                TumourBoardExport.saveCopy(context, file, uri)
                Toast.makeText(context, "Saved", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Could not save: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
    val sizeMb = file.length() / (1024.0 * 1024.0)
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Presentation ready") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
                    Box(
                        Modifier.size(44.dp).background(TealLight, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Outlined.Slideshow, null, tint = Teal) }
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(
                            file.name, fontWeight = FontWeight.SemiBold, color = Navy, fontSize = 15.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        Text(String.format(Locale.US, "%.1f MB", sizeMb), color = Muted, fontSize = 14.sp)
                    }
                }
                Button(
                    onClick = { TumourBoardExport.share(context, file) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Outlined.Share, null, Modifier.size(18.dp))
                    Text("  Share", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = { TumourBoardExport.open(context, file) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp)
                ) {
                    Icon(Icons.Outlined.Slideshow, null, Modifier.size(18.dp), tint = Navy)
                    Text("  Open", color = Navy)
                }
                OutlinedButton(
                    onClick = { saveLauncher.launch(file.name) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp)
                ) {
                    Icon(Icons.Outlined.Download, null, Modifier.size(18.dp), tint = Navy)
                    Text("  Save to phone", color = Navy)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("Done") } }
    )
}

/** "New case": start with photos (camera or gallery) or with the details. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewCaseSheet(onDismiss: () -> Unit, onPhotos: () -> Unit, onGallery: () -> Unit, onDetails: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = CardBg) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("New case", style = MaterialTheme.typography.titleLarge, color = Navy)
            Text("Start with the images – you can add the patient details right after.", fontSize = 14.sp, color = Muted)
            NewCaseOption(Icons.Outlined.PhotoCamera, "Take photos", "Capture the screen with the camera", onPhotos)
            NewCaseOption(Icons.Outlined.PhotoLibrary, "Choose from gallery", "Pick one or more images", onGallery)
            NewCaseOption(Icons.Outlined.Edit, "Details first", "Type the patient details, add images later", onDetails)
        }
    }
}

@Composable
private fun NewCaseOption(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Bg,
        border = BorderStroke(1.dp, Line),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).background(TealLight, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Teal)
            }
            Column(Modifier.padding(start = 14.dp)) {
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Navy)
                Text(subtitle, fontSize = 14.sp, color = Muted)
            }
        }
    }
}

@Composable
private fun HeaderButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = CardBg,
        border = BorderStroke(1.dp, Line),
        modifier = Modifier.size(44.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = Teal)
        }
    }
}

/** Three professional looks; the choice is saved on the phone. */
@Composable
private fun ThemePicker(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Theme") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppTheme.entries.forEach { t ->
                    val p = t.palette
                    val chosen = ThemeStore.current == t
                    val border by animateColorAsState(if (chosen) Teal else Line, tween(220), label = "themeBorder")
                    Surface(
                        onClick = { ThemeStore.set(context, t) },
                        shape = RoundedCornerShape(16.dp),
                        color = CardBg,
                        border = BorderStroke(if (chosen) 2.dp else 1.dp, border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Mini preview of the theme
                            Box(
                                Modifier
                                    .size(width = 56.dp, height = 44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(p.bg)
                                    .border(1.dp, p.line, RoundedCornerShape(10.dp))
                            ) {
                                Box(
                                    Modifier
                                        .padding(start = 6.dp, top = 6.dp)
                                        .size(width = 26.dp, height = 18.dp)
                                        .background(p.fill, RoundedCornerShape(5.dp))
                                )
                                Box(
                                    Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                        .size(14.dp)
                                        .background(p.teal, CircleShape)
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                Text(t.label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Navy)
                                Text(t.blurb, fontSize = 14.sp, color = Muted)
                            }
                            if (chosen) {
                                Box(
                                    Modifier.size(24.dp).background(Teal, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) { Text("✓", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 15.sp, color = Navy, modifier = Modifier.weight(1f))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Teal)
        )
    }
}

@Composable
private fun CategoryTile(
    category: Category?,
    count: Int,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(if (selected) Fill else CardBg, tween(260), label = "tileBg")
    val fg by animateColorAsState(if (selected) OnNavy else Navy, tween(260), label = "tileFg")
    val sub by animateColorAsState(if (selected) SubOnNavy else Muted, tween(260), label = "tileSub")
    val count2 by animateIntAsState(count, tween(400), label = "tileCount")
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = if (selected) null else BorderStroke(1.dp, Line)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier
                    .size(32.dp)
                    .background(
                        if (selected) OnNavy.copy(alpha = 0.12f) else (category?.container ?: TealLight),
                        RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    categoryIcon(category), null,
                    tint = if (selected) AccentOnNavy else (category?.color ?: Teal),
                    modifier = Modifier.size(18.dp)
                )
            }
            Column {
                Text("$count2", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = fg)
                Text(category?.label ?: "All cases", fontSize = 14.sp, color = sub)
            }
        }
    }
}

@Composable
private fun TimeChip(label: String, selected: Boolean, icon: Boolean = false, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = if (icon) {
            { Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(16.dp)) }
        } else null,
        shape = RoundedCornerShape(16.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = CardBg,
            selectedContainerColor = Fill,
            selectedLabelColor = OnNavy,
            selectedLeadingIconColor = OnNavy
        )
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CaseRow(
    modifier: Modifier = Modifier,
    c: CaseWithImages,
    selecting: Boolean,
    order: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val e = c.item
    val isSelected = order > 0
    val thumb = c.images.maxByOrNull { it.studyDate }
    val shape = RoundedCornerShape(16.dp)
    // Soft press-in and colour fades give the list a fluid, tactile feel
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, spring(dampingRatio = 0.7f, stiffness = 600f), label = "press")
    val container by animateColorAsState(if (isSelected) TealLight else CardBg, tween(220), label = "rowBg")
    val borderColor by animateColorAsState(if (isSelected) Teal else Line, tween(220), label = "rowBorder")
    Surface(
        shape = shape,
        color = container,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .combinedClickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onLongClick = onLongClick,
                onClick = onClick
            )
    ) {
        Row(
            Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Dark),
                contentAlignment = Alignment.Center
            ) {
                if (thumb != null) {
                    AsyncImage(
                        model = File(thumb.path),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Outlined.Image, null, tint = Color(0xFF5B6576))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val hasName = e.patientName.isNotBlank()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (hasName) e.patientLine() else e.title.ifBlank { "Untitled case" },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Navy,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(fmtShort(e.caseDate), fontSize = 14.sp, color = Muted)
                }
                val count = "${c.images.size} image${if (c.images.size == 1) "" else "s"}"
                val sub = (if (hasName) listOf(e.title, e.modality, count) else listOf(e.modality, e.patientInfo, count))
                    .filter { it.isNotBlank() }.joinToString(" · ")
                Text(sub, fontSize = 14.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    e.categoryList().take(3).forEach { CategoryPill(it) }
                }
            }
            AnimatedVisibility(
                visible = selecting,
                enter = fadeIn(tween(200)) + scaleIn(tween(220), initialScale = 0.6f),
                exit = fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.6f)
            ) {
                Crossfade(targetState = isSelected, animationSpec = tween(180), label = "badge") { on ->
                    if (on) {
                        Box(
                            Modifier.size(28.dp).background(Teal, CircleShape),
                            contentAlignment = Alignment.Center
                        ) { Text("$order", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                    } else {
                        Icon(Icons.Outlined.RadioButtonUnchecked, "Not selected", tint = Muted, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(hasAny: Boolean) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            if (hasAny) "No cases match" else "Your library is empty",
            style = MaterialTheme.typography.titleMedium, color = Navy
        )
        Text(
            if (hasAny) "Try another folder, search or date range."
            else "Tap + to add your first case.",
            color = Muted, fontSize = 14.sp
        )
    }
}
