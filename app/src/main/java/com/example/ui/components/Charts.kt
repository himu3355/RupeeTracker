package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.Fill
import java.util.Calendar
import java.text.SimpleDateFormat
import java.util.Locale
import com.example.ui.Denomination
import com.example.ui.DenominationType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.RupeeCoinGold
import com.example.ui.theme.RupeeNote500
import kotlin.math.cos
import kotlin.math.sin

// --- CHART COLOR ACCENTS ---
val ChartColors = listOf(
    Color(0xFF10B981), // Emerald
    Color(0xFF3B82F6), // Blue
    Color(0xFF8B5CF6), // Purple
    Color(0xFFEC4899), // Pink
    Color(0xFFF59E0B), // Amber
    Color(0xFF6366F1), // Indigo
    Color(0xFFEF4444), // Red
    Color(0xFF14B8A6), // Teal
    Color(0xFF0EA5E9), // Sky
    Color(0xFF84CC16)  // Lime
)

/**
 * Premium Pie/Donut Chart with interactive slice selection and center text displaying details.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun InteractiveDonutChart(
    data: Map<String, Double>,
    modifier: Modifier = Modifier,
    isDonut: Boolean = true,
    valueFormatter: (Double) -> String = { "₹${String.format("%.2f", it)}" }
) {
    if (data.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text("No chart data available", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val total = data.values.sum()
    if (total == 0.0) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text("Total is zero. Cannot render chart.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    // Convert data into sequential list of slices with start/sweep angles
    val list = data.toList().sortedByDescending { it.second }
    var currentAngle = 0f
    val slices = list.mapIndexed { idx, (category, amt) ->
        val sweepAngle = ((amt / total) * 360f).toFloat()
        val startAngle = currentAngle
        currentAngle += sweepAngle
        val color = ChartColors[idx % ChartColors.size]
        PieSlice(category, amt, startAngle, sweepAngle, color)
    }

    var selectedIndex by remember { mutableStateOf(-1) }
    val animatedProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 800),
        label = "PIE_DRAW"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(220.dp)
                .pointerInput(slices) {
                    detectTapGestures { offset ->
                        val center = size.width / 2f
                        val dx = offset.x - center
                        val dy = offset.y - center
                        val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                        val radius = center

                        if (dist > 0 && dist <= radius) {
                            var angle = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble()))
                            if (angle < 0) angle += 360.0
                            
                            val clickedIdx = slices.indexOfFirst { slice ->
                                val end = slice.startAngle + slice.sweepAngle
                                if (end > 360f && angle < (end % 360f)) {
                                    true
                                } else {
                                    angle >= slice.startAngle && angle < end
                                }
                            }
                            selectedIndex = if (selectedIndex == clickedIdx) -1 else clickedIdx
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2f
                val strokeWidth = if (isDonut) radius * 0.3f else radius
                val useCenter = !isDonut
                val drawRadius = radius - (strokeWidth / 2f)

                slices.forEachIndexed { idx, slice ->
                    val isSelected = idx == selectedIndex
                    val scale = if (isSelected) 1.1f else 1.0f
                    val animatedAngle = slice.sweepAngle * animatedProgress
                    
                    // Slice translation offset for exploded effect on select
                    val offsetDistance = if (isSelected) 12f else 0f
                    val midAngleRad = Math.toRadians((slice.startAngle + slice.sweepAngle / 2f).toDouble())
                    val ox = (Math.cos(midAngleRad) * offsetDistance).toFloat()
                    val oy = (Math.sin(midAngleRad) * offsetDistance).toFloat()

                    drawContext.canvas.save()
                    drawContext.canvas.translate(ox, oy)
                    drawContext.canvas.scale(scale, scale, pivotX = size.width / 2f, pivotY = size.height / 2f)

                    drawArc(
                        color = slice.color,
                        startAngle = slice.startAngle,
                        sweepAngle = animatedAngle,
                        useCenter = useCenter,
                        topLeft = Offset(center.x - drawRadius, center.y - drawRadius),
                        size = Size(drawRadius * 2f, drawRadius * 2f),
                        style = if (isDonut) Stroke(width = strokeWidth, cap = StrokeCap.Round) else Fill
                    )

                    drawContext.canvas.restore()
                }
            }

            // Center Text inside Donut
            if (isDonut) {
                val activeSlice = if (selectedIndex in slices.indices) slices[selectedIndex] else null
                Column(
                    modifier = Modifier.padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = activeSlice?.label ?: "Total Spent",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = valueFormatter(activeSlice?.value ?: total),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    if (activeSlice != null) {
                        Text(
                            text = String.format("%.1f%%", (activeSlice.value / total) * 100),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = "Tap slices",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Grid Legend
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            maxItemsInEachRow = 3
        ) {
            slices.forEachIndexed { idx, slice ->
                val isSelected = idx == selectedIndex
                Row(
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else Color.Transparent)
                        .clickable { selectedIndex = if (selectedIndex == idx) -1 else idx }
                        .padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(slice.color)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = slice.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "(${String.format("%.0f%%", (slice.value / total) * 100)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

data class PieSlice(
    val label: String,
    val value: Double,
    val startAngle: Float,
    val sweepAngle: Float,
    val color: Color
)

/**
 * Animated Interactive Bar Chart showing rounded-corner vertical logs, value alerts and click inspect.
 */
@Composable
fun InteractiveBarChart(
    data: Map<String, Double>,
    modifier: Modifier = Modifier,
    yAxisFormatter: (Double) -> String = { "₹${it.toInt()}" }
) {
    if (data.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text("No chart data available", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val list = data.toList()
    val maxVal = list.maxOf { it.second }.coerceAtLeast(10.0)

    var highlightedIndex by remember { mutableStateOf(-1) }
    val transitionProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(1000),
        label = "BAR_GROW"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .height(200.dp)
                .fillMaxWidth()
        ) {
            // Draw axis lines and bars
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(list) {
                        detectTapGestures { offset ->
                            val width = size.width
                            val paddingX = 40f
                            val chartWidth = width - paddingX * 2f
                            val barCount = list.size
                            val spaceBetween = chartWidth / barCount

                            val clickedIdx = ((offset.x - paddingX) / spaceBetween).toInt()
                            highlightedIndex = if (clickedIdx in list.indices && highlightedIndex != clickedIdx) clickedIdx else -1
                        }
                    }
            ) {
                val paddingLeft = 60f
                val paddingRight = 40f
                val paddingTop = 30f
                val paddingBottom = 40f

                val chartWidth = size.width - paddingLeft - paddingRight
                val chartHeight = size.height - paddingTop - paddingBottom

                // Grid Lines
                val gridLines = 4
                for (i in 0..gridLines) {
                    val y = paddingTop + (chartHeight / gridLines) * i
                    val gridValue = maxVal * (gridLines - i) / gridLines
                    drawLine(
                        color = Color.LightGray.copy(alpha = 0.2f),
                        start = Offset(paddingLeft, y),
                        end = Offset(size.width - paddingRight, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // Bars drawing
                val barCount = list.size
                val barWidth = (chartWidth / barCount) * 0.6f
                val spacing = (chartWidth / barCount)

                list.forEachIndexed { idx, (label, value) ->
                    val isHighlighted = idx == highlightedIndex
                    val animatedValue = value * transitionProgress
                    val barHeight = (animatedValue / maxVal) * chartHeight
                    
                    val x = paddingLeft + (idx * spacing) + (spacing - barWidth) / 2f
                    val y = size.height - paddingBottom - barHeight.toFloat()

                    // Draw rounded top bar
                    val brush = Brush.verticalGradient(
                        colors = if (isHighlighted) {
                            listOf(Color(0xFF34D399), Color(0xFF059669)) // Highlighted green emerald
                        } else {
                            listOf(ChartColors[idx % ChartColors.size].copy(alpha = 0.9f), ChartColors[idx % ChartColors.size].copy(alpha = 0.6f))
                        }
                    )

                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barHeight.toFloat().coerceAtLeast(4f)),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )

                    // If highlighted, display value above bar
                    if (isHighlighted) {
                        val valueText = "₹${value.toInt()}"
                        drawContext.canvas.save()
                        drawContext.canvas.translate(x + barWidth / 2f, y - 24f)
                        // Simple draw text can be done natively or skipped, we can also display it in compose overlays
                        drawContext.canvas.restore()
                    }
                }

                // Bottom Baseline
                drawLine(
                    color = Color.LightGray.copy(alpha = 0.4f),
                    start = Offset(paddingLeft, size.height - paddingBottom),
                    end = Offset(size.width - paddingRight, size.height - paddingBottom),
                    strokeWidth = 2.dp.toPx()
                )
            }

            // Top value selection popup overlay inside Compose
            if (highlightedIndex in list.indices) {
                val active = list[highlightedIndex]
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 4.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    tonalElevation = 6.dp
                ) {
                    Text(
                        text = "${active.first}: ₹${String.format("%.1f", active.second)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // X-Axis labels Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 16.dp, top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            list.forEachIndexed { index, (label, _) ->
                val isHighlighted = index == highlightedIndex
                Text(
                    text = if (label.length > 5) label.take(4) + ".." else label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 9.sp
                    ),
                    color = if (isHighlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { highlightedIndex = if (highlightedIndex == index) -1 else index },
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Line Chart rendering trend waves with filled translucent gradient beneath.
 */
@Composable
fun InteractiveLineChart(
    data: List<Pair<String, Double>>,
    modifier: Modifier = Modifier,
    yAxisFormatter: (Double) -> String = { "₹${it.toInt()}" }
) {
    if (data.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text("No chart data available", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val maxVal = data.maxOf { it.second }.coerceAtLeast(10.0)
    val animatedProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(1200),
        label = "LINE_DRAW"
    )

    var selectedIndex by remember { mutableStateOf(-1) }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(modifier = Modifier.height(180.dp).fillMaxWidth()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(data) {
                        detectTapGestures { offset ->
                            val width = size.width
                            val paddingX = 40f
                            val chartWidth = width - paddingX * 2f
                            val spacing = chartWidth / (data.size - 1).coerceAtLeast(1)
                            
                            val idx = ((offset.x - paddingX) / spacing + 0.5f).toInt()
                            selectedIndex = if (idx in data.indices && selectedIndex != idx) idx else -1
                        }
                    }
            ) {
                val paddingLeft = 50f
                val paddingRight = 40f
                val paddingTop = 30f
                val paddingBottom = 40f

                val chartWidth = size.width - paddingLeft - paddingRight
                val chartHeight = size.height - paddingTop - paddingBottom

                // Grid Lines
                val gridLines = 3
                for (i in 0..gridLines) {
                    val y = paddingTop + (chartHeight / gridLines) * i
                    drawLine(
                        color = Color.LightGray.copy(alpha = 0.15f),
                        start = Offset(paddingLeft, y),
                        end = Offset(size.width - paddingRight, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val spacing = chartWidth / (data.size - 1).coerceAtLeast(1)
                val path = Path()
                val fillPath = Path()

                data.forEachIndexed { idx, (_, amt) ->
                    val animatedYVal = amt * animatedProgress
                    val x = paddingLeft + (idx * spacing)
                    val y = size.height - paddingBottom - ((animatedYVal / maxVal) * chartHeight).toFloat()

                    if (idx == 0) {
                        path.moveTo(x, y)
                        fillPath.moveTo(x, size.height - paddingBottom)
                        fillPath.lineTo(x, y)
                    } else {
                        // Use curve or smooth drawing
                        val prevX = paddingLeft + ((idx - 1) * spacing)
                        val prevY = size.height - paddingBottom - (((data[idx - 1].second * animatedProgress) / maxVal) * chartHeight).toFloat()
                        
                        path.cubicTo(
                            (prevX + x) / 2f, prevY,
                            (prevX + x) / 2f, y,
                            x, y
                        )
                        
                        fillPath.cubicTo(
                            (prevX + x) / 2f, prevY,
                            (prevX + x) / 2f, y,
                            x, y
                        )
                    }

                    if (idx == data.size - 1) {
                        fillPath.lineTo(x, size.height - paddingBottom)
                        fillPath.close()
                    }
                }

                // Draw translucent gradient underneath the line
                val gradientBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF10B981).copy(alpha = 0.35f),
                        Color(0xFF10B981).copy(alpha = 0.0f)
                    )
                )
                if (data.size > 1) {
                    drawPath(path = fillPath, brush = gradientBrush)
                    // Draw main line path
                    drawPath(
                        path = path,
                        color = Color(0xFF10B981),
                        style = Stroke(width = 3.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round)
                    )
                }

                // Draw dot points
                data.forEachIndexed { idx, (_, amt) ->
                    val x = paddingLeft + (idx * spacing)
                    val y = size.height - paddingBottom - (((amt * animatedProgress) / maxVal) * chartHeight).toFloat()
                    val isSelected = idx == selectedIndex

                    drawCircle(
                        color = if (isSelected) Color(0xFFEF4444) else Color(0xFF10B981),
                        radius = if (isSelected) 6.dp.toPx() else 4.dp.toPx(),
                        center = Offset(x, y)
                    )
                    
                    if (isSelected) {
                        drawCircle(
                            color = Color.White,
                            radius = 2.dp.toPx(),
                            center = Offset(x, y)
                        )
                    }
                }
            }

            if (selectedIndex in data.indices) {
                val item = data[selectedIndex]
                Surface(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 4.dp),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "${item.first}: ₹${String.format("%.1f", item.second)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        // X Axis labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val stride = (data.size / 5).coerceAtLeast(1)
            data.forEachIndexed { idx, pair ->
                if (idx % stride == 0 || idx == data.size - 1) {
                    Text(
                        text = pair.first,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (idx == selectedIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clickable { selectedIndex = if (selectedIndex == idx) -1 else idx }
                    )
                }
            }
        }
    }
}

/**
 * Stacked Bar Chart for multi-month category distributions.
 */
@Composable
fun CategoryStackedBarChart(
    expenses: List<com.example.data.model.Expense>,
    categories: List<String>,
    modifier: Modifier = Modifier
) {
    if (expenses.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text("No transactions for Stacked analysis", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    // Group expenses by Month (last 4 months)
    val cal = Calendar.getInstance()
    val sdf = SimpleDateFormat("MMM yyyy", Locale.getDefault())
    val monthGroups = expenses.groupBy { expense: com.example.data.model.Expense ->
        cal.timeInMillis = expense.date
        sdf.format(cal.time)
    }.toList().take(4).reversed()

    if (monthGroups.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text("Insufficent historical data", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val maxMonthSum = monthGroups.maxOf { group ->
        group.second.sumOf { exp: com.example.data.model.Expense -> exp.amount }
    }.coerceAtLeast(10.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .height(180.dp)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val paddingLeft = 50f
                val paddingRight = 40f
                val paddingTop = 20f
                val paddingBottom = 40f

                val chartWidth = size.width - paddingLeft - paddingRight
                val chartHeight = size.height - paddingTop - paddingBottom

                val groupCount = monthGroups.size
                val barWidth = (chartWidth / groupCount) * 0.45f
                val spacing = chartWidth / groupCount

                monthGroups.forEachIndexed { groupIdx, group ->
                    val monthLabel = group.first
                    val list = group.second
                    // For this month, stack categories
                    val catSums = list.groupBy { exp: com.example.data.model.Expense -> exp.category }.mapValues { entry -> entry.value.sumOf { exp -> exp.amount } }
                    var accumulatedHeight = 0f
                    val totalMonthValue = catSums.values.sum()

                    categories.forEachIndexed { catIdx, catName ->
                        val catVal = catSums[catName] ?: 0.0
                        if (catVal > 0.0) {
                            val sliceHeight = (catVal / maxMonthSum) * chartHeight
                            val x = paddingLeft + (groupIdx * spacing) + (spacing - barWidth) / 2f
                            val y = size.height - paddingBottom - accumulatedHeight - sliceHeight.toFloat()

                            drawRect(
                                color = ChartColors[catIdx % ChartColors.size],
                                topLeft = Offset(x, y),
                                size = Size(barWidth, sliceHeight.toFloat())
                            )
                            accumulatedHeight += sliceHeight.toFloat()
                        }
                    }
                }

                // baseline
                drawLine(
                    color = Color.LightGray.copy(alpha = 0.5f),
                    start = Offset(paddingLeft, size.height - paddingBottom),
                    end = Offset(size.width - paddingRight, size.height - paddingBottom),
                    strokeWidth = 2.dp.toPx()
                )
            }
        }

        // Labels Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 16.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            monthGroups.forEach { element ->
                val label = element.first
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Custom Cash Denomination Usage item indicators.
 */
@Composable
fun DenominationUsageCard(
    denom: Denomination,
    count: Int,
    totalSpent: Double,
    maxCount: Int,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Circle with denom look & feel
            val isCoin = denom.type == DenominationType.COIN
            val circleColor = if (isCoin) RupeeCoinGold else RupeeNote500
            val textColor = if (isCoin) Color.Black else Color.White

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(if (isCoin) CircleShape else RoundedCornerShape(4.dp))
                    .background(circleColor)
                    .padding(2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = denom.label,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = textColor
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isCoin) "Coin Asset" else "Bank Note",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Used $count times",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                
                Spacer(modifier = Modifier.height(6.dp))

                // Progress ratio indicator
                val progressRatio = if (maxCount > 0) count.toFloat() / maxCount.toFloat() else 0f
                LinearProgressIndicator(
                    progress = { progressRatio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = if (isCoin) RupeeCoinGold else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Total money flow: ₹${String.format("%.0f", totalSpent)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}
