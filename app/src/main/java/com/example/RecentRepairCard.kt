package com.example

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.RepairRecord
import java.util.Locale

// Helper function to format in Indian Rupees perfectly
fun formatRupee(amount: Double): String {
    return if (amount % 1.0 == 0.0) {
        String.format(Locale.getDefault(), "₹%,d", amount.toLong())
    } else {
        String.format(Locale.getDefault(), "₹%,.2f", amount)
    }
}

fun formatDateString(dateStr: String): String {
    if (dateStr.isBlank()) return ""
    return try {
        val parser = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ENGLISH)
        val formatter = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.ENGLISH)
        val date = parser.parse(dateStr)
        if (date != null) formatter.format(date) else dateStr
    } catch (e: Exception) {
        dateStr
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecentRepairCard(
    brand: String,
    modelName: String,
    problem: String,
    customerAmount: Double,
    costPrice: Double,
    myProfit: Double,
    onEditClick: () -> Unit,
    onUpdateClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
    showHeader: Boolean = false,
    onViewAllClick: () -> Unit = {},
    onClick: () -> Unit = {},
    date: String = "",
    phoneIconSize: androidx.compose.ui.unit.Dp = 70.dp
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Optional Bottom Header/Caption
        if (showHeader) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Repair Jobs",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                )
                TextButton(
                    onClick = onViewAllClick,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "View All",
                            color = Color(0xFF818CF8),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "View All Link",
                            tint = Color(0xFF818CF8),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Main Glassmorphic Card (fully responsive without static heights)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(30.dp))
                .combinedClickable(
                    onClick = { onClick() },
                    onLongClick = { menuExpanded = true }
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF3B82F6).copy(alpha = 0.40f), // Beautiful vibrant blue outline
                            Color(0xFF1D4ED8).copy(alpha = 0.10f)
                        )
                    ),
                    shape = RoundedCornerShape(30.dp)
                ),
            shape = RoundedCornerShape(30.dp),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFF0A0F1D).copy(alpha = 0.75f) // Absolute pixel perfect deep glassmorphism
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // FIRST ROW: Icon, Device Details, and Chevron + Three Dot Menu
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left: Gradient mobile circular icon
                    Box(
                        modifier = Modifier
                            .size(phoneIconSize)
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF5F5AF0), // Gradient top left
                                        Color(0xFF2E227E)  // Gradient bottom right
                                    )
                                ),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Smartphone,
                            contentDescription = "Device icon",
                            tint = Color.White,
                            modifier = Modifier.size(if (phoneIconSize <= 60.dp) 28.dp else 34.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    // Center Details: Name (White) & Problem Subtitle (Gray)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "$brand $modelName",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 18.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = problem,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                color = Color(0xFF94A3B8), // Custom gray
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (date.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatDateString(date),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    color = Color(0xFFCBD5E1), // light gray (Slate 200)
                                    fontWeight = FontWeight.Normal
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Right Section: Context Menu Trigger and Arrow Icon
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box {
                            IconButton(
                                onClick = { menuExpanded = !menuExpanded },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = "Options menu",
                                    tint = Color.White.copy(alpha = 0.7f)
                                )
                            }

                            // Material 3 Dropdown Menu with premium look
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                modifier = Modifier.background(Color(0xFF1E293B))
                            ) {
                                DropdownMenuItem(
                                    text = { Text("✏️  Edit Repair", color = Color.White, fontWeight = FontWeight.Medium) },
                                    onClick = {
                                        menuExpanded = false
                                        onEditClick()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("🔄  Update Repair", color = Color.White, fontWeight = FontWeight.Medium) },
                                    onClick = {
                                        menuExpanded = false
                                        onUpdateClick()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("🗑  Delete Repair", color = Color(0xFFEF4444), fontWeight = FontWeight.Bold) },
                                    onClick = {
                                        menuExpanded = false
                                        onDeleteClick()
                                    }
                                )
                            }
                        }

                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Detail pointer",
                            tint = Color.White.copy(alpha = 0.4f),
                            modifier = Modifier
                                .size(24.dp)
                                .clickable { onClick() }
                        )
                    }
                }

                // SECOND ROW: Inner container for Three Metric Columns with weight
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = Color(0xFF0F172A).copy(alpha = 0.4f),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.05f),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        // Section 1: Customer Paid (Weight 1f)
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = formatRupee(customerAmount),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 17.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Customer Paid",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.sp,
                                    color = Color(0xFF94A3B8),
                                    fontWeight = FontWeight.Normal
                                ),
                                maxLines = 1
                            )
                        }

                        // Divider 1
                        Box(
                            modifier = Modifier
                                .height(32.dp)
                                .width(1.dp)
                                .background(Color.White.copy(alpha = 0.08f))
                        )

                        // Section 2: Cost Price (Weight 1f)
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = formatRupee(costPrice),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 17.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Cost Price",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.sp,
                                    color = Color(0xFF94A3B8),
                                    fontWeight = FontWeight.Normal
                                ),
                                maxLines = 1
                            )
                        }

                        // Divider 2
                        Box(
                            modifier = Modifier
                                .height(32.dp)
                                .width(1.dp)
                                .background(Color.White.copy(alpha = 0.08f))
                        )

                        // Section 3: My Profit (Weight 1f, Color Green)
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = formatRupee(myProfit),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 17.sp,
                                    color = Color(0xFF10B981), // Green
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "My Profit",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.sp,
                                    color = Color(0xFF94A3B8),
                                    fontWeight = FontWeight.Normal
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compatibility wrapper to dynamically bridge RepairJobMinimalCard to the pixel-perfect design
 */
@Composable
fun RepairJobMinimalCard(
    record: RepairRecord,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onUpdateClick: () -> Unit,
    modifier: Modifier = Modifier,
    phoneIconSize: androidx.compose.ui.unit.Dp = 70.dp
) {
    RecentRepairCard(
        brand = record.brand,
        modelName = record.modelName,
        problem = record.problem,
        customerAmount = record.customerAmount,
        costPrice = record.wholesalerAmount,
        myProfit = record.myProfit,
        onEditClick = onEditClick,
        onUpdateClick = onUpdateClick,
        onDeleteClick = onDeleteClick,
        modifier = modifier.testTag("repair_job_${record.id}"),
        onClick = onEditClick,
        date = record.date,
        phoneIconSize = phoneIconSize
    )
}

/**
 * Compatibility wrapper to dynamically bridge the original RepairCard to the pixel-perfect design
 */
@Composable
fun RepairCard(
    brand: String,
    modelName: String,
    problem: String,
    customerAmount: Double,
    costPrice: Double,
    myProfit: Double,
    onEditClick: () -> Unit = {},
    onUpdateClick: () -> Unit = {},
    onDeleteClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    date: String = ""
) {
    RecentRepairCard(
        brand = brand,
        modelName = modelName,
        problem = problem,
        customerAmount = customerAmount,
        costPrice = costPrice,
        myProfit = myProfit,
        onEditClick = onEditClick,
        onUpdateClick = onUpdateClick,
        onDeleteClick = onDeleteClick,
        modifier = modifier,
        onClick = onClick,
        date = date
    )
}
