package com.example

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.RepairRecord
import com.example.ui.RepairRecordViewModel
import java.text.SimpleDateFormat
import java.util.*

enum class DashboardPeriod(val displayName: String) {
    CURRENT_MONTH("Current Month"),
    PREVIOUS_MONTH("Previous Month"),
    LAST_3_MONTHS("Last 3 Months"),
    LAST_6_MONTHS("Last 6 Months"),
    LAST_1_YEAR("Last 1 Year"),
    ALL_TIME("All Time")
}

private fun parseDateStr(dateStr: String): Date? {
    return try {
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(dateStr)
    } catch (e: Exception) {
        null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: RepairRecordViewModel,
    records: List<RepairRecord>,
    onNavigateToTab: (ScreenTab) -> Unit,
    onEditClick: (RepairRecord) -> Unit,
    onUpdateClick: (RepairRecord) -> Unit,
    onDeleteClick: (RepairRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val stats by viewModel.statsState.collectAsState()
    val isSyncEnabled by viewModel.isSyncEnabled.collectAsState()
    val syncStatus by viewModel.syncStatusMessage.collectAsState()
    var isCloudSectionExpanded by remember { mutableStateOf(false) }

    // Today's Date Calculation strings
    val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }
    val currentMonthStr = remember { SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date()) }

    var selectedPeriod by remember { mutableStateOf(DashboardPeriod.CURRENT_MONTH) }
    val receivedList by viewModel.repository.allReceivedAmounts.collectAsState(initial = emptyList())

    val prevMonthStr = remember {
        val cal = Calendar.getInstance()
        cal.add(Calendar.MONTH, -1)
        SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(cal.time)
    }

    val today = remember { Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.time }

    val limit3Months = remember { Calendar.getInstance().apply {
        add(Calendar.MONTH, -3)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.time }

    val limit6Months = remember { Calendar.getInstance().apply {
        add(Calendar.MONTH, -6)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.time }

    val limit1Year = remember { Calendar.getInstance().apply {
        add(Calendar.MONTH, -12)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.time }

    val isRecordInPeriod = remember(currentMonthStr, prevMonthStr, today, limit3Months, limit6Months, limit1Year) {
        { dateStr: String, period: DashboardPeriod ->
            when (period) {
                DashboardPeriod.CURRENT_MONTH -> dateStr.startsWith(currentMonthStr)
                DashboardPeriod.PREVIOUS_MONTH -> dateStr.startsWith(prevMonthStr)
                DashboardPeriod.LAST_3_MONTHS -> {
                    val rDate = parseDateStr(dateStr)
                    rDate != null && !rDate.before(limit3Months) && !rDate.after(today)
                }
                DashboardPeriod.LAST_6_MONTHS -> {
                    val rDate = parseDateStr(dateStr)
                    rDate != null && !rDate.before(limit6Months) && !rDate.after(today)
                }
                DashboardPeriod.LAST_1_YEAR -> {
                    val rDate = parseDateStr(dateStr)
                    rDate != null && !rDate.before(limit1Year) && !rDate.after(today)
                }
                DashboardPeriod.ALL_TIME -> true
            }
        }
    }

    val filteredRecords = remember(records, selectedPeriod, isRecordInPeriod) {
        records.filter { isRecordInPeriod(it.date, selectedPeriod) }
    }

    val filteredReceivedList = remember(receivedList, selectedPeriod, isRecordInPeriod) {
        receivedList.filter { isRecordInPeriod(it.date, selectedPeriod) }
    }

    val totalCustomerCash = remember(filteredRecords) {
        filteredRecords.sumOf { it.customerAmount }
    }
    val totalWholesalerCost = remember(filteredRecords) {
        filteredRecords.sumOf { it.wholesalerAmount }
    }
    val netProfit = remember(totalCustomerCash, totalWholesalerCost) {
        totalCustomerCash - totalWholesalerCost
    }
    val myProfit = remember(netProfit) {
        netProfit / 2.0
    }
    val totalReceived = remember(filteredReceivedList) {
        filteredReceivedList.sumOf { it.amountReceived }
    }
    val availableBalance = remember(myProfit, totalReceived) {
        myProfit - totalReceived
    }
    val totalJobs = remember(filteredRecords) {
        filteredRecords.size
    }

    Scaffold(
        topBar = {
            CustomTopAppBar(
                title = "Mobile Repair Hub",
                icon = Icons.Default.Build,
                actions = {
                    IconButton(onClick = { isCloudSectionExpanded = !isCloudSectionExpanded }) {
                        Icon(
                            imageVector = if (isSyncEnabled) Icons.Default.CloudDone else Icons.Default.CloudQueue,
                            contentDescription = "Cloud integration settings",
                            tint = if (isSyncEnabled) Color(0xFF818CF8) else Color.White.copy(alpha = 0.5f)
                        )
                    }
                    IconButton(
                        onClick = { viewModel.logoutUser() },
                        modifier = Modifier.testTag("btn_logout")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ExitToApp,
                            contentDescription = "Logout",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            )
        },
        containerColor = Color(0xFF030712), // Matching Deep Dark UI background
        modifier = modifier
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF0B1229).copy(alpha = 0.8f),
                            Color(0xFF030712)
                        )
                    )
                )
                .testTag("home_scrollable_content"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Visual Sync expansion card
            item {
                AnimatedVisibility(visible = isCloudSectionExpanded) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color(0xFF1E293B).copy(alpha = 0.9f)
                        ),
                        modifier = Modifier.padding(bottom = 8.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Cloud Configuration", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                IconButton(onClick = { isCloudSectionExpanded = false }) {
                                    Icon(Icons.Default.Close, "Close", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                            FirebaseSyncCard(viewModel = viewModel)
                        }
                    }
                }
            }

            // Dashboard Period Filter Card
            item {
                var expanded by remember { mutableStateOf(false) }
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF1E293B).copy(alpha = 0.5f)
                    ),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Dashboard Period : ${selectedPeriod.displayName}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )

                        Box(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            @OptIn(ExperimentalMaterial3Api::class)
                            ExposedDropdownMenuBox(
                                expanded = expanded,
                                onExpandedChange = { expanded = it },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = selectedPeriod.displayName,
                                    onValueChange = {},
                                    readOnly = true,
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(),
                                    shape = RoundedCornerShape(12.dp),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    ),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                        unfocusedBorderColor = Color.White.copy(alpha = 0.15f),
                                        focusedContainerColor = Color.Black.copy(alpha = 0.2f),
                                        unfocusedContainerColor = Color.Black.copy(alpha = 0.1f)
                                    )
                                )

                                ExposedDropdownMenu(
                                    expanded = expanded,
                                    onDismissRequest = { expanded = false },
                                    modifier = Modifier
                                        .background(Color(0xFF0F172A))
                                        .border(
                                            BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                            RoundedCornerShape(12.dp)
                                        )
                                ) {
                                    DashboardPeriod.values().forEach { period ->
                                        val isSelected = period == selectedPeriod
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = period.displayName,
                                                    style = if (isSelected) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium,
                                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White
                                                )
                                            },
                                            onClick = {
                                                selectedPeriod = period
                                                expanded = false
                                            },
                                            modifier = Modifier.background(
                                                if (isSelected) Color.White.copy(alpha = 0.08f) else Color.Transparent
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Dashboard cards (2 columns, 3 rows) using Neon Gradient aesthetics
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Row 1: Available Balance, Total Received
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        DashboardCard(
                            title = "Available Balance",
                            value = String.format(Locale.getDefault(), "₹%,.2f", availableBalance),
                            icon = Icons.Default.AccountBalanceWallet,
                            backgroundGradient = Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFFEC4899))), // Purple Gradient
                            glowColor = Color(0xFF8B5CF6),
                            modifier = Modifier.weight(1f),
                            subText = "Current Wallet Balance",
                            graphPoints = listOf(0.1f, 0.4f, 0.3f, 0.6f, 0.5f, 0.8f, 0.7f, 1.0f)
                        )
                        DashboardCard(
                            title = "Total Received",
                            value = String.format(Locale.getDefault(), "₹%,.2f", totalReceived),
                            icon = Icons.Default.CurrencyRupee,
                            backgroundGradient = Brush.linearGradient(listOf(Color(0xFF3B82F6), Color(0xFF06B6D4))), // Blue Gradient
                            glowColor = Color(0xFF3B82F6),
                            modifier = Modifier.weight(1f),
                            subText = when(selectedPeriod) {
                                DashboardPeriod.CURRENT_MONTH -> "Withdrawn This Month"
                                DashboardPeriod.PREVIOUS_MONTH -> "Withdrawn Prev Month"
                                else -> "Received (${selectedPeriod.displayName})"
                            },
                            graphPoints = listOf(0.2f, 0.3f, 0.5f, 0.4f, 0.7f, 0.6f, 0.9f, 0.8f)
                        )
                    }

                    // Row 2: Net Profit, My Profit (50%)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        DashboardCard(
                            title = "Net Profit",
                            value = String.format(Locale.getDefault(), "₹%,.2f", netProfit),
                            icon = Icons.Default.TrendingUp,
                            backgroundGradient = Brush.linearGradient(listOf(Color(0xFF10B981), Color(0xFF34D399))), // Green Gradient
                            glowColor = Color(0xFF10B981),
                            modifier = Modifier.weight(1f),
                            subText = "Total Business Net",
                            graphPoints = listOf(0.3f, 0.2f, 0.4f, 0.5f, 0.3f, 0.6f, 0.5f, 0.8f)
                        )
                        DashboardCard(
                            title = "My Profit (50%)",
                            value = String.format(Locale.getDefault(), "₹%,.2f", myProfit),
                            icon = Icons.Default.Person,
                            backgroundGradient = Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFEF4444))), // Orange Gradient
                            glowColor = Color(0xFFF59E0B),
                            modifier = Modifier.weight(1f),
                            subText = "50% Share",
                            graphPoints = listOf(0.1f, 0.2f, 0.3f, 0.4f, 0.2f, 0.5f, 0.6f, 0.7f)
                        )
                    }

                    // Row 3: Customer Cash, Wholesaler Cost
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        DashboardCard(
                            title = "Customer Cash",
                            value = String.format(Locale.getDefault(), "₹%,.2f", totalCustomerCash),
                            icon = Icons.Default.CurrencyRupee,
                            backgroundGradient = Brush.linearGradient(listOf(Color(0xFFEC4899), Color(0xFFF43F5E))), // Pink Gradient
                            glowColor = Color(0xFFEC4899),
                            modifier = Modifier.weight(1f),
                            subText = "Total Repair Jobs: $totalJobs",
                            graphPoints = listOf(0.2f, 0.3f, 0.4f, 0.3f, 0.5f, 0.6f, 0.5f, 0.7f)
                        )
                        DashboardCard(
                            title = "Wholesaler Cost",
                            value = String.format(Locale.getDefault(), "₹%,.2f", totalWholesalerCost),
                            icon = Icons.Default.ShoppingCart,
                            backgroundGradient = Brush.linearGradient(listOf(Color(0xFF6366F1), Color(0xFF3B82F6))), // Indigo Gradient
                            glowColor = Color(0xFF6366F1),
                            modifier = Modifier.weight(1f),
                            subText = "Total Parts Cost",
                            graphPoints = listOf(0.4f, 0.3f, 0.5f, 0.4f, 0.6f, 0.5f, 0.8f, 0.7f)
                        )
                    }
                }
            }

            // Weekly Profit Chart Section
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Weekly Profit Performance",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            val weeklyData = remember(records) {
                                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                                val dayLabelSdf = SimpleDateFormat("EEE", Locale.getDefault())
                                val points = mutableListOf<Pair<String, Double>>()

                                // Generate last 7 calendar days
                                for (i in 6 downTo 0) {
                                    val cal = Calendar.getInstance()
                                    cal.add(Calendar.DAY_OF_YEAR, -i)
                                    val dateKey = sdf.format(cal.time)
                                    val label = dayLabelSdf.format(cal.time)
                                    val profitSum = records.filter { it.date == dateKey }.sumOf { it.myProfit }
                                    points.add(label to profitSum)
                                }
                                points
                            }

                            ProfitBarChart(dataPoints = weeklyData)
                        }
                    }
                }
            }

            // Recent Repair Jobs Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Repair Jobs",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )
                    TextButton(onClick = { onNavigateToTab(ScreenTab.SEARCH) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("View All ", color = Color(0xFF818CF8), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Icon(
                                imageVector = Icons.Default.ArrowForward,
                                contentDescription = "View All",
                                tint = Color(0xFF818CF8),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Recent jobs lists (Limit to last 5)
            if (records.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B).copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("No repair jobs logged yet.", color = Color.White.copy(alpha = 0.6f))
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { onNavigateToTab(ScreenTab.NEW_ENTRY) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5))
                            ) {
                                Text("Add Your First Repair", color = Color.White)
                            }
                        }
                    }
                }
            } else {
                items(records.take(5), key = { it.id }) { record ->
                    RepairJobMinimalCard(
                        record = record,
                        onEditClick = { onEditClick(record) },
                        onUpdateClick = { onUpdateClick(record) },
                        onDeleteClick = { onDeleteClick(record) }
                    )
                }
            }
        }
    }
}
