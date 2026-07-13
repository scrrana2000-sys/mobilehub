@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.example

import android.app.DatePickerDialog
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.RepairRecord
import com.example.data.ReceivedAmountEntity
import com.example.ui.RepairRecordViewModel
import com.example.ui.RepairRecordViewModelFactory
import com.example.ui.theme.MyApplicationTheme
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {

    private val viewModel: RepairRecordViewModel by viewModels {
        RepairRecordViewModelFactory((application as RepairRecordApplication).repository, application)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        enableEdgeToEdge()
        setContent {
            // Force Dark Theme to accommodate User Request perfectly
            MyApplicationTheme(darkTheme = true) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainAppContainer(viewModel = viewModel)
                }
            }
        }
    }
}

enum class ScreenTab(val title: String, val icon: ImageVector, val testTag: String) {
    HOME("Home", Icons.Default.Home, "tab_home"),
    NEW_ENTRY("New Entry", Icons.Default.Add, "tab_new_entry"),
    DAILY("Daily", Icons.Default.CalendarToday, "tab_daily"),
    MONTHLY("Monthly", Icons.Default.DateRange, "tab_monthly"),
    AMOUNT_RECEIVED("Wallet", Icons.Default.AccountBalanceWallet, "tab_amount_received"),
    SEARCH("Search", Icons.Default.Search, "tab_search")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppContainer(
    viewModel: RepairRecordViewModel,
    modifier: Modifier = Modifier
) {
    val isLoggedIn by viewModel.isLoggedIn.collectAsState()

    if (!isLoggedIn) {
        com.example.ui.LoginScreen(
            viewModel = viewModel,
            onLoginSuccess = {
                // Session is saved, collected flow updates isLoggedIn
            },
            modifier = modifier
        )
    } else {
        var selectedTab by remember { mutableStateOf(ScreenTab.HOME) }
        val context = LocalContext.current
        val records by viewModel.recordsState.collectAsState()
        val allReceivedAmounts by viewModel.repository.allReceivedAmounts.collectAsState(initial = emptyList())

        // Automatic cloud sync on app startup
        LaunchedEffect(Unit) {
            if (viewModel.isSyncEnabled.value) {
                viewModel.syncWithFirebase()
            }
        }

        // Dialog State
        var tabEditingRecord by remember { mutableStateOf<RepairRecord?>(null) }
        var recordToUpdate by remember { mutableStateOf<RepairRecord?>(null) }
        var recordToDelete by remember { mutableStateOf<RepairRecord?>(null) }

        Scaffold(
            bottomBar = {
                BottomNavigationBar(
                    selectedTab = selectedTab,
                    onTabSelected = {
                        if (it == ScreenTab.NEW_ENTRY && selectedTab != ScreenTab.NEW_ENTRY) {
                            tabEditingRecord = null
                        }
                        selectedTab = it
                    }
                )
            },
            modifier = modifier
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (selectedTab) {
                    ScreenTab.HOME -> HomeScreen(
                        viewModel = viewModel,
                        records = records,
                        onNavigateToTab = { selectedTab = it },
                        onEditClick = { record ->
                            tabEditingRecord = record
                            selectedTab = ScreenTab.NEW_ENTRY
                        },
                        onUpdateClick = { record ->
                            recordToUpdate = record
                        },
                        onDeleteClick = { recordToDelete = it }
                    )
                    ScreenTab.NEW_ENTRY -> NewEntryTabScreen(
                        viewModel = viewModel,
                        editingRecord = tabEditingRecord,
                        onSaveSuccess = {
                            tabEditingRecord = null
                            selectedTab = ScreenTab.HOME
                            Toast.makeText(context, "Repair Record Saved Successfully!", Toast.LENGTH_SHORT).show()
                        }
                    )
                    ScreenTab.DAILY -> DailyTabScreen(
                        records = records,
                        allReceivedAmounts = allReceivedAmounts,
                        onEditClick = { record ->
                            tabEditingRecord = record
                            selectedTab = ScreenTab.NEW_ENTRY
                        },
                        onUpdateClick = { record ->
                            recordToUpdate = record
                        },
                        onDeleteClick = { recordToDelete = it },
                        onNavigateToNewEntry = {
                            tabEditingRecord = null
                            selectedTab = ScreenTab.NEW_ENTRY
                        }
                    )
                    ScreenTab.MONTHLY -> MonthlyTabScreen(
                        records = records,
                        allReceivedAmounts = allReceivedAmounts,
                        onEditClick = { record ->
                            tabEditingRecord = record
                            selectedTab = ScreenTab.NEW_ENTRY
                        },
                        onUpdateClick = { record ->
                            recordToUpdate = record
                        },
                        onDeleteClick = { recordToDelete = it }
                    )
                    ScreenTab.AMOUNT_RECEIVED -> AmountReceivedTabScreen(
                        viewModel = viewModel
                    )
                    ScreenTab.SEARCH -> SearchTabScreen(
                        records = records,
                        onEditClick = { record ->
                            tabEditingRecord = record
                            selectedTab = ScreenTab.NEW_ENTRY
                        },
                        onUpdateClick = { record ->
                            recordToUpdate = record
                        },
                        onDeleteClick = { recordToDelete = it }
                    )
                }
            }
        }

        // Common Dialogs
        recordToUpdate?.let { record ->
            UpdateRecordDialog(
                record = record,
                onDismiss = { recordToUpdate = null },
                onSave = { problem, custAmt, wholAmt ->
                    viewModel.updateRecord(
                        id = record.id,
                        date = record.date,
                        brand = record.brand,
                        modelName = record.modelName,
                        problem = problem,
                        customerAmount = custAmt,
                        wholesalerAmount = wholAmt,
                        existingFirebaseId = record.firebaseId
                    )
                    recordToUpdate = null
                    Toast.makeText(context, "Record updated successfully!", Toast.LENGTH_SHORT).show()
                    viewModel.syncWithFirebase()
                }
            )
        }

        recordToDelete?.let { record ->
            AlertDialog(
                onDismissRequest = { recordToDelete = null },
                title = { Text("Delete Repair Job", fontWeight = FontWeight.Bold) },
                text = { Text("Delete this repair record?") },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.deleteRecord(record)
                            recordToDelete = null
                            Toast.makeText(context, "Record deleted successfully", Toast.LENGTH_SHORT).show()
                            viewModel.syncWithFirebase()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Delete")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { recordToDelete = null }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

// --------------------------------------------------------------------------
// CUSTOM TOP APP BAR
// --------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomTopAppBar(
    title: String,
    icon: ImageVector? = null,
    navigationIcon: @Composable (() -> Unit)? = null,
    actions: @Composable (RowScope.() -> Unit)? = null
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(70.dp),
        color = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp),
        tonalElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (navigationIcon != null) {
                navigationIcon()
                Spacer(modifier = Modifier.width(8.dp))
            }
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (actions != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    actions()
                }
            }
        }
    }
}

// HomeScreen is imported/resolved from HomeScreen.kt

// --------------------------------------------------------------------------
// REPAIR TYPE SELECTOR DESIGN AND DATA UTILITIES
// --------------------------------------------------------------------------
val predefinedRepairOptions = listOf(
    "Display",
    "Battery",
    "Charging IC",
    "CC Board",
    "Back Panel",
    "Display Gum",
    "Motherboard Issue",
    "Camera Issue",
    "Speaker Issue",
    "Mic Issue",
    "Charging Pin",
    "Touch Issue",
    "Network Issue",
    "Software Issue",
    "Water Damage",
    "Dead Phone",
    "Fingerprint Sensor",
    "Face ID Issue",
    "SIM Tray",
    "On Off Strip",
    "Outer Button",
    "Middle Frame",
    "Others"
)

private fun getRepairIcon(option: String): ImageVector {
    return when (option) {
        "Display" -> Icons.Default.Screenshot
        "Battery" -> Icons.Default.BatteryAlert
        "Charging IC" -> Icons.Default.FlashOn
        "CC Board" -> Icons.Default.DeveloperMode
        "Back Panel" -> Icons.Default.Layers
        "Display Gum" -> Icons.Default.FormatPaint
        "Motherboard Issue" -> Icons.Default.Settings
        "Camera Issue" -> Icons.Default.CameraAlt
        "Speaker Issue" -> Icons.Default.VolumeUp
        "Mic Issue" -> Icons.Default.Mic
        "Charging Pin" -> Icons.Default.Usb
        "Touch Issue" -> Icons.Default.TouchApp
        "Network Issue" -> Icons.Default.Wifi
        "Software Issue" -> Icons.Default.Code
        "Water Damage" -> Icons.Default.Opacity
        "Dead Phone" -> Icons.Default.PowerOff
        "Fingerprint Sensor" -> Icons.Default.Fingerprint
        "Face ID Issue" -> Icons.Default.Face
        "SIM Tray" -> Icons.Default.SdCard
        "On Off Strip" -> Icons.Default.PowerSettingsNew
        "Outer Button" -> Icons.Default.RadioButtonChecked
        "Middle Frame" -> Icons.Default.CropFree
        else -> Icons.Default.Build
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepairTypeSelector(
    selectedTypes: Set<String>,
    onToggleType: (String) -> Unit,
    customOthersText: String,
    onCustomOthersTextChange: (String) -> Unit,
    error: Boolean,
    modifier: Modifier = Modifier,
    searchFocusRequester: FocusRequester? = null,
    onNextFocus: (() -> Unit)? = null
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var expanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredOptions = remember(searchQuery) {
        if (searchQuery.isBlank()) {
            predefinedRepairOptions
        } else {
            predefinedRepairOptions.filter { it.contains(searchQuery, ignoreCase = true) }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Repair Type",
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        // Dropdown triggering text box
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    expanded = true
                },
                placeholder = {
                    if (selectedTypes.isEmpty()) {
                        Text("Search & select repair types...", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp))
                    } else {
                        Text("Search more repair types...", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp))
                    }
                },
                leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(20.dp)) },
                trailingIcon = {
                    IconButton(onClick = { expanded = !expanded }) {
                        Icon(
                            imageVector = if (expanded) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                            contentDescription = "Toggle dropdown"
                        )
                    }
                },
                isError = error,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(
                    onNext = { 
                        if (onNextFocus != null) {
                            onNextFocus()
                        } else {
                            focusManager.moveFocus(FocusDirection.Down)
                        }
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(searchFocusRequester ?: remember { FocusRequester() })
                    .testTag("repair_type_trigger_field"),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                )
            )

            // Overlap Dropdown Search List
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = {
                    expanded = false
                    searchQuery = "" // reset search when dismissing dropdown
                },
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .heightIn(max = 280.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.95f))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
            ) {
                if (filteredOptions.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text("No matching types found", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                        onClick = {}
                    )
                } else {
                    filteredOptions.forEach { option ->
                        val isSelected = selectedTypes.contains(option)
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { 
                                            onToggleType(option)
                                            expanded = false
                                            searchQuery = ""
                                            onNextFocus?.invoke()
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary)
                                    )
                                    Icon(
                                        imageVector = getRepairIcon(option),
                                        contentDescription = null,
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = option,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            },
                            onClick = { 
                                onToggleType(option)
                                expanded = false
                                searchQuery = ""
                                onNextFocus?.invoke()
                            }
                        )
                    }
                }
            }
        }

        // Selected chips flow display list
        if (selectedTypes.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                selectedTypes.forEach { type ->
                    InputChip(
                        selected = true,
                        onClick = { onToggleType(type) },
                        label = { Text(type, style = MaterialTheme.typography.bodySmall) },
                        leadingIcon = {
                            Icon(
                                imageVector = getRepairIcon(type),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove",
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { onToggleType(type) }
                            )
                        },
                        colors = InputChipDefaults.inputChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("repair_chip_$type")
                    )
                }
            }
        }

        // Reveal text input description details if Others is selected
        if (selectedTypes.contains("Others")) {
            OutlinedTextField(
                value = customOthersText,
                onValueChange = onCustomOthersTextChange,
                label = { Text("Describe custom repair / Other issue") },
                placeholder = { Text("e.g. broken glass housing replacement, thermal paste") },
                leadingIcon = { Icon(Icons.Default.Build, null, modifier = Modifier.size(20.dp)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_others_input"),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                )
            )
        }

        if (error) {
            Text(
                text = "Please select at least one repair type",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

// --------------------------------------------------------------------------
// 2. NEW ENTRY FORM TAB SCREENS
// --------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewEntryTabScreen(
    viewModel: RepairRecordViewModel,
    editingRecord: RepairRecord? = null,
    onSaveSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val brandFocusRequester = remember { FocusRequester() }
    val repairTypeFocusRequester = remember { FocusRequester() }
    val customerAmountFocusRequester = remember { FocusRequester() }
    val wholesalerAmountFocusRequester = remember { FocusRequester() }
    val saveButtonFocusRequester = remember { FocusRequester() }

    // Fields
    var date by remember(editingRecord) { mutableStateOf(editingRecord?.date ?: SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())) }
    var brand by rememberSaveable(key = editingRecord?.id?.toString()) { mutableStateOf(editingRecord?.brand ?: "") }
    var customBrand by remember(editingRecord) { mutableStateOf("") }
    var modelName by remember(editingRecord) { mutableStateOf(editingRecord?.modelName ?: "") }
    var customModelName by remember(editingRecord) {
        val mappedModels = listOf("iPhone 15 Pro Max", "iPhone 15 Pro", "iPhone 15", "iPhone 14 Pro Max", "iPhone 14 Pro", "iPhone 13", "iPad Pro", "iPad Air", "Galaxy S24 Ultra", "Galaxy S24+", "Galaxy S24", "Galaxy S23 Ultra", "Galaxy S23", "Galaxy A54", "Galaxy Flip 5", "Galaxy Fold 5", "Pixel 8 Pro", "Pixel 8", "Pixel 7a", "Pixel 7 Pro", "Pixel Fold", "Xiaomi 14 Pro", "Redmi Note 13 Pro", "Poco F5", "OnePlus 12", "OnePlus 11", "OnePlus Nord N30")
        val isCustom = editingRecord != null && !mappedModels.contains(editingRecord.modelName)
        mutableStateOf(if (isCustom) editingRecord!!.modelName else "")
    }

    // Validation
    var brandError by remember { mutableStateOf(false) }
    var modelError by remember { mutableStateOf(false) }
    var problemError by remember { mutableStateOf(false) }
    var customerError by remember { mutableStateOf(false) }
    var wholesalerError by remember { mutableStateOf(false) }

    var selectedProblems by remember(editingRecord) {
        val selected = mutableSetOf<String>()
        if (editingRecord != null) {
            val list = editingRecord.problem.split(", ").map { it.trim() }
            val availProblems = predefinedRepairOptions.filter { it != "Others" }
            list.forEach { p ->
                if (availProblems.contains(p)) {
                    selected.add(p)
                } else if (p.isNotEmpty() && p != "Others") {
                    selected.add("Others")
                }
            }
        }
        mutableStateOf(selected.toSet())
    }

    var customOthersText by remember(editingRecord) {
        val text = if (editingRecord != null) {
            val list = editingRecord.problem.split(", ").map { it.trim() }
            val availProblems = predefinedRepairOptions.filter { it != "Others" }
            val others = list.filter { !availProblems.contains(it) }
            others.joinToString(", ")
        } else ""
        mutableStateOf(text)
    }

    val problem = remember(selectedProblems, customOthersText) {
        val list = selectedProblems.filter { it != "Others" }.toMutableList()
        if (selectedProblems.contains("Others") && customOthersText.isNotBlank()) {
            list.add(customOthersText)
        } else if (selectedProblems.contains("Others")) {
            list.add("Others")
        }
        list.joinToString(", ")
    }

    val onToggleType = { type: String ->
        val updated = selectedProblems.toMutableSet()
        if (updated.contains(type)) {
            updated.remove(type)
        } else {
            updated.add(type)
        }
        selectedProblems = updated
        if (problemError && updated.isNotEmpty()) {
            problemError = false
        }
    }

    var customerAmountStr by remember(editingRecord) {
        mutableStateOf(editingRecord?.customerAmount?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "")
    }
    var wholesalerAmountStr by remember(editingRecord) {
        mutableStateOf(editingRecord?.wholesalerAmount?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "")
    }

    // Calculations
    val customerAmount = remember(customerAmountStr) { customerAmountStr.toDoubleOrNull() ?: 0.0 }
    val wholesalerAmount = remember(wholesalerAmountStr) { wholesalerAmountStr.toDoubleOrNull() ?: 0.0 }
    val netProfit = remember(customerAmount, wholesalerAmount) { customerAmount - wholesalerAmount }
    val myProfit = remember(netProfit) { netProfit / 2.0 }

    val showDatePicker = {
        val cal = Calendar.getInstance()
        val parts = date.split("-")
        if (parts.size == 3) {
            try {
                cal.set(Calendar.YEAR, parts[0].toInt())
                cal.set(Calendar.MONTH, parts[1].toInt() - 1)
                cal.set(Calendar.DAY_OF_MONTH, parts[2].toInt())
            } catch (e: Exception) {}
        }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val formattedMonth = String.format(Locale.getDefault(), "%02d", month + 1)
                val formattedDay = String.format(Locale.getDefault(), "%02d", dayOfMonth)
                date = "$year-$formattedMonth-$formattedDay"
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    // Brands Dropdown state with rememberSaveable
    var brandExpanded by rememberSaveable { mutableStateOf(false) }
    var brandSearchQuery by rememberSaveable(key = editingRecord?.id?.toString()) { mutableStateOf(editingRecord?.brand ?: "") }
    val brandList = listOf(
        "Samsung",
        "Vivo",
        "Xiaomi",
        "Redmi",
        "OPPO",
        "Realme",
        "Apple",
        "OnePlus",
        "Motorola",
        "iQOO",
        "Nothing",
        "Nokia",
        "POCO",
        "Google Pixel",
        "Infinix",
        "Tecno",
        "Lava",
        "Micromax",
        "Honor",
        "Huawei",
        "Asus",
        "Lenovo",
        "Sony",
        "LG",
        "BlackBerry",
        "Jio Phone",
        "Keypad Mobile",
        "Display Gum",
        "Other"
    ).sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it })

    // Brand specific patterns
    val brandModels = mapOf(
        "Apple" to listOf("iPhone 15 Pro Max", "iPhone 15 Pro", "iPhone 15", "iPhone 14 Pro Max", "iPhone 14 Pro", "iPhone 13", "iPad Pro", "iPad Air", "Other (Custom...)"),
        "Samsung" to listOf("Galaxy S24 Ultra", "Galaxy S24+", "Galaxy S24", "Galaxy S23 Ultra", "Galaxy S23", "Galaxy A54", "Galaxy Flip 5", "Galaxy Fold 5", "Other (Custom...)"),
        "Google Pixel" to listOf("Pixel 8 Pro", "Pixel 8", "Pixel 7a", "Pixel 7 Pro", "Pixel Fold", "Other (Custom...)"),
        "Xiaomi" to listOf("Xiaomi 14 Pro", "Redmi Note 13 Pro", "Poco F5", "Other (Custom...)"),
        "OnePlus" to listOf("OnePlus 12", "OnePlus 11", "OnePlus Nord N30", "Other (Custom...)")
    )

    val templates by viewModel.templates.collectAsState()
    val isTemplatesLoading by viewModel.isTemplatesLoading.collectAsState()

    val applyTemplateForBrand = remember(templates, editingRecord) {
        { brandName: String ->
            val template = templates[brandName] ?: if (brandName.equals("Display Gum", ignoreCase = true)) {
                com.example.data.FirebaseService.FirebaseRepairTemplate(
                    modelName = "Display Gum",
                    repairType = listOf("Display Gum"),
                    customerAmount = 100.0,
                    wholesalerAmount = 0.0,
                    problem = "Display Gum"
                )
            } else null

            if (template != null) {
                // Auto-fill fields
                // 1. Model Name
                val predefinedModels = brandModels[brandName] ?: emptyList()
                if (predefinedModels.contains(template.modelName)) {
                    modelName = template.modelName
                    customModelName = ""
                } else {
                    modelName = "Other (Custom...)"
                    customModelName = template.modelName
                }

                // 2. Repair Types / Selected Problems
                val predefinedOptionsNoOthers = predefinedRepairOptions.filter { it != "Others" }
                val matchedPredefined = template.repairType.filter { predefinedOptionsNoOthers.contains(it) }.toSet()
                val matchedCustom = template.repairType.filter { !predefinedOptionsNoOthers.contains(it) }

                if (matchedCustom.isNotEmpty()) {
                    selectedProblems = matchedPredefined + "Others"
                    customOthersText = matchedCustom.joinToString(", ")
                } else {
                    selectedProblems = matchedPredefined
                    customOthersText = ""
                }

                if (template.problem.isNotBlank() && template.repairType.isEmpty()) {
                    val problemsList = template.problem.split(", ").map { it.trim() }
                    val matchedProblems = problemsList.filter { predefinedOptionsNoOthers.contains(it) }.toSet()
                    val customProblems = problemsList.filter { !predefinedOptionsNoOthers.contains(it) }
                    if (customProblems.isNotEmpty()) {
                        selectedProblems = matchedProblems + "Others"
                        customOthersText = customProblems.joinToString(", ")
                    } else {
                        selectedProblems = matchedProblems
                        customOthersText = ""
                    }
                }

                // 3. Customer Amount Paid
                customerAmountStr = if (template.customerAmount % 1.0 == 0.0) {
                    template.customerAmount.toInt().toString()
                } else {
                    template.customerAmount.toString()
                }

                // 4. Wholesaler Parts Cost
                wholesalerAmountStr = if (template.wholesalerAmount % 1.0 == 0.0) {
                    template.wholesalerAmount.toInt().toString()
                } else {
                    template.wholesalerAmount.toString()
                }
                
                Toast.makeText(context, "Loaded default template for $brandName", Toast.LENGTH_SHORT).show()
            } else {
                if (editingRecord == null) {
                    modelName = ""
                    customModelName = ""
                    selectedProblems = emptySet()
                    customOthersText = ""
                    customerAmountStr = ""
                    wholesalerAmountStr = ""
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadTemplatesIfNeeded()
    }

    LaunchedEffect(templates, brand) {
        if (brand.isNotBlank() && editingRecord == null && modelName.isBlank() && customerAmountStr.isBlank() && wholesalerAmountStr.isBlank()) {
            applyTemplateForBrand(brand)
        }
    }

    var modelExpanded by remember { mutableStateOf(false) }
    val currentAvailableModels = brandModels[brand] ?: emptyList()

    Scaffold(
        topBar = {
            CustomTopAppBar(
                title = "Add Phone Repair Job",
                icon = Icons.Default.Add
            )
        },
        modifier = modifier
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (isTemplatesLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(4.dp))
                        .testTag("templates_loading_indicator"),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            // Live profit preview panel inside form
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (netProfit >= 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                ),
                modifier = Modifier.fillMaxWidth().testTag("preview_profit_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "LIVE REPAIR STATEMENT",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (netProfit >= 0) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Customer Payment", style = MaterialTheme.typography.bodySmall, color = if (netProfit >= 0) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f))
                            Text(String.format(Locale.getDefault(), "₹%,.2f", customerAmount), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = if (netProfit >= 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.error)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("My Profit Share (50%)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = if (netProfit >= 0) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f))
                            Text(String.format(Locale.getDefault(), "₹%,.2f", myProfit), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = if (netProfit >= 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.error)
                        }
                    }
                    if (netProfit < 0) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Parts Cost exceeds customer amount!", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Input fields Form Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Date Field
                    OutlinedTextField(
                        value = date,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Date") },
                        leadingIcon = { Icon(Icons.Default.CalendarToday, null) },
                        trailingIcon = { TextButton(onClick = showDatePicker) { Text("CHANGE") } },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                        modifier = Modifier.fillMaxWidth().clickable { showDatePicker() },
                        enabled = false,
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledTextColor = MaterialTheme.colorScheme.onSurface,
                            disabledBorderColor = MaterialTheme.colorScheme.outline,
                            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            disabledLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )

                    // Brand Dropdown Selection Box with Search Enabled
                    Box(modifier = Modifier.fillMaxWidth()) {
                        @OptIn(ExperimentalMaterial3Api::class)
                        ExposedDropdownMenuBox(
                            expanded = brandExpanded,
                            onExpandedChange = { brandExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = brandSearchQuery,
                                onValueChange = {
                                    brandSearchQuery = it
                                    brandExpanded = true
                                    if (it.isNotBlank()) {
                                        brandError = false
                                    }
                                },
                                label = { Text("Brand") },
                                leadingIcon = { Icon(Icons.Default.PhoneAndroid, null) },
                                trailingIcon = {
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = brandExpanded)
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(
                                    onNext = { 
                                        repairTypeFocusRequester.requestFocus()
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor()
                                    .focusRequester(brandFocusRequester)
                                    .testTag("brand_dropdown_input"),
                                isError = brandError,
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = if (brandError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = if (brandError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
                                )
                            )

                            val filteredBrands = remember(brandSearchQuery) {
                                if (brandSearchQuery.isEmpty()) {
                                    brandList
                                } else {
                                    brandList.filter { it.contains(brandSearchQuery, ignoreCase = true) }
                                }
                            }

                            if (brandExpanded) {
                                ExposedDropdownMenu(
                                    expanded = brandExpanded,
                                    onDismissRequest = {
                                        brandExpanded = false
                                    },
                                    modifier = Modifier.fillMaxWidth(0.85f)
                                ) {
                                    if (filteredBrands.isEmpty()) {
                                        DropdownMenuItem(
                                            text = { Text("No brands found") },
                                            onClick = {},
                                            enabled = false
                                        )
                                    } else {
                                        filteredBrands.forEach { item ->
                                            DropdownMenuItem(
                                                text = { Text(item) },
                                                onClick = {
                                                    brand = item
                                                    brandSearchQuery = item
                                                    brandError = false
                                                    brandExpanded = false
                                                    // Reset model when brand shifts
                                                    modelName = ""
                                                    customModelName = ""
                                                    applyTemplateForBrand(item)
                                                    // Automatically move focus to Repair Type!
                                                    repairTypeFocusRequester.requestFocus()
                                                },
                                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Optional manual custom brand entry
                    if (brand == "Other") {
                        OutlinedTextField(
                            value = customBrand,
                            onValueChange = {
                                customBrand = it
                                if (brandError && it.isNotBlank()) {
                                    brandError = false
                                }
                            },
                            label = { Text("Custom Brand Name") },
                            placeholder = { Text("e.g. Motorola, Asus, Sony") },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                            modifier = Modifier.fillMaxWidth().testTag("custom_brand_input"),
                            singleLine = true
                        )
                    }

                    // Model Dropdown selection box (only shown if there are available prepopulated models)
                    if (brand.isNotEmpty() && brand != "Other" && currentAvailableModels.isNotEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = modelName,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Model") },
                                leadingIcon = { Icon(Icons.Default.MobileFriendly, null) },
                                trailingIcon = { IconButton(onClick = { modelExpanded = !modelExpanded }) { Icon(Icons.Default.ArrowDropDown, null) } },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                                modifier = Modifier.fillMaxWidth().clickable { modelExpanded = true },
                                isError = modelError,
                                enabled = false,
                                colors = OutlinedTextFieldDefaults.colors(
                                    disabledTextColor = MaterialTheme.colorScheme.onSurface,
                                    disabledBorderColor = if (modelError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                                    disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    disabledLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                            DropdownMenu(
                                expanded = modelExpanded,
                                onDismissRequest = { modelExpanded = false },
                                modifier = Modifier.fillMaxWidth(0.85f)
                            ) {
                                currentAvailableModels.forEach { item ->
                                    DropdownMenuItem(
                                        text = { Text(item) },
                                        onClick = {
                                            modelName = item
                                            modelError = false
                                            modelExpanded = false
                                            customModelName = ""
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Optional manual model entry
                    if (brand == "Other" || modelName == "Other (Custom...)" || (brand.isNotEmpty() && currentAvailableModels.isEmpty())) {
                        OutlinedTextField(
                            value = customModelName,
                            onValueChange = {
                                customModelName = it
                                if (modelError && it.isNotBlank()) {
                                    modelError = false
                                }
                            },
                            label = { Text("Custom Model Name") },
                            placeholder = { Text("e.g. OnePlus Nord, ROG Phone") },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                            modifier = Modifier.fillMaxWidth().testTag("custom_model_input"),
                            singleLine = true
                        )
                    }

                    // Problem description field
                    RepairTypeSelector(
                        selectedTypes = selectedProblems,
                        onToggleType = onToggleType,
                        customOthersText = customOthersText,
                        onCustomOthersTextChange = { customOthersText = it },
                        error = problemError,
                        modifier = Modifier.testTag("input_problem_desc"),
                        searchFocusRequester = repairTypeFocusRequester,
                        onNextFocus = {
                            customerAmountFocusRequester.requestFocus()
                        }
                    )

                    // Customer Paid Cash Amount
                    OutlinedTextField(
                        value = customerAmountStr,
                        onValueChange = {
                            customerAmountStr = it
                            if (customerError && it.toDoubleOrNull() != null && it.toDouble() >= 0) {
                                customerError = false
                            }
                        },
                        label = { Text("Customer Amount Paid (₹)") },
                        leadingIcon = { Icon(Icons.Default.CurrencyRupee, null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { wholesalerAmountFocusRequester.requestFocus() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(customerAmountFocusRequester)
                            .testTag("input_customer_amount"),
                        isError = customerError,
                        supportingText = { if (customerError) Text("Enter valid numerical amount >= 0", color = MaterialTheme.colorScheme.error) }
                    )

                    // Wholesaler Part Costs
                    OutlinedTextField(
                        value = wholesalerAmountStr,
                        onValueChange = {
                            wholesalerAmountStr = it
                            if (wholesalerError && it.toDoubleOrNull() != null && it.toDouble() >= 0) {
                                wholesalerError = false
                            }
                        },
                        label = { Text("Wholesaler Parts Cost (₹)") },
                        leadingIcon = { Icon(Icons.Default.ShoppingBag, null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { saveButtonFocusRequester.requestFocus() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(wholesalerAmountFocusRequester)
                            .testTag("input_wholesaler_amount"),
                        isError = wholesalerError,
                        supportingText = { if (wholesalerError) Text("Enter valid numerical cost >= 0", color = MaterialTheme.colorScheme.error) }
                    )
                }
            }

            // Save Action Button
            Button(
                onClick = {
                    // Check fields validation
                    val isCustomModel = brand == "Other" ||
                                        modelName == "Other (Custom...)" ||
                                        (brand.isNotEmpty() && currentAvailableModels.isEmpty())
                    val selectedBrand = if (brand == "Other") customBrand.trim() else brand.trim()
                    val selectedModel = if (isCustomModel) customModelName.trim() else modelName.trim()

                    var hasError = false
                    if (selectedBrand.isBlank()) { brandError = true; hasError = true }
                    if (selectedModel.isBlank()) { modelError = true; hasError = true }
                    if (problem.isBlank()) { problemError = true; hasError = true }

                    val custVal = customerAmountStr.toDoubleOrNull()
                    if (custVal == null || custVal < 0) { customerError = true; hasError = true }

                    val wholVal = wholesalerAmountStr.toDoubleOrNull()
                    if (wholVal == null || wholVal < 0) { wholesalerError = true; hasError = true }

                    if (!hasError && custVal != null && wholVal != null) {
                        if (editingRecord != null) {
                            viewModel.updateRecord(
                                id = editingRecord.id,
                                date = date,
                                brand = selectedBrand,
                                modelName = selectedModel,
                                problem = problem,
                                customerAmount = custVal,
                                wholesalerAmount = wholVal,
                                existingFirebaseId = editingRecord.firebaseId
                            )
                        } else {
                            viewModel.insertRecord(
                                date = date,
                                brand = selectedBrand,
                                modelName = selectedModel,
                                problem = problem,
                                customerAmount = custVal,
                                wholesalerAmount = wholVal
                            )
                        }
                        selectedProblems = emptySet()
                        customOthersText = ""
                        brand = ""
                        brandSearchQuery = ""
                        customBrand = ""
                        modelName = ""
                        customModelName = ""
                        customerAmountStr = ""
                        wholesalerAmountStr = ""
                        onSaveSuccess()
                    } else {
                        Toast.makeText(context, "Please correct form entries!", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .focusRequester(saveButtonFocusRequester)
                    .focusable()
                    .testTag("save_record_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Save, null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (editingRecord != null) "Save Changes" else "Save Repair Record",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }

            if (brand.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val isCustomModel = brand == "Other" ||
                                            modelName == "Other (Custom...)" ||
                                            (brand.isNotEmpty() && currentAvailableModels.isEmpty())
                        val selectedBrand = if (brand == "Other") customBrand.trim() else brand.trim()
                        val selectedModel = if (isCustomModel) customModelName.trim() else modelName.trim()

                        if (selectedBrand.isBlank()) {
                            Toast.makeText(context, "Please select or enter a Brand first", Toast.LENGTH_SHORT).show()
                            return@OutlinedButton
                        }
                        if (selectedModel.isBlank()) {
                            Toast.makeText(context, "Please select or enter a Model first", Toast.LENGTH_SHORT).show()
                            return@OutlinedButton
                        }

                        val custVal = customerAmountStr.toDoubleOrNull() ?: 0.0
                        val wholVal = wholesalerAmountStr.toDoubleOrNull() ?: 0.0

                        viewModel.saveAsDefaultTemplate(
                            brand = selectedBrand,
                            modelName = selectedModel,
                            repairTypes = selectedProblems.toList(),
                            customerAmount = custVal,
                            wholesalerAmount = wholVal,
                            problem = problem,
                            onSuccess = {
                                Toast.makeText(context, "Template for $selectedBrand saved as default!", Toast.LENGTH_SHORT).show()
                            },
                            onError = { errorMsg ->
                                Toast.makeText(context, errorMsg, Toast.LENGTH_SHORT).show()
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("save_as_default_template_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.secondary
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                ) {
                    Icon(Icons.Default.Star, null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Save as Default Template",
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp
                    )
                }
            }
        }
    }
}

// --------------------------------------------------------------------------
// 3. DAILY TAB SCREEN
// --------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyTabScreen(
    records: List<RepairRecord>,
    allReceivedAmounts: List<ReceivedAmountEntity> = emptyList(),
    onEditClick: (RepairRecord) -> Unit,
    onUpdateClick: (RepairRecord) -> Unit,
    onDeleteClick: (RepairRecord) -> Unit,
    onNavigateToNewEntry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }
    val readableToday = remember { SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(Date()) }

    val todayRecords = remember(records) {
        records.filter { it.date == todayStr }
    }

    val todayReceived = remember(allReceivedAmounts) {
        allReceivedAmounts.filter { it.date == todayStr }
    }

    val todayProfitSum = remember(todayRecords) {
        todayRecords.sumOf { it.myProfit }
    }

    Scaffold(
        topBar = {
            CustomTopAppBar(
                title = "Daily Repair Profits",
                icon = Icons.Default.CalendarToday,
                actions = {
                    if (todayRecords.isNotEmpty() || todayReceived.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                com.example.utils.PdfExporter.exportDailyPdf(
                                    context = context,
                                    dateStr = todayStr,
                                    records = todayRecords,
                                    receivedAmounts = todayReceived
                                ) { uri ->
                                    if (uri != null) {
                                        Toast.makeText(context, "Today's Daily Report saved to Downloads", Toast.LENGTH_LONG).show()
                                        try {
                                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                                                setDataAndType(uri, "application/pdf")
                                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            context.startActivity(android.content.Intent.createChooser(intent, "Open Daily PDF Report"))
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Saved to Downloads. No PDF viewer installed to open.", Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        Toast.makeText(context, "Failed to export PDF", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.testTag("topbar_export_daily_pdf")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Export Daily PDF Report"
                            )
                        }
                    }
                }
            )
        },
        modifier = modifier
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "Today: $readableToday",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Big daily total profit card
            item {
                Card(
                     modifier = Modifier.fillMaxWidth(),
                     shape = RoundedCornerShape(20.dp),
                     colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("TODAY'S WALLET EARNINGS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f))
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = String.format(Locale.getDefault(), "₹%,.2f", todayProfitSum),
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.testTag("today_wallet_display")
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("${todayRecords.size} jobs done today", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.6f))
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Today's Repair List", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    
                    if (todayRecords.isNotEmpty() || todayReceived.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                com.example.utils.PdfExporter.exportDailyPdf(
                                    context = context,
                                    dateStr = todayStr,
                                    records = todayRecords,
                                    receivedAmounts = todayReceived
                                ) { uri ->
                                    if (uri != null) {
                                        Toast.makeText(context, "Today's Daily Report saved to Downloads", Toast.LENGTH_LONG).show()
                                        try {
                                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                                                setDataAndType(uri, "application/pdf")
                                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            context.startActivity(android.content.Intent.createChooser(intent, "Open Daily PDF Report"))
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Saved to Downloads. No PDF viewer installed to open.", Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        Toast.makeText(context, "Failed to export PDF", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.testTag("button_export_daily_pdf")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Export PDF", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            if (todayRecords.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.EventNote, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("No jobs completed today.", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = onNavigateToNewEntry) {
                                Text("New Entry")
                            }
                        }
                    }
                }
            } else {
                items(todayRecords, key = { it.id }) { record ->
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

// --------------------------------------------------------------------------
// 4. MONTHLY TAB SCREEN
// --------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyTabScreen(
    records: List<RepairRecord>,
    allReceivedAmounts: List<ReceivedAmountEntity>,
    onEditClick: (RepairRecord) -> Unit,
    onUpdateClick: (RepairRecord) -> Unit,
    onDeleteClick: (RepairRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    // Months List Generation dynamically
    val currentYear = Calendar.getInstance().get(Calendar.YEAR)
    val monthsList = remember {
        listOf(
            "01" to "January", "02" to "February", "03" to "March", "04" to "April",
            "05" to "May", "06" to "June", "07" to "July", "08" to "August",
            "09" to "September", "10" to "October", "11" to "November", "12" to "December"
        )
    }

    var selectedMonthIndex by remember {
        mutableStateOf(Calendar.getInstance().get(Calendar.MONTH))
    }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var selectedFilterDate by remember { mutableStateOf<String?>(null) }
    var showHistoryDatePicker by remember { mutableStateOf(false) }

    val selectedMonthCode = monthsList[selectedMonthIndex].first
    val selectedMonthLabel = monthsList[selectedMonthIndex].second
    val targetMonthQuery = "$currentYear-$selectedMonthCode"

    val monthlyRecords = remember(records, targetMonthQuery) {
        records.filter { it.date.startsWith(targetMonthQuery) }
    }

    val displayedRecords = remember(monthlyRecords, selectedFilterDate) {
        if (selectedFilterDate == null) {
            monthlyRecords
        } else {
            monthlyRecords.filter { it.date == selectedFilterDate }
        }
    }

    val monthlyReceived = remember(allReceivedAmounts, targetMonthQuery) {
        allReceivedAmounts.filter { it.date.startsWith(targetMonthQuery) }
    }

    val monthlyProfitSum = remember(monthlyRecords) {
        monthlyRecords.sumOf { it.myProfit }
    }

    Scaffold(
        topBar = {
            CustomTopAppBar(
                title = "Monthly Repair Profits",
                icon = Icons.Default.DateRange,
                actions = {
                    if (monthlyRecords.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                com.example.utils.PdfExporter.exportMonthPdf(
                                    context = context,
                                    monthLabel = selectedMonthLabel,
                                    year = currentYear,
                                    records = monthlyRecords,
                                    receivedAmounts = monthlyReceived
                                ) { uri ->
                                    if (uri != null) {
                                        Toast.makeText(context, "$selectedMonthLabel Report saved to Downloads", Toast.LENGTH_LONG).show()
                                        try {
                                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                                                setDataAndType(uri, "application/pdf")
                                                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            context.startActivity(android.content.Intent.createChooser(intent, "Open PDF Report"))
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "Saved to Downloads. No PDF viewer installed to open.", Toast.LENGTH_SHORT).show()
                                        }
                                    } else {
                                        Toast.makeText(context, "Failed to export PDF", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.testTag("topbar_export_pdf")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Export PDF Report"
                            )
                        }
                    }
                }
            )
        },
        modifier = modifier
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Month Selector Dropdown
            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = "$selectedMonthLabel $currentYear",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Filter Month") },
                        trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) },
                        modifier = Modifier.fillMaxWidth().clickable { dropdownExpanded = true },
                        enabled = false,
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledTextColor = MaterialTheme.colorScheme.onSurface,
                            disabledBorderColor = MaterialTheme.colorScheme.outline,
                            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                    DropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false },
                        modifier = Modifier.fillMaxWidth(0.9f)
                    ) {
                        monthsList.forEachIndexed { idx, pair ->
                            DropdownMenuItem(
                                text = { Text("${pair.second} $currentYear") },
                                onClick = {
                                    selectedMonthIndex = idx
                                    selectedFilterDate = null
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Card 1: MONTHLY WALLET EARNINGS (Purple)
            item {
                DashboardMetricCard(
                    title = "MONTHLY WALLET EARNINGS",
                    value = String.format(Locale.getDefault(), "₹%,.2f", monthlyProfitSum),
                    icon = Icons.Default.AccountBalanceWallet,
                    containerColor = Color(0xFF3F1D63),
                    contentColor = Color(0xFFE8DFF5),
                    iconColor = Color(0xFFBB86FC),
                    subText = "${monthlyRecords.size} jobs completed in $selectedMonthLabel",
                    modifier = Modifier.testTag("month_wallet_display")
                )
            }

            // Card 2: TOTAL AMOUNT RECEIVED (Blue)
            item {
                val monthlyReceivedSum = remember(monthlyReceived) {
                    monthlyReceived.sumOf { it.amountReceived }
                }
                DashboardMetricCard(
                    title = "TOTAL AMOUNT RECEIVED",
                    value = String.format(Locale.getDefault(), "₹%,.2f", monthlyReceivedSum),
                    icon = Icons.Default.CurrencyRupee,
                    containerColor = Color(0xFF0F3E6C),
                    contentColor = Color(0xFFDFEFFF),
                    iconColor = Color(0xFF5BA4FC),
                    subText = "Amount already taken this month"
                )
            }

            // Card 3: AVAILABLE BALANCE (Green)
            item {
                val monthlyReceivedSum = remember(monthlyReceived) {
                    monthlyReceived.sumOf { it.amountReceived }
                }
                val monthlyAvailableBalance = monthlyProfitSum - monthlyReceivedSum
                DashboardMetricCard(
                    title = "AVAILABLE BALANCE",
                    value = String.format(Locale.getDefault(), "₹%,.2f", monthlyAvailableBalance),
                    icon = Icons.Default.TrendingUp,
                    containerColor = Color(0xFF1B4D2F),
                    contentColor = Color(0xFFE6F4EA),
                    iconColor = Color(0xFF6EDC94),
                    subText = "Current balance remaining for this month"
                )
            }

            // Export Month PDF Button
            if (monthlyRecords.isNotEmpty()) {
                item {
                    Button(
                        onClick = {
                            com.example.utils.PdfExporter.exportMonthPdf(
                                context = context,
                                monthLabel = selectedMonthLabel,
                                year = currentYear,
                                records = monthlyRecords,
                                receivedAmounts = monthlyReceived
                            ) { uri ->
                                if (uri != null) {
                                    Toast.makeText(context, "$selectedMonthLabel Report saved to Downloads", Toast.LENGTH_LONG).show()
                                    try {
                                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                                            setDataAndType(uri, "application/pdf")
                                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(android.content.Intent.createChooser(intent, "Open PDF Report"))
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Saved to Downloads. No PDF viewer installed to open.", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    Toast.makeText(context, "Failed to export PDF", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("export_pdf_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export Month PDF", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Monthly History Chart Title
            item {
                Text("Monthly Performance Trend (Last 6 Months)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            // Monthly chart card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        val monthlyTrendData = remember(records) {
                            val sdf = SimpleDateFormat("yyyy-MM", Locale.getDefault())
                            val labelSdf = SimpleDateFormat("MMM", Locale.getDefault())
                            val points = mutableListOf<Pair<String, Double>>()

                            // Generate last 6 months (ending with current month)
                            for (i in 5 downTo 0) {
                                val cal = Calendar.getInstance()
                                cal.add(Calendar.MONTH, -i)
                                val monthKey = sdf.format(cal.time)
                                val label = labelSdf.format(cal.time)
                                val profitSum = records.filter { it.date.startsWith(monthKey) }.sumOf { it.myProfit }
                                points.add(label to profitSum)
                            }
                            points
                        }

                        ProfitBarChart(dataPoints = monthlyTrendData)
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("$selectedMonthLabel Repairs History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { showHistoryDatePicker = true }) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = "Select specific date"
                        )
                    }
                }
            }

            if (selectedFilterDate != null) {
                item {
                    val formattedDate = remember(selectedFilterDate) {
                        try {
                            val parser = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                            val formatter = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault())
                            val d = parser.parse(selectedFilterDate!!)
                            if (d != null) formatter.format(d) else selectedFilterDate!!
                        } catch (e: Exception) {
                            selectedFilterDate!!
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.FilterAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Selected Date: $formattedDate",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        IconButton(
                            onClick = { selectedFilterDate = null },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear Filter",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (displayedRecords.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.Inbox, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                if (selectedFilterDate == null) "No jobs logged in $selectedMonthLabel." else "No jobs logged on this date.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(displayedRecords, key = { it.id }) { record ->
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

    if (showHistoryDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showHistoryDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = millis
                            }
                            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                            selectedFilterDate = sdf.format(cal.time)
                        }
                        showHistoryDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showHistoryDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

// --------------------------------------------------------------------------
// 5. SEARCH TAB SCREEN
// --------------------------------------------------------------------------
enum class SearchSortFilter(val displayName: String) {
    RECENT("Recent (Newest First)"),
    ASCENDING("Oldest First (Ascending)"),
    DESCENDING("Latest First (Descending)")
}

fun formatSearchDateString(dateStr: String): String {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchTabScreen(
    records: List<RepairRecord>,
    onEditClick: (RepairRecord) -> Unit,
    onUpdateClick: (RepairRecord) -> Unit,
    onDeleteClick: (RepairRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }
    var currentSort by remember { mutableStateOf(SearchSortFilter.RECENT) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val filteredRecords = remember(records, searchQuery, selectedDate, currentSort) {
        var list = if (searchQuery.isBlank()) {
            records
        } else {
            records.filter {
                it.modelName.contains(searchQuery, ignoreCase = true) ||
                it.brand.contains(searchQuery, ignoreCase = true) ||
                it.problem.contains(searchQuery, ignoreCase = true)
            }
        }

        if (selectedDate.isNotBlank()) {
            list = list.filter { it.date == selectedDate }
        }

        when (currentSort) {
            SearchSortFilter.RECENT -> {
                list.sortedWith(compareByDescending<RepairRecord> { it.date }.thenByDescending { it.id })
            }
            SearchSortFilter.ASCENDING -> {
                list.sortedWith(compareBy<RepairRecord> { it.date }.thenBy { it.id })
            }
            SearchSortFilter.DESCENDING -> {
                list.sortedWith(compareByDescending<RepairRecord> { it.date }.thenByDescending { it.id })
            }
        }
    }

    Scaffold(
        topBar = {
            CustomTopAppBar(
                title = "Search Core Database",
                icon = Icons.Default.Search
            )
        },
        modifier = modifier
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Search Input Box & Calendar Picker
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search by brand, model or problem") },
                leadingIcon = { Icon(Icons.Default.Search, "Search") },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, "Clear")
                            }
                        }
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = "Select Date",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }, onDone = { keyboardController?.hide() }),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("search_field_input"),
                shape = RoundedCornerShape(12.dp)
            )

            // Selected Date chip underneath the search bar if date is selected
            AnimatedVisibility(visible = selectedDate.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Selected Date: ${formatSearchDateString(selectedDate)}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(
                        onClick = { selectedDate = "" },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear selected date",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Results summary list & Sorting dropdown
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Found ${filteredRecords.size} repair records",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { sortMenuExpanded = true }
                    ) {
                        Text(
                            text = when (currentSort) {
                                SearchSortFilter.RECENT -> "Recent"
                                SearchSortFilter.ASCENDING -> "Ascending"
                                SearchSortFilter.DESCENDING -> "Descending"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Sort dropdown",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .background(Color(0xE01A1A1E))
                            .border(
                                BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                                RoundedCornerShape(24.dp)
                            )
                    ) {
                        SearchSortFilter.values().forEach { filter ->
                            val isSelected = currentSort == filter
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = filter.displayName,
                                        style = if (isSelected) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White
                                    )
                                },
                                onClick = {
                                    currentSort = filter
                                    sortMenuExpanded = false
                                },
                                leadingIcon = {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Active",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.size(16.dp))
                                    }
                                },
                                modifier = Modifier.background(
                                    if (isSelected) Color.White.copy(alpha = 0.08f) else Color.Transparent
                                )
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (filteredRecords.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.SearchOff, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("No matching records found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    items(filteredRecords, key = { it.id }) { record ->
                        RepairJobMinimalCard(
                            record = record,
                            onEditClick = { onEditClick(record) },
                            onUpdateClick = { onUpdateClick(record) },
                            onDeleteClick = { onDeleteClick(record) },
                            phoneIconSize = 60.dp
                        )
                    }
                }
            }
        }
    }

    // Material3 DatePickerDialog Implementation
    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = millis
                            }
                            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                            selectedDate = sdf.format(cal.time)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

// --------------------------------------------------------------------------
// REUSABLE HELPER UI COMPOSABLES
// --------------------------------------------------------------------------
// REUSABLE HELPER UI COMPOSABLES
// --------------------------------------------------------------------------

@Composable
fun RepairJobDetailCard(
    record: RepairRecord,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("repair_job_detail_${record.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = record.brand,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Text(
                            text = record.modelName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Date completed: ${record.date}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = onEditClick, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Edit, "Edit", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDeleteClick, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Delete, "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
            ) {
                Text(
                    text = "Description: ${record.problem}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp)
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Cash Received: ₹${String.format(Locale.getDefault(), "%.2f", record.customerAmount)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Parts costs: ₹${String.format(Locale.getDefault(), "%.2f", record.wholesalerAmount)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Net profit: ₹${String.format(Locale.getDefault(), "%.2f", record.netProfit)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = if (record.netProfit >= 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text("Shared split: 50% / 50%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    Text("My Split Wallet:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        "₹${String.format(Locale.getDefault(), "%.2f", record.myProfit)}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
fun LegendDotItem(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(text = text, style = MaterialTheme.typography.bodySmall, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ProfitBarChart(
    dataPoints: List<Pair<String, Double>>,
    modifier: Modifier = Modifier
) {
    if (dataPoints.isEmpty() || dataPoints.all { it.second == 0.0 }) {
        Box(
            modifier = modifier.fillMaxWidth().height(150.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("No profit records found in this frame", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val maxProfit = (dataPoints.maxOfOrNull { it.second } ?: 1.0).coerceAtLeast(1.0)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(160.dp)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom
    ) {
        dataPoints.forEach { (label, profit) ->
            val fraction = (profit / maxProfit).toFloat().coerceIn(0.01f, 1f)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
                modifier = Modifier.weight(1f)
            ) {
                if (profit > 0) {
                    Text(
                        text = "₹${String.format(Locale.getDefault(), "%.0f", profit)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.5f)
                        .fillMaxHeight(fraction)
                        .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                )
                            )
                        )
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// --------------------------------------------------------------------------
// DYNAMIC AND ACCURATE EDIT DIALOG WITH BRAND & MODEL MENUS
// --------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditRecordDialog(
    record: RepairRecord,
    onDismiss: () -> Unit,
    onSave: (date: String, brand: String, modelName: String, problem: String, customerAmt: Double, wholesalerAmt: Double) -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // Local inputs initialized on original record values
    var date by remember { mutableStateOf(record.date) }
    var brand by remember { mutableStateOf(record.brand) }
    var customBrand by remember { mutableStateOf("") }
    var modelName by remember { mutableStateOf(record.modelName) }
    var customModelName by remember { mutableStateOf("") }

    var brandError by remember { mutableStateOf(false) }
    var modelError by remember { mutableStateOf(false) }
    var problemError by remember { mutableStateOf(false) }
    var customerError by remember { mutableStateOf(false) }
    var wholesalerError by remember { mutableStateOf(false) }
    
    val initialData = remember(record.problem) {
        val selected = mutableSetOf<String>()
        val customList = mutableListOf<String>()
        val predefinedOptionsNoOthers = predefinedRepairOptions.filter { it != "Others" }
        if (record.problem.isNotBlank()) {
            val parts = record.problem.split(",").map { it.trim() }
            for (p in parts) {
                if (predefinedOptionsNoOthers.contains(p)) {
                    selected.add(p)
                } else {
                    customList.add(p)
                }
            }
            if (customList.isNotEmpty()) {
                selected.add("Others")
            }
        }
        Pair(selected, customList.joinToString(", "))
    }

    var selectedProblems by remember { mutableStateOf(initialData.first) }
    var customOthersText by remember { mutableStateOf(initialData.second) }

    val problem = remember(selectedProblems, customOthersText) {
        val list = selectedProblems.filter { it != "Others" }.toMutableList()
        if (selectedProblems.contains("Others") && customOthersText.isNotBlank()) {
            list.add(customOthersText)
        } else if (selectedProblems.contains("Others")) {
            list.add("Others")
        }
        list.joinToString(", ")
    }

    val onToggleType = { type: String ->
        val updated = selectedProblems.toMutableSet()
        if (updated.contains(type)) {
            updated.remove(type)
        } else {
            updated.add(type)
        }
        selectedProblems = updated
        if (problemError && updated.isNotEmpty()) {
            problemError = false
        }
    }
    var customerAmountStr by remember { mutableStateOf(record.customerAmount.toString()) }
    var wholesalerAmountStr by remember { mutableStateOf(record.wholesalerAmount.toString()) }

    val customerAmount = remember(customerAmountStr) { customerAmountStr.toDoubleOrNull() ?: 0.0 }
    val wholesalerAmount = remember(wholesalerAmountStr) { wholesalerAmountStr.toDoubleOrNull() ?: 0.0 }
    val netProfit = remember(customerAmount, wholesalerAmount) { customerAmount - wholesalerAmount }
    val myProfit = remember(netProfit) { netProfit / 2.0 }

    val showDatePicker = {
        val cal = Calendar.getInstance()
        val parts = date.split("-")
        if (parts.size == 3) {
            try {
                cal.set(Calendar.YEAR, parts[0].toInt())
                cal.set(Calendar.MONTH, parts[1].toInt() - 1)
                cal.set(Calendar.DAY_OF_MONTH, parts[2].toInt())
            } catch (e: Exception) {}
        }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val formattedMonth = String.format(Locale.getDefault(), "%02d", month + 1)
                val formattedDay = String.format(Locale.getDefault(), "%02d", dayOfMonth)
                date = "$year-$formattedMonth-$formattedDay"
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    var brandExpanded by remember { mutableStateOf(false) }
    var brandSearchQuery by remember { mutableStateOf("") }
    val brandList = listOf(
        "Samsung",
        "Vivo",
        "Xiaomi",
        "Redmi",
        "OPPO",
        "Realme",
        "Apple",
        "OnePlus",
        "Motorola",
        "iQOO",
        "Nothing",
        "Nokia",
        "POCO",
        "Google Pixel",
        "Infinix",
        "Tecno",
        "Lava",
        "Micromax",
        "Honor",
        "Huawei",
        "Asus",
        "Lenovo",
        "Sony",
        "LG",
        "BlackBerry",
        "Jio Phone",
        "Keypad Mobile",
        "Other"
    ).sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it })

    val brandModels = mapOf(
        "Apple" to listOf("iPhone 15 Pro Max", "iPhone 15 Pro", "iPhone 15", "iPhone 14 Pro Max", "iPhone 14 Pro", "iPhone 13", "iPad Pro", "iPad Air", "Other (Custom...)"),
        "Samsung" to listOf("Galaxy S24 Ultra", "Galaxy S24+", "Galaxy S24", "Galaxy S23 Ultra", "Galaxy S23", "Galaxy A54", "Galaxy Flip 5", "Galaxy Fold 5", "Other (Custom...)"),
        "Google Pixel" to listOf("Pixel 8 Pro", "Pixel 8", "Pixel 7a", "Pixel 7 Pro", "Pixel Fold", "Other (Custom...)"),
        "Xiaomi" to listOf("Xiaomi 14 Pro", "Redmi Note 13 Pro", "Poco F5", "Other (Custom...)"),
        "OnePlus" to listOf("OnePlus 12", "OnePlus 11", "OnePlus Nord N30", "Other (Custom...)")
    )

    var modelExpanded by remember { mutableStateOf(false) }
    val currentAvailableModels = brandModels[brand] ?: emptyList()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Repair Record", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Statement overview
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (netProfit >= 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Net Profit", style = MaterialTheme.typography.bodySmall, color = if (netProfit >= 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer)
                            Text("₹${String.format(Locale.getDefault(), "%.2f", netProfit)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (netProfit >= 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.error)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("My 50% Profit", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = if (netProfit >= 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer)
                            Text("₹${String.format(Locale.getDefault(), "%.2f", myProfit)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = if (netProfit >= 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.error)
                        }
                    }
                }

                // Date Outlined text field
                OutlinedTextField(
                    value = date,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Date") },
                    leadingIcon = { Icon(Icons.Default.CalendarToday, null) },
                    trailingIcon = { TextButton(onClick = showDatePicker) { Text("CHANGE") } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                    modifier = Modifier.fillMaxWidth().clickable { showDatePicker() },
                    enabled = false,
                    colors = OutlinedTextFieldDefaults.colors(
                        disabledTextColor = MaterialTheme.colorScheme.onSurface,
                        disabledBorderColor = MaterialTheme.colorScheme.outline,
                        disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        disabledLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )

                // Brand Select Box with Search Enabled
                Box(modifier = Modifier.fillMaxWidth()) {
                    @OptIn(ExperimentalMaterial3Api::class)
                    ExposedDropdownMenuBox(
                        expanded = brandExpanded,
                        onExpandedChange = { brandExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = if (brandExpanded) brandSearchQuery else brand,
                            onValueChange = {
                                brandExpanded = true
                                brandSearchQuery = it
                            },
                            label = { Text("Brand") },
                            leadingIcon = { Icon(Icons.Default.PhoneAndroid, null) },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = brandExpanded)
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(),
                            isError = brandError,
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = if (brandError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = if (brandError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
                            )
                        )

                        val filteredBrands = remember(brandSearchQuery) {
                            if (brandSearchQuery.isEmpty()) {
                                brandList
                            } else {
                                brandList.filter { it.contains(brandSearchQuery, ignoreCase = true) }
                            }
                        }

                        if (brandExpanded) {
                            ExposedDropdownMenu(
                                expanded = brandExpanded,
                                onDismissRequest = {
                                    brandExpanded = false
                                    brandSearchQuery = ""
                                },
                                modifier = Modifier.fillMaxWidth(0.7f)
                            ) {
                                if (filteredBrands.isEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("No brands found") },
                                        onClick = {},
                                        enabled = false
                                    )
                                } else {
                                    filteredBrands.forEach { item ->
                                        DropdownMenuItem(
                                            text = { Text(item) },
                                            onClick = {
                                                brand = item
                                                brandSearchQuery = ""
                                                brandError = false
                                                brandExpanded = false
                                                modelName = ""
                                                customModelName = ""
                                            },
                                            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (brand == "Other") {
                    OutlinedTextField(
                        value = customBrand,
                        onValueChange = { customBrand = it },
                        label = { Text("Custom Brand Name") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                // Model Selection
                if (brand.isNotEmpty() && brand != "Other" && currentAvailableModels.isNotEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = modelName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Model") },
                            leadingIcon = { Icon(Icons.Default.MobileFriendly, null) },
                            trailingIcon = { IconButton(onClick = { modelExpanded = !modelExpanded }) { Icon(Icons.Default.ArrowDropDown, null) } },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                            modifier = Modifier.fillMaxWidth().clickable { modelExpanded = true },
                            isError = modelError,
                            enabled = false,
                            colors = OutlinedTextFieldDefaults.colors(
                                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                                disabledBorderColor = if (modelError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline,
                                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                disabledLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                        DropdownMenu(
                            expanded = modelExpanded,
                            onDismissRequest = { modelExpanded = false },
                            modifier = Modifier.fillMaxWidth(0.7f)
                        ) {
                            currentAvailableModels.forEach { item ->
                                DropdownMenuItem(
                                    text = { Text(item) },
                                    onClick = {
                                        modelName = item
                                        modelError = false
                                        modelExpanded = false
                                        customModelName = ""
                                    }
                                )
                            }
                        }
                    }
                }

                if (brand == "Other" || modelName == "Other (Custom...)" || (brand.isNotEmpty() && currentAvailableModels.isEmpty())) {
                    OutlinedTextField(
                        value = customModelName,
                        onValueChange = { customModelName = it },
                        label = { Text("Custom Model") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }

                // Problem Multi Chip Search and dropdown Selector
                RepairTypeSelector(
                    selectedTypes = selectedProblems,
                    onToggleType = onToggleType,
                    customOthersText = customOthersText,
                    onCustomOthersTextChange = { customOthersText = it },
                    error = problemError
                )

                // Customer Cash Amount Spaced Row
                OutlinedTextField(
                    value = customerAmountStr,
                    onValueChange = {
                        customerAmountStr = it
                        if (customerError && it.toDoubleOrNull() != null && it.toDouble() >= 0) {
                            customerError = false
                        }
                    },
                    label = { Text("Customer Paid (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                    isError = customerError,
                    modifier = Modifier.fillMaxWidth()
                )

                // Wholesaler Part cost amount space Row
                OutlinedTextField(
                    value = wholesalerAmountStr,
                    onValueChange = {
                        wholesalerAmountStr = it
                        if (wholesalerError && it.toDoubleOrNull() != null && it.toDouble() >= 0) {
                            wholesalerError = false
                        }
                    },
                    label = { Text("Wholesaler Cost (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
                    isError = wholesalerError,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalBrand = if (brand == "Other") customBrand.trim() else brand.trim()
                    val finalModel = if (brand == "Other" || modelName == "Other (Custom...)") customModelName.trim() else modelName.trim()

                    var hasError = false
                    if (finalBrand.isBlank()) { brandError = true; hasError = true }
                    if (finalModel.isBlank()) { modelError = true; hasError = true }
                    if (problem.isBlank()) { problemError = true; hasError = true }

                    val custValue = customerAmountStr.toDoubleOrNull()
                    if (custValue == null || custValue < 0) { customerError = true; hasError = true }

                    val wholValue = wholesalerAmountStr.toDoubleOrNull()
                    if (wholValue == null || wholValue < 0) { wholesalerError = true; hasError = true }

                    if (!hasError && custValue != null && wholValue != null) {
                        onSave(date, finalBrand, finalModel, problem, custValue, wholValue)
                    } else {
                        Toast.makeText(context, "Correct form errors before saving", Toast.LENGTH_SHORT).show()
                    }
                }
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun UpdateRecordDialog(
    record: RepairRecord,
    onDismiss: () -> Unit,
    onSave: (problem: String, customerAmt: Double, wholesalerAmt: Double) -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var problemError by remember { mutableStateOf(false) }
    var customerError by remember { mutableStateOf(false) }
    var wholesalerError by remember { mutableStateOf(false) }

    val initialData = remember(record.problem) {
        val selected = mutableSetOf<String>()
        val customList = mutableListOf<String>()
        val predefinedOptionsNoOthers = predefinedRepairOptions.filter { it != "Others" }
        if (record.problem.isNotBlank()) {
            val parts = record.problem.split(",").map { it.trim() }
            for (p in parts) {
                if (predefinedOptionsNoOthers.contains(p)) {
                    selected.add(p)
                } else {
                    customList.add(p)
                }
            }
            if (customList.isNotEmpty()) {
                selected.add("Others")
            }
        }
        Pair(selected, customList.joinToString(", "))
    }

    var selectedProblems by remember { mutableStateOf(initialData.first) }
    var customOthersText by remember { mutableStateOf(initialData.second) }

    val problem = remember(selectedProblems, customOthersText) {
        val list = selectedProblems.filter { it != "Others" }.toMutableList()
        if (selectedProblems.contains("Others") && customOthersText.isNotBlank()) {
            list.add(customOthersText)
        } else if (selectedProblems.contains("Others")) {
            list.add("Others")
        }
        list.joinToString(", ")
    }

    val onToggleType = { type: String ->
        val updated = selectedProblems.toMutableSet()
        if (updated.contains(type)) {
            updated.remove(type)
        } else {
            updated.add(type)
        }
        selectedProblems = updated
        if (problemError && updated.isNotEmpty()) {
            problemError = false
        }
    }

    var customerAmountStr by remember { mutableStateOf(record.customerAmount.toString()) }
    var wholesalerAmountStr by remember { mutableStateOf(record.wholesalerAmount.toString()) }

    val customerAmount = remember(customerAmountStr) { customerAmountStr.toDoubleOrNull() ?: 0.0 }
    val wholesalerAmount = remember(wholesalerAmountStr) { wholesalerAmountStr.toDoubleOrNull() ?: 0.0 }
    val netProfit = remember(customerAmount, wholesalerAmount) { customerAmount - wholesalerAmount }
    val myProfit = remember(netProfit) { netProfit / 2.0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update Repair (Quick)", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Static display of unchangeable info
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Device: ${record.brand} ${record.modelName}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
                        Text("Date Logged: ${record.date}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // Balance summary visual
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (netProfit >= 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Net Profit", style = MaterialTheme.typography.bodySmall, color = if (netProfit >= 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer)
                            Text("₹${String.format(Locale.getDefault(), "%.2f", netProfit)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (netProfit >= 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.error)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("My 50% Profit", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = if (netProfit >= 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer)
                            Text("₹${String.format(Locale.getDefault(), "%.2f", myProfit)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = if (netProfit >= 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.error)
                        }
                    }
                }

                // Repair type dropdown selector
                RepairTypeSelector(
                    selectedTypes = selectedProblems,
                    onToggleType = onToggleType,
                    customOthersText = customOthersText,
                    onCustomOthersTextChange = { customOthersText = it },
                    error = problemError
                )

                // Customer amount paid
                OutlinedTextField(
                    value = customerAmountStr,
                    onValueChange = {
                        customerAmountStr = it
                        if (customerError && it.toDoubleOrNull() != null && it.toDouble() >= 0) {
                            customerError = false
                        }
                    },
                    label = { Text("Customer Paid (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                    isError = customerError,
                    modifier = Modifier.fillMaxWidth()
                )

                // Wholesaler Part Costs
                OutlinedTextField(
                    value = wholesalerAmountStr,
                    onValueChange = {
                        wholesalerAmountStr = it
                        if (wholesalerError && it.toDoubleOrNull() != null && it.toDouble() >= 0) {
                            wholesalerError = false
                        }
                    },
                    label = { Text("Wholesaler Cost (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
                    isError = wholesalerError,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    var hasError = false
                    if (problem.isBlank()) { problemError = true; hasError = true }

                    val custValue = customerAmountStr.toDoubleOrNull()
                    if (custValue == null || custValue < 0) { customerError = true; hasError = true }

                    val wholValue = wholesalerAmountStr.toDoubleOrNull()
                    if (wholValue == null || wholValue < 0) { wholesalerError = true; hasError = true }

                    if (!hasError && custValue != null && wholValue != null) {
                        onSave(problem, custValue, wholValue)
                    } else {
                        Toast.makeText(context, "Correct form errors before saving", Toast.LENGTH_SHORT).show()
                    }
                }
            ) {
                Text("Update Record")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

// --------------------------------------------------------------------------
// PERSISTED CLOUD SYNC CARD FROM PREVIOUS IMPLEMENTATION
// --------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FirebaseSyncCard(
    viewModel: RepairRecordViewModel,
    modifier: Modifier = Modifier
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val firebaseUrl by viewModel.firebaseUrl.collectAsState()
    val firebaseApiKey by viewModel.firebaseApiKey.collectAsState()
    val isSyncEnabled by viewModel.isSyncEnabled.collectAsState()
    val syncStatus by viewModel.syncStatusMessage.collectAsState()

    var inputUrl by remember(firebaseUrl) { mutableStateOf(firebaseUrl) }
    var inputApiKey by remember(firebaseApiKey) { mutableStateOf(firebaseApiKey) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Live Status: $syncStatus",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Bold,
            color = if (syncStatus.contains("fail")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
        )

        OutlinedTextField(
            value = inputUrl,
            onValueChange = { inputUrl = it },
            label = { Text("Firebase Realtime Database URL") },
            placeholder = { Text("https://your-project.firebaseio.com") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth().testTag("config_firebase_url"),
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Link, null) }
        )

        OutlinedTextField(
            value = inputApiKey,
            onValueChange = { inputApiKey = it },
            label = { Text("Firebase Web API Key") },
            placeholder = { Text("AIzaSy...") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
            modifier = Modifier.fillMaxWidth().testTag("config_firebase_api_key"),
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.VpnKey, null) }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Enable Synchronized Backup", style = MaterialTheme.typography.bodySmall)
            Switch(
                checked = isSyncEnabled,
                onCheckedChange = { isChecked ->
                    viewModel.updateFirebaseSettings(inputUrl, isChecked, inputApiKey)
                },
                modifier = Modifier.testTag("config_sync_switch")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    viewModel.updateFirebaseSettings(inputUrl, isSyncEnabled, inputApiKey)
                },
                modifier = Modifier.weight(1f).testTag("btn_save_config"),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
            ) {
                Text("Save Config", fontSize = 12.sp)
            }

            Button(
                onClick = {
                    viewModel.syncWithFirebase()
                },
                enabled = isSyncEnabled,
                modifier = Modifier.weight(1f).testTag("btn_sync_now")
            ) {
                Text("Sync Now", fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun DashboardMetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    iconColor: Color,
    modifier: Modifier = Modifier,
    subText: String? = null
) {
    Card(
        modifier = modifier
            .height(180.dp)
            .fillMaxWidth()
            .testTag("metric_card_${title.lowercase().replace(" ", "_").replace("'", "")}"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            val width = maxWidth
            // 34sp for large screens, 28sp for small screens
            val fontSize = if (width > 185.dp) 34.sp else 28.sp

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = title.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = contentColor.copy(alpha = 0.8f),
                        modifier = Modifier.weight(1f).padding(end = 4.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(contentColor.copy(alpha = 0.12f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = fontSize,
                            lineHeight = (fontSize.value + 4).sp
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subText != null) {
                        Text(
                            text = subText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.sp,
                                lineHeight = 12.sp
                            ),
                            color = contentColor.copy(alpha = 0.65f),
                            overflow = TextOverflow.Ellipsis,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

enum class ReceivedHistoryFilter(val displayName: String, val shortName: String) {
    RECENT("Recent (Newest First)", "Recent"),
    ASCENDING("Oldest First (Ascending)", "Oldest First"),
    DESCENDING("Latest First (Descending)", "Latest First")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AmountReceivedTabScreen(
    viewModel: RepairRecordViewModel,
    modifier: Modifier = Modifier
) {
    val receivedList by viewModel.receivedState.collectAsState()
    val searchText by viewModel.receivedSearchText.collectAsState()
    
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }
    
    // Form Input States
    var dateInput by remember { mutableStateOf(todayStr) }
    var amountInput by remember { mutableStateOf("") }
    var descriptionInput by remember { mutableStateOf("") }
    
    // Edit tracking state
    var editingEntityId by remember { mutableStateOf<Int?>(null) }
    
    // Sorting filter states
    var currentFilter by remember { mutableStateOf(ReceivedHistoryFilter.RECENT) }
    var filterMenuExpanded by remember { mutableStateOf(false) }

    val sortedReceivedList = remember(receivedList, currentFilter) {
        when (currentFilter) {
            ReceivedHistoryFilter.RECENT -> {
                receivedList.sortedWith(compareByDescending<ReceivedAmountEntity> { it.date }.thenByDescending { it.id })
            }
            ReceivedHistoryFilter.ASCENDING -> {
                receivedList.sortedWith(compareBy<ReceivedAmountEntity> { it.date }.thenBy { it.id })
            }
            ReceivedHistoryFilter.DESCENDING -> {
                receivedList.sortedWith(compareByDescending<ReceivedAmountEntity> { it.date }.thenByDescending { it.id })
            }
        }
    }
    
    val calendar = Calendar.getInstance()
    val datePickerDialog = android.app.DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            val formattedMonth = String.format(Locale.getDefault(), "%02d", month + 1)
            val formattedDay = String.format(Locale.getDefault(), "%02d", dayOfMonth)
            dateInput = "$year-$formattedMonth-$formattedDay"
        },
        calendar.get(Calendar.YEAR),
        calendar.get(Calendar.MONTH),
        calendar.get(Calendar.DAY_OF_MONTH)
    )

    Scaffold(
        topBar = {
            CustomTopAppBar(
                title = "Wallet Ledger",
                icon = Icons.Default.AccountBalanceWallet
            )
        },
        modifier = modifier
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Add/Edit Form Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (editingEntityId == null) "Log Received / Withdrawn Amount" else "Edit Received Amount Entry",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                // Date Selection
                OutlinedTextField(
                    value = dateInput,
                    onValueChange = { dateInput = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    trailingIcon = {
                        IconButton(onClick = { datePickerDialog.show() }) {
                            Icon(Icons.Default.CalendarToday, contentDescription = "Pick Date")
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                    modifier = Modifier.fillMaxWidth().testTag("received_date_input"),
                    singleLine = true
                )

                // Amount Received
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text("Amount Received (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                    modifier = Modifier.fillMaxWidth().testTag("received_amount_input"),
                    singleLine = true
                )

                // Description
                OutlinedTextField(
                    value = descriptionInput,
                    onValueChange = { descriptionInput = it },
                    label = { Text("Description / Note (Optional)") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
                    modifier = Modifier.fillMaxWidth().testTag("received_description_input"),
                    singleLine = true
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (editingEntityId != null) {
                        OutlinedButton(
                            onClick = {
                                // Cancel editing, reset fields
                                editingEntityId = null
                                dateInput = todayStr
                                amountInput = ""
                                descriptionInput = ""
                            },
                            modifier = Modifier.weight(1f).testTag("cancel_edit_received_btn")
                        ) {
                            Text("Cancel")
                        }
                    }
                    
                    Button(
                        onClick = {
                            val amt = amountInput.toDoubleOrNull()
                            if (amt == null || amt <= 0) {
                                Toast.makeText(context, "Please enter a valid amount greater than 0", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            if (dateInput.isBlank()) {
                                Toast.makeText(context, "Please input a valid date", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            
                            val id = editingEntityId
                            if (id == null) {
                                viewModel.insertReceivedAmount(
                                    date = dateInput,
                                    amount = amt,
                                    description = descriptionInput.trim()
                                )
                                Toast.makeText(context, "Amount entry recorded!", Toast.LENGTH_SHORT).show()
                            } else {
                                viewModel.updateReceivedAmount(
                                    id = id,
                                    date = dateInput,
                                    amount = amt,
                                    description = descriptionInput.trim()
                                )
                                Toast.makeText(context, "Amount entry updated!", Toast.LENGTH_SHORT).show()
                                editingEntityId = null
                            }
                            
                            // Reset inputs
                            dateInput = todayStr
                            amountInput = ""
                            descriptionInput = ""
                        },
                        modifier = Modifier.weight(1f).testTag("save_received_btn")
                    ) {
                        Text(if (editingEntityId == null) "Save Entry" else "Update Entry")
                    }
                }
            }
        }

        // Section header & Search box
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "History & Summary Search",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                // Search Bar
                OutlinedTextField(
                    value = searchText,
                    onValueChange = { viewModel.onReceivedSearchTextChange(it) },
                    label = { Text("Search by Date (YYYY-MM-DD)") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }, onDone = { keyboardController?.hide() }),
                    modifier = Modifier.fillMaxWidth().testTag("received_search_input"),
                    placeholder = { Text("e.g. 2026-06 or Note") },
                    singleLine = true
                )
            }
        }

        // Table / Grid of entries
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Amount Received History",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when (currentFilter) {
                        ReceivedHistoryFilter.RECENT -> "Recent ▼"
                        ReceivedHistoryFilter.ASCENDING -> "Oldest First ▼"
                        ReceivedHistoryFilter.DESCENDING -> "Latest First ▼"
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.padding(start = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box {
                IconButton(
                    onClick = { filterMenuExpanded = true },
                    modifier = Modifier.testTag("received_filter_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = "Filter Amount History",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                DropdownMenu(
                    expanded = filterMenuExpanded,
                    onDismissRequest = { filterMenuExpanded = false },
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .background(
                            Color(0xE01A1A1E)
                        )
                        .border(
                            BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                            RoundedCornerShape(24.dp)
                        )
                ) {
                    ReceivedHistoryFilter.values().forEach { filter ->
                        val isSelected = currentFilter == filter
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = filter.displayName,
                                    style = if (isSelected) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.White
                                )
                            },
                            onClick = {
                                currentFilter = filter
                                filterMenuExpanded = false
                            },
                            leadingIcon = {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Active",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Spacer(modifier = Modifier.size(16.dp))
                                }
                            },
                            modifier = Modifier.background(
                                if (isSelected) Color.White.copy(alpha = 0.08f) else Color.Transparent
                            )
                        )
                    }
                }
            }
        }

        // Custom stylized table
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column {
                // Table Header row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Date", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f), color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text("Amount", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSecondaryContainer, textAlign = TextAlign.End)
                    Text("Description", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.8f).padding(start = 12.dp), color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text("Actions", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.8f), color = MaterialTheme.colorScheme.onSecondaryContainer, textAlign = TextAlign.Center)
                }

                if (sortedReceivedList.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No entries found.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    sortedReceivedList.forEachIndexed { index, entry ->
                        if (index > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }

                        val rowBgColor = if (index % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f) else Color.Transparent
                        
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBgColor)
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Date
                            Text(
                                text = entry.date,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1.2f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            
                            // Amount
                            Text(
                                text = String.format(Locale.getDefault(), "₹%,.2f", entry.amountReceived),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.End
                            )
                            
                            // Description
                            Text(
                                text = entry.description.ifBlank { "—" },
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1.8f).padding(start = 12.dp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            
                            // Actions (Edit, Delete)
                            Row(
                                modifier = Modifier.weight(0.8f),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        // Edit: load model into input states
                                        editingEntityId = entry.id
                                        dateInput = entry.date
                                        amountInput = entry.amountReceived.toString()
                                        descriptionInput = entry.description
                                    },
                                    modifier = Modifier.size(28.dp).testTag("edit_received_entry_${entry.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit entry",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                
                                IconButton(
                                    onClick = {
                                        viewModel.deleteReceivedAmount(entry)
                                        Toast.makeText(context, "Entry deleted", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.size(28.dp).testTag("delete_received_entry_${entry.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete entry",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
}
