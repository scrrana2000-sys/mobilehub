package com.example

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.style.TextAlign

@Composable
fun DashboardCard(
    title: String,
    value: String,
    icon: ImageVector,
    backgroundGradient: Brush,
    glowColor: Color,
    modifier: Modifier = Modifier,
    subText: String? = null,
    graphPoints: List<Float> = listOf(0.1f, 0.3f, 0.2f, 0.5f, 0.4f, 0.7f, 0.6f, 0.8f, 0.7f, 1.0f)
) {
    val displayTitle = remember(title) {
        val upperTrimmed = title.uppercase().trim()
        when {
            upperTrimmed == "AVAILABLE BALANCE" -> "Available Balance"
            upperTrimmed == "TOTAL RECEIVED" -> "Total Received"
            upperTrimmed == "NET PROFIT" -> "Net Profit"
            upperTrimmed == "MY PROFIT (50%)" || upperTrimmed.contains("MY PROFIT") -> "My Profit"
            upperTrimmed == "CUSTOMER CASH" || upperTrimmed.contains("CUSTOMER") -> "Customer Cash"
            upperTrimmed == "WHOLESALER COST" || upperTrimmed.contains("WHOLESALER") || upperTrimmed.contains("COST PRICE") -> "Wholesaler Cost"
            else -> title
        }
    }

    val displayValue = remember(value) {
        var cleaned = value
        if (cleaned.contains(".")) {
            cleaned = cleaned.substringBefore(".")
        }
        cleaned.replace(",", "")
    }

    Card(
        modifier = modifier
            .height(180.dp)
            .fillMaxWidth()
            .testTag("metric_card_${title.lowercase().replace(" ", "_").replace("'", "")}"),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0x120B0F19)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0D1527).copy(alpha = 0.6f))
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.12f),
                            glowColor.copy(alpha = 0.05f)
                        )
                    ),
                    shape = RoundedCornerShape(28.dp)
                )
        ) {
            // Background glow matching card theme
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(glowColor.copy(alpha = 0.08f), Color.Transparent),
                            radius = 300f
                        )
                    )
            )

            // Neon small graph at the bottom of the card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(55.dp)
                    .align(Alignment.BottomCenter)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val width = size.width
                    val height = size.height
                    
                    if (graphPoints.isNotEmpty()) {
                        val path = Path()
                        val fillPath = Path()
                        
                        val stepX = width / (graphPoints.size - 1)
                        
                        // Start point
                        val firstY = height - (graphPoints[0] * height * 0.6f) - (height * 0.1f)
                        path.moveTo(0f, firstY)
                        fillPath.moveTo(0f, height)
                        fillPath.moveTo(0f, firstY)
                        
                        for (i in 1 until graphPoints.size) {
                            val x0 = (i - 1) * stepX
                            val y0 = height - (graphPoints[i - 1] * height * 0.6f) - (height * 0.1f)
                            val x1 = i * stepX
                            val y1 = height - (graphPoints[i] * height * 0.6f) - (height * 0.1f)
                            
                            // Cubic Bezier curve for smoothness
                            val controlX1 = x0 + stepX * 0.5f
                            val controlY1 = y0
                            val controlX2 = x0 + stepX * 0.5f
                            val controlY2 = y1
                            
                            path.cubicTo(controlX1, controlY1, controlX2, controlY2, x1, y1)
                            fillPath.cubicTo(controlX1, controlY1, controlX2, controlY2, x1, y1)
                        }
                        
                        fillPath.lineTo(width, height)
                        fillPath.close()
                        
                        // Draw glowing semi-transparent fill under the graph line
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(glowColor.copy(alpha = 0.15f), Color.Transparent)
                            )
                        )
                        
                        // Draw neon curve line itself
                        drawPath(
                            path = path,
                            color = glowColor.copy(alpha = 0.9f),
                            style = Stroke(width = 3f)
                        )
                    }
                }
            }

            // Foreground content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            letterSpacing = 0.5.sp
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.5f),
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 4.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    
                    // Circular icon container with vibrant visual matching background
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(backgroundGradient, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    var fontSizeValue by remember(displayValue) { mutableStateOf(24.sp) }
                    var readyToDraw by remember(displayValue) { mutableStateOf(false) }

                    Text(
                        text = displayValue,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = fontSizeValue,
                            lineHeight = (fontSizeValue.value * 1.15).sp
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        textAlign = TextAlign.Start,
                        modifier = Modifier
                            .fillMaxWidth()
                            .drawWithContent {
                                if (readyToDraw) {
                                    drawContent()
                                }
                            },
                        onTextLayout = { textLayoutResult ->
                            if (textLayoutResult.didOverflowWidth || textLayoutResult.lineCount > 1) {
                                if (fontSizeValue > 14.sp) {
                                    fontSizeValue = (fontSizeValue.value - 1).sp
                                } else {
                                    readyToDraw = true
                                }
                            } else {
                                readyToDraw = true
                            }
                        }
                    )
                    if (subText != null) {
                        Text(
                            text = subText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
