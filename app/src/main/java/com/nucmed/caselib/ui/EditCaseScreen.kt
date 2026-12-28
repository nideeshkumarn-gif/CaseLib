package com.nucmed.caselib.ui

import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nucmed.caselib.LibraryViewModel
import com.nucmed.caselib.data.CaseEntity
import com.nucmed.caselib.data.Category
import com.nucmed.caselib.data.categoryList

private val MODALITIES = listOf(
    "FDG PET/CT", "PSMA PET/CT", "DOTATATE PET/CT", "FAPI PET/CT",
    "Bone scan", "Thyroid scan", "Renal scan", "MPI", "Lu-177 post-therapy", "I-131 WBS"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditCaseScreen(
    vm: LibraryViewModel,
    caseId: Long,
    fresh: Boolean = false,
    onBack: () -> Unit,
    onSaved: (Long) -> Unit
) {
    // Images already attached (quick add shows them so the user knows they were saved)
    val attached by remember(caseId) { vm.observeCase(caseId) }.collectAsStateWithLifecycle(initialValue = null)
    var existing by remember { mutableStateOf<CaseEntity?>(null) }
    var title by rememberSaveable { mutableStateOf("") }
    var modality by rememberSaveable { mutableStateOf("") }
    var patientName by rememberSaveable { mutableStateOf("") }
    var patient by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var tags by rememberSaveable { mutableStateOf("") }
    var caseDate by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var cats by remember { mutableStateOf(setOf<Category>()) }
    var showDate by remember { mutableStateOf(false) }
    var titleError by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(caseId) {
        if (caseId > 0) {
            vm.getCase(caseId)?.let {
                existing = it
                title = it.title; patientName = it.patientName; modality = it.modality; patient = it.patientInfo
                description = it.description; tags = it.tags; caseDate = it.caseDate
                cats = it.categoryList().toSet()
            }
        }
    }

    fun save() {
        // Either the patient name or the diagnosis is enough to save
        if (title.isBlank() && patientName.isBlank()) { titleError = true; return }
        if (saving) return
        saving = true
        val catString = (if (cats.isEmpty()) setOf(Category.OTHERS) else cats)
            .sortedBy { it.ordinal }.joinToString(",") { it.name }
        val cleanTags = tags.split(",", " ").map { it.trim().removePrefix("#") }
            .filter { it.isNotBlank() }.distinct().joinToString(",")
        val entity = existing?.copy(
            title = title.trim(), patientName = patientName.trim(), categories = catString, modality = modality.trim(),
            patientInfo = patient.trim(), description = description.trim(),
            tags = cleanTags, caseDate = caseDate
        ) ?: CaseEntity(
            title = title.trim(), patientName = patientName.trim(), categories = catString, modality = modality.trim(),
            patientInfo = patient.trim(), description = description.trim(),
            tags = cleanTags, caseDate = caseDate, createdAt = System.currentTimeMillis()
        )
        vm.saveCase(entity, onSaved)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        unfocusedContainerColor = CardBg,
        focusedContainerColor = CardBg,
        unfocusedBorderColor = Line
    )

    Scaffold(
        containerColor = Bg,
        topBar = {
            TopAppBar(
                title = { Text(if (fresh) "Add details" else if (caseId > 0) "Edit case" else "New case") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    Button(
                        onClick = { save() },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) { Text("Save") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg)
            )
        }
    ) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            attached?.images?.takeIf { it.isNotEmpty() }?.let { imgs ->
                Text("${imgs.size} image${if (imgs.size == 1) "" else "s"} added", fontSize = 14.sp, color = Muted)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    imgs.forEach { img ->
                        AsyncImage(
                            model = java.io.File(img.path), contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(Dark)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = patientName,
                onValueChange = { patientName = it },
                label = { Text("Patient name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it; titleError = false },
                label = { Text("Diagnosis / case title") },
                placeholder = { Text("e.g. Ca lung — restaging") },
                isError = titleError,
                supportingText = if (titleError) { { Text("Enter a patient name or a diagnosis") } } else null,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            Section("Folders")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Category.entries.forEach { c ->
                    val on = c in cats
                    FilterChip(
                        selected = on,
                        onClick = { cats = if (on) cats - c else cats + c },
                        label = { Text(c.label) },
                        leadingIcon = { Icon(categoryIcon(c), null, Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CardBg,
                            selectedContainerColor = c.container,
                            selectedLabelColor = c.color,
                            selectedLeadingIconColor = c.color,
                            iconColor = Muted
                        )
                    )
                }
            }

            OutlinedTextField(
                value = modality,
                onValueChange = { modality = it },
                label = { Text("Study / tracer") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MODALITIES.forEach { m ->
                    AssistChip(onClick = { modality = m }, label = { Text(m, fontSize = 14.sp) })
                }
            }

            OutlinedTextField(
                value = patient,
                onValueChange = { patient = it },
                label = { Text("Age / sex") },
                placeholder = { Text("e.g. 62 M") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            Section("Case date")
            OutlinedButton(onClick = { showDate = true }, shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(18.dp))
                Text("  " + fmtDate(caseDate))
            }

            OutlinedTextField(
                value = tags,
                onValueChange = { tags = it },
                label = { Text("Labels") },
                placeholder = { Text("adrenal, PERCIST, teaching") },
                supportingText = { Text("Separate with commas") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description / teaching points") },
                shape = RoundedCornerShape(14.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp)
            )

            Button(
                onClick = { save() },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Fill, contentColor = OnNavy),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).heightIn(min = 52.dp)
            ) {
                Text(if (fresh) "Save case" else if (caseId > 0) "Save changes" else "Create case & add images", fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (showDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = caseDate)
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { caseDate = it }
                    showDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun Section(text: String) {
    Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Muted)
}
