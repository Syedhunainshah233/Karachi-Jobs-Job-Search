package com.syedtechdevelopers.karachijobs.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.syedtechdevelopers.karachijobs.data.Job
import com.syedtechdevelopers.karachijobs.ui.theme.KJ
import com.syedtechdevelopers.karachijobs.util.timeAgo

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JobCard(
    job: Job,
    saved: Boolean,
    applied: Boolean,
    onClick: () -> Unit,
    onToggleSave: (() -> Unit)?,
    modifier: Modifier = Modifier,
    trailingInfo: String? = null,
) {
    Card(modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.Top) {
            CompanyLogo(job.company, job.companyLogo)
            Spacer(Modifier.width(KJ.s12))
            Column(Modifier.weight(1f)) {
                Text(
                    job.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = KJ.Text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    job.company ?: "Company not listed",
                    style = MaterialTheme.typography.bodyMedium,
                    color = KJ.Text2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onToggleSave != null) {
                IconButton(onClick = onToggleSave, modifier = Modifier.size(40.dp).offset(x = 8.dp, y = (-8).dp)) {
                    Icon(
                        if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (saved) "Remove from saved" else "Save job",
                        tint = if (saved) KJ.Brand else KJ.Text2,
                    )
                }
            }
        }
        Spacer(Modifier.height(KJ.s12))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Tag(job.city ?: "Karachi", icon = Icons.Outlined.Place)
            job.jobType?.let { Tag(it, icon = Icons.Outlined.WorkOutline) }
            job.salary?.takeIf { it.isNotBlank() }?.let { Tag(it, color = KJ.Green, background = KJ.GreenSoft, icon = Icons.Outlined.Payments) }
            if (job.isCompanyPost) Tag("Easy apply", color = KJ.Brand, background = KJ.BrandSoft, icon = Icons.Outlined.Verified)
        }
        Spacer(Modifier.height(KJ.s12))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                listOfNotNull(timeAgo(job.postedAt).ifBlank { null }, trailingInfo ?: job.source?.let { if (job.isCompanyPost) null else "via $it" })
                    .joinToString("  ·  "),
                style = MaterialTheme.typography.bodySmall,
                color = KJ.Text3,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (applied) Tag("Applied", color = KJ.Green, background = KJ.GreenSoft, icon = Icons.Outlined.CheckCircle)
        }
    }
}
