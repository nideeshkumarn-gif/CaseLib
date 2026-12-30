package com.nucmed.caselib.ui

import androidx.compose.foundation.layout.heightIn
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nucmed.caselib.LibraryViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(vm: LibraryViewModel, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var stats by remember { mutableStateOf<Triple<Int, Int, Double>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableStateOf(0) }

    LaunchedEffect(refresh) { stats = vm.stats() }

    val createDoc = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            busy = true; message = null
            message = try {
                val n = vm.backup(uri)
                "Backup saved: $n cases."
            } catch (e: Exception) {
                "Backup failed: ${e.message}"
            }
            busy = false
        }
    }
    val openDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true; message = null
            message = try {
                val n = vm.restore(uri)
                if (n == 0) "Nothing new to restore — all cases already in the library."
                else "Restored $n cases."
            } catch (e: Exception) {
                "Restore failed: ${e.message}"
            }
            busy = false
            refresh++
        }
    }

    Scaffold(
        containerColor = Bg,
        topBar = {
            TopAppBar(
                title = { Text("Backup & restore") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg)
            )
        }
    ) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(shape = RoundedCornerShape(18.dp), color = Fill, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(18.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    val s = stats
                    StatBlock("Cases", s?.first?.toString() ?: "–")
                    StatBlock("Images", s?.second?.toString() ?: "–")
                    StatBlock("Storage", s?.let { String.format(Locale.US, "%.0f MB", it.third) } ?: "–")
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp), color = CardBg,
                border = BorderStroke(1.dp, Line), modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Back up to Google Drive", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Navy)
                    Text(
                        "Creates one backup file with every case, label and image. In the next screen, " +
                            "open the ☰ menu and choose Google Drive, then pick a folder and tap Save.",
                        fontSize = 14.sp, color = Ink, lineHeight = 20.sp
                    )
                    Button(
                        onClick = {
                            val stamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(Date())
                            createDoc.launch("CaseLib-backup-$stamp.zip")
                        },
                        enabled = !busy,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Fill, contentColor = OnNavy),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
                    ) {
                        Icon(Icons.Outlined.CloudUpload, null, Modifier.size(18.dp))
                        Text("  Back up now", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp), color = CardBg,
                border = BorderStroke(1.dp, Line), modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Restore from a backup", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Navy)
                    Text(
                        "Pick a CaseLib backup file (from Drive or the phone). Cases are added to your " +
                            "library; cases you already have are skipped.",
                        fontSize = 14.sp, color = Ink, lineHeight = 20.sp
                    )
                    OutlinedButton(
                        onClick = { openDoc.launch(arrayOf("application/zip", "application/octet-stream")) },
                        enabled = !busy,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Line),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
                    ) {
                        Icon(Icons.Outlined.Restore, null, Modifier.size(18.dp), tint = Navy)
                        Text("  Restore", color = Navy, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Teal)
            message?.let { Text(it, color = Navy, fontSize = 14.sp) }

            Text(
                "Tip: back up after each busy week. Images stay private inside the app until you share or back them up.",
                fontSize = 14.sp, color = Muted, lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun StatBlock(label: String, value: String) {
    Column {
        Text(value, color = OnNavy, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        Text(label, color = SubOnNavy, fontSize = 14.sp)
    }
}
