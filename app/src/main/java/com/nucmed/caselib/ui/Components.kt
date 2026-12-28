package com.nucmed.caselib.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.nucmed.caselib.data.CaseWithImages
import com.nucmed.caselib.data.Category
import com.nucmed.caselib.data.categoryList
import com.nucmed.caselib.data.inOrder
import com.nucmed.caselib.data.patientLine
import com.nucmed.caselib.data.tagList
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CategoryPill(c: Category) {
    Text(
        c.label,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = c.color,
        modifier = Modifier
            .background(c.container, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

@Composable
fun GlassIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(44.dp)
            .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
    ) {
        Icon(icon, contentDescription = description, tint = Color.White)
    }
}

fun categoryIcon(c: Category?): ImageVector = when (c) {
    null -> Icons.Outlined.Apps
    Category.FOLLOW_UP -> Icons.Outlined.Timeline
    Category.SPECIAL -> Icons.Outlined.StarOutline
    Category.TUMOUR_BOARD -> Icons.Outlined.Groups
    Category.PUBLICATION -> Icons.Outlined.Description
    Category.OTHERS -> Icons.Outlined.Folder
}

fun fmtDate(ms: Long): String = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(ms))
fun fmtShort(ms: Long): String = SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(ms))
fun fmtMonth(ms: Long): String = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(ms))

/** Shares all images of a case plus a short text summary (WhatsApp, Gmail, Drive …). */
fun shareCase(context: Context, c: CaseWithImages) {
    val uris = ArrayList<Uri>()
    c.images.inOrder().forEach { img ->
        val f = File(img.path)
        if (f.exists()) uris.add(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f))
    }
    val e = c.item
    val text = buildString {
        append(e.title)
        if (e.modality.isNotBlank()) append(" — ").append(e.modality)
        val who = e.patientLine()
        if (who.isNotBlank()) append(" (").append(who).append(")")
        append("\n")
        append(e.categoryList().joinToString(", ") { it.label })
        if (e.description.isNotBlank()) append("\n\n").append(e.description)
        val tags = e.tagList()
        if (tags.isNotEmpty()) append("\n\n").append(tags.joinToString(" ") { "#$it" })
    }
    val intent = if (uris.isEmpty()) {
        Intent(Intent.ACTION_SEND).apply { type = "text/plain" }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    intent.putExtra(Intent.EXTRA_SUBJECT, e.title)
    intent.putExtra(Intent.EXTRA_TEXT, text)
    try {
        context.startActivity(Intent.createChooser(intent, "Share case"))
    } catch (ex: Exception) {
        Toast.makeText(context, "No app available to share", Toast.LENGTH_SHORT).show()
    }
}
