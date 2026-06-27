package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.StudyLog
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun DashboardScreen(
    studyLogs: List<StudyLog>,
    onDeleteLog: (StudyLog) -> Unit
) {
    val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    val todayLogs = studyLogs.filter { it.date == todayStr }

    val totalPagesToday = todayLogs.sumOf { it.pagesStudied }
    val totalTimeMinsToday = todayLogs.sumOf { it.durationMinutes }
    val avgPaceToday = if (totalPagesToday > 0) totalTimeMinsToday / totalPagesToday else 0.0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // App Header
        item {
            Column {
                Text(
                    text = "Daily Dashboard",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Track your pacing, consistency, and progress.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Stats Cards Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatCard(
                    modifier = Modifier.weight(1f),
                    title = "Pages Read",
                    value = "$totalPagesToday",
                    subtitle = "Today",
                    icon = Icons.Default.Book,
                    color = MaterialTheme.colorScheme.primaryContainer
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    title = "Study Time",
                    value = String.format(Locale.getDefault(), "%.0f m", totalTimeMinsToday),
                    subtitle = "Today",
                    icon = Icons.Default.HourglassEmpty,
                    color = MaterialTheme.colorScheme.secondaryContainer
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    title = "Avg Pace",
                    value = String.format(Locale.getDefault(), "%.1f m/p", avgPaceToday),
                    subtitle = "Today",
                    icon = Icons.Default.Speed,
                    color = MaterialTheme.colorScheme.tertiaryContainer
                )
            }
        }

        // Canvas Analytics Chart Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Improvement & Pacing Trend (Last 7 Days)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Green bars = Pages, Blue line = Pacing Pace (Lower is Faster/Better)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    // Draw custom graph
                    PacingTrendChart(studyLogs = studyLogs)
                }
            }
        }

        // Recent Logs Section Header
        item {
            Text(
                text = "Recent Study Sessions",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        if (studyLogs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No study sessions logged yet.\nUse the Tracker tab to start studying!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            items(studyLogs.take(15)) { log ->
                StudyLogItem(
                    log = log,
                    onDelete = { onDeleteLog(log) }
                )
            }
        }
    }
}

@Composable
fun StatCard(
    modifier: Modifier,
    title: String,
    value: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color
) {
    Card(
        modifier = modifier.height(115.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = color)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }

            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun PacingTrendChart(studyLogs: List<StudyLog>) {
    val barColor = Color(0xFF4CAF50) // Green
    val lineColor = Color(0xFF03A9F4) // Blue
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
    ) {
        val width = size.width
        val height = size.height

        // Generate past 7 dates
        val sdf = SimpleDateFormat("MM-dd", Locale.getDefault())
        val cal = Calendar.getInstance()
        val dates = (0..6).map {
            val c = cal.clone() as Calendar
            c.add(Calendar.DAY_OF_YEAR, -it)
            c.time
        }.reversed()

        // Group study logs by date
        val logsByDate = studyLogs.groupBy { log ->
            try {
                val dbSdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                val dateObj = dbSdf.parse(log.date)
                sdf.format(dateObj!!)
            } catch (e: Exception) {
                log.date
            }
        }

        val dailyStats = dates.map { date ->
            val dateStr = sdf.format(date)
            val logs = logsByDate[dateStr] ?: emptyList()
            val pages = logs.sumOf { it.pagesStudied }
            val time = logs.sumOf { it.durationMinutes }
            val pace = if (pages > 0) time / pages else 0.0
            Triple(dateStr, pages, pace)
        }

        val maxPages = dailyStats.maxOf { it.second }.coerceAtLeast(5)
        val maxPace = dailyStats.maxOf { it.third }.coerceAtLeast(10.0)

        val paddingLeft = 40.dp.toPx()
        val paddingRight = 10.dp.toPx()
        val paddingTop = 15.dp.toPx()
        val paddingBottom = 25.dp.toPx()

        val graphWidth = width - paddingLeft - paddingRight
        val graphHeight = height - paddingTop - paddingBottom

        // Draw horizontal grid lines
        for (i in 0..4) {
            val y = paddingTop + graphHeight * (1f - i / 4f)
            drawLine(
                color = gridColor,
                start = Offset(paddingLeft, y),
                end = Offset(width - paddingRight, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        val stepX = graphWidth / 6f

        // Draw bars and build pacing path
        val pacingPoints = mutableListOf<Offset>()

        dailyStats.forEachIndexed { index, (dateStr, pages, pace) ->
            val x = paddingLeft + index * stepX

            // 1. Draw Page studied Bar
            val barHeightFraction = pages.toFloat() / maxPages.toFloat()
            val barY = paddingTop + graphHeight * (1f - barHeightFraction)
            val barWidth = 14.dp.toPx()

            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(barColor.copy(alpha = 0.8f), barColor)
                ),
                topLeft = Offset(x - barWidth / 2, barY),
                size = androidx.compose.ui.geometry.Size(barWidth, paddingTop + graphHeight - barY)
            )

            // 2. Track Pacing Point
            if (pace > 0) {
                val paceHeightFraction = (pace.toFloat() / maxPace.toFloat()).coerceAtMost(1f)
                val paceY = paddingTop + graphHeight * (1f - paceHeightFraction)
                pacingPoints.add(Offset(x, paceY))
            }
        }

        // Draw pacing trend line
        if (pacingPoints.size > 1) {
            val path = Path().apply {
                moveTo(pacingPoints[0].x, pacingPoints[0].y)
                for (i in 1 until pacingPoints.size) {
                    lineTo(pacingPoints[i].x, pacingPoints[i].y)
                }
            }
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )

            pacingPoints.forEach { point ->
                drawCircle(
                    color = Color.White,
                    radius = 4.dp.toPx(),
                    center = point
                )
                drawCircle(
                    color = lineColor,
                    radius = 2.5.dp.toPx(),
                    center = point
                )
            }
        }
    }
}

@Composable
fun StudyLogItem(
    log: StudyLog,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = log.subject,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pages: ${log.pagesStudied}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Time: ${String.format(Locale.getDefault(), "%.1f", log.durationMinutes)} mins",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Pace: ${String.format(Locale.getDefault(), "%.1f", log.paceMinutesPerPage)} m/p",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                if (log.notes.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = log.notes,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_log_${log.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete Log",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
