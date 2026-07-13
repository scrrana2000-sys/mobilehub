package com.example.ui

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.RepairRecord
import com.example.data.RepairRecordRepository
import com.example.data.ReceivedAmountEntity
import com.example.data.FirebaseService
import com.example.data.FirebaseAuthService
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

class RepairRecordViewModel(
    val repository: RepairRecordRepository,
    private val application: Application
) : ViewModel() {

    private val sharedPrefs = application.getSharedPreferences("firebase_prefs", Context.MODE_PRIVATE)
    private val firebaseService = FirebaseService(sharedPrefs)
    private val firebaseAuthService = FirebaseAuthService()

    private val preferenceListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "id_token") {
            _idToken.value = sharedPrefs.getString("id_token", null)
        }
        if (key == "user_email") {
            _userEmail.value = sharedPrefs.getString("user_email", null)
        }
    }

    init {
        sharedPrefs.registerOnSharedPreferenceChangeListener(preferenceListener)
    }

    override fun onCleared() {
        super.onCleared()
        sharedPrefs.unregisterOnSharedPreferenceChangeListener(preferenceListener)
    }

    private val _firebaseUrl = MutableStateFlow(
        sharedPrefs.getString("firebase_url", "https://mobilerepairhub-23dd5-default-rtdb.firebaseio.com")
            ?: "https://mobilerepairhub-23dd5-default-rtdb.firebaseio.com"
    )
    val firebaseUrl = _firebaseUrl.asStateFlow()

    private val _firebaseApiKey = MutableStateFlow(
        sharedPrefs.getString("firebase_api_key", "AIzaSyDLk_5c8N0RwbgS0W0QlvvIQ7HrMYf4Fbw")
            ?: "AIzaSyDLk_5c8N0RwbgS0W0QlvvIQ7HrMYf4Fbw"
    )
    val firebaseApiKey = _firebaseApiKey.asStateFlow()

    private val _userEmail = MutableStateFlow(sharedPrefs.getString("user_email", null))
    val userEmail = _userEmail.asStateFlow()

    private val _idToken = MutableStateFlow(sharedPrefs.getString("id_token", null))
    val idToken = _idToken.asStateFlow()

    val isLoggedIn: StateFlow<Boolean> = _idToken.map { !it.isNullOrBlank() }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = !sharedPrefs.getString("id_token", null).isNullOrBlank()
    )

    private val _isSyncEnabled = MutableStateFlow(sharedPrefs.getBoolean("is_sync_enabled", false))
    val isSyncEnabled = _isSyncEnabled.asStateFlow()

    private val _rememberMe = MutableStateFlow(sharedPrefs.getBoolean("remember_me", false))
    val rememberMe = _rememberMe.asStateFlow()

    private val _rememberedEmail = MutableStateFlow(sharedPrefs.getString("remembered_email", "") ?: "")
    val rememberedEmail = _rememberedEmail.asStateFlow()

    private val _syncStatusMessage = MutableStateFlow("Ready")
    val syncStatusMessage = _syncStatusMessage.asStateFlow()

    private val _searchText = MutableStateFlow("")
    val searchText = _searchText.asStateFlow()

    private val _sortOrder = MutableStateFlow(SortOrder.DATE_DESC)
    val sortOrder = _sortOrder.asStateFlow()

    private val _receivedSearchText = MutableStateFlow("")
    val receivedSearchText = _receivedSearchText.asStateFlow()

    private val _templates = MutableStateFlow<Map<String, FirebaseService.FirebaseRepairTemplate>>(emptyMap())
    val templates = _templates.asStateFlow()

    private val _isTemplatesLoading = MutableStateFlow(false)
    val isTemplatesLoading = _isTemplatesLoading.asStateFlow()

    private var templatesFetched = false

    fun loadTemplatesIfNeeded() {
        if (templatesFetched) return
        viewModelScope.launch {
            _isTemplatesLoading.value = true
            val fetched = firebaseService.fetchAllTemplates(_firebaseUrl.value)
            _templates.value = fetched
            templatesFetched = true
            _isTemplatesLoading.value = false
        }
    }

    fun saveAsDefaultTemplate(
        brand: String,
        modelName: String,
        repairTypes: List<String>,
        customerAmount: Double,
        wholesalerAmount: Double,
        problem: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val template = FirebaseService.FirebaseRepairTemplate(
                modelName = modelName,
                repairType = repairTypes,
                customerAmount = customerAmount,
                wholesalerAmount = wholesalerAmount,
                problem = problem,
                status = "Completed"
            )
            val result = firebaseService.saveTemplate(_firebaseUrl.value, brand, template)
            if (result) {
                val current = _templates.value.toMutableMap()
                current[brand] = template
                _templates.value = current
                onSuccess()
            } else {
                onError("Failed to save template to cloud.")
            }
        }
    }

    init {
        if (_isSyncEnabled.value) {
            syncWithFirebase()
        }
        loadTemplatesIfNeeded()
    }

    enum class SortOrder {
        DATE_DESC, DATE_ASC, PROFIT_DESC, PROFIT_ASC, MODEL_ASC
    }

    // Combine all records, search text, and sort order to get filtered and sorted list
    val recordsState: StateFlow<List<RepairRecord>> = combine(
        repository.allRecords,
        _searchText,
        _sortOrder
    ) { records, query, sort ->
        val filtered = if (query.isBlank()) {
            records
        } else {
            records.filter {
                it.modelName.contains(query, ignoreCase = true) ||
                it.problem.contains(query, ignoreCase = true)
            }
        }

        when (sort) {
            SortOrder.DATE_DESC -> filtered.sortedWith(compareByDescending<RepairRecord> { it.date }.thenByDescending { it.id })
            SortOrder.DATE_ASC -> filtered.sortedWith(compareBy<RepairRecord> { it.date }.thenBy { it.id })
            SortOrder.PROFIT_DESC -> filtered.sortedByDescending { it.netProfit }
            SortOrder.PROFIT_ASC -> filtered.sortedBy { it.netProfit }
            SortOrder.MODEL_ASC -> filtered.sortedBy { it.modelName.lowercase() }
        }
    }
    .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Flow of filtered received amounts from database
    val receivedState: StateFlow<List<ReceivedAmountEntity>> = combine(
        repository.allReceivedAmounts,
        _receivedSearchText
    ) { list, query ->
        val filtered = if (query.isBlank()) {
            list
        } else {
            list.filter {
                it.date.contains(query, ignoreCase = true) ||
                it.description.contains(query, ignoreCase = true)
            }
        }
        filtered.sortedWith(compareByDescending<ReceivedAmountEntity> { it.date }.thenByDescending { it.id })
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Derived statistics from ALL records and received amounts in database for the Dashboard
    val statsState: StateFlow<Stats> = combine(
        repository.allRecords,
        repository.allReceivedAmounts
    ) { records, received ->
        val totalJobs = records.size
        var totalRevenue = 0.0
        var totalCost = 0.0
        var totalNetProfit = 0.0
        var totalMyProfit = 0.0

        for (record in records) {
            totalRevenue += record.customerAmount
            totalCost += record.wholesalerAmount
            totalNetProfit += record.netProfit
            totalMyProfit += record.myProfit
        }

        val totalReceived = received.sumOf { it.amountReceived }
        val availableBalance = totalMyProfit - totalReceived
        val profitMarginPercent = if (totalRevenue > 0) (totalNetProfit / totalRevenue) * 100 else 0.0

        Stats(
            totalJobs = totalJobs,
            totalRevenue = totalRevenue,
            totalCost = totalCost,
            totalNetProfit = totalNetProfit,
            totalMyProfit = totalMyProfit,
            totalReceivedAmount = totalReceived,
            availableBalance = availableBalance,
            profitMarginPercent = profitMarginPercent,
            recentActivities = records.take(5) // Latest 5 jobs
        )
    }
    .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = Stats()
    )

    fun onSearchTextChange(text: String) {
        _searchText.value = text
    }

    fun onSortOrderChange(order: SortOrder) {
        _sortOrder.value = order
    }

    fun onReceivedSearchTextChange(text: String) {
        _receivedSearchText.value = text
    }

    // Received Amounts database triggers
    fun insertReceivedAmount(date: String, amount: Double, description: String) {
        viewModelScope.launch {
            val entity = ReceivedAmountEntity(
                date = date,
                amountReceived = amount,
                description = description
            )
            val insertedId = repository.insertReceived(entity)
            if (_isSyncEnabled.value) {
                val fullEntity = entity.copy(id = insertedId.toInt())
                val fId = firebaseService.uploadReceivedAmount(_firebaseUrl.value, fullEntity, null)
                if (fId != null) {
                    repository.updateReceived(fullEntity.copy(firebaseId = fId))
                }
            }
        }
    }

    fun updateReceivedAmount(id: Int, date: String, amount: Double, description: String) {
        viewModelScope.launch {
            val allReceived = repository.getAllReceived()
            val existing = allReceived.find { it.id == id }
            val existingFirebaseId = existing?.firebaseId

            val entity = ReceivedAmountEntity(
                id = id,
                date = date,
                amountReceived = amount,
                description = description,
                firebaseId = existingFirebaseId
            )
            repository.updateReceived(entity)
            if (_isSyncEnabled.value) {
                if (!existingFirebaseId.isNullOrBlank()) {
                    firebaseService.uploadReceivedAmount(_firebaseUrl.value, entity, existingFirebaseId)
                } else {
                    val fId = firebaseService.uploadReceivedAmount(_firebaseUrl.value, entity, null)
                    if (fId != null) {
                        repository.updateReceived(entity.copy(firebaseId = fId))
                    }
                }
            }
        }
    }

    fun deleteReceivedAmount(entity: ReceivedAmountEntity) {
        viewModelScope.launch {
            repository.deleteReceived(entity)
            if (_isSyncEnabled.value && !entity.firebaseId.isNullOrBlank()) {
                firebaseService.deleteReceivedAmount(_firebaseUrl.value, entity.firebaseId)
            }
        }
    }

    fun deleteReceivedAmountById(id: Int) {
        viewModelScope.launch {
            val allReceived = repository.getAllReceived()
            val target = allReceived.find { it.id == id }
            repository.deleteReceivedById(id)
            if (target != null && _isSyncEnabled.value && !target.firebaseId.isNullOrBlank()) {
                firebaseService.deleteReceivedAmount(_firebaseUrl.value, target.firebaseId)
            }
        }
    }

    fun updateFirebaseSettings(url: String, enabled: Boolean, apiKey: String = "") {
        sharedPrefs.edit()
            .putString("firebase_url", url.trim())
            .putBoolean("is_sync_enabled", enabled)
            .putString("firebase_api_key", apiKey.trim())
            .apply()
        _firebaseUrl.value = url.trim()
        _isSyncEnabled.value = enabled
        _firebaseApiKey.value = apiKey.trim()
        
        if (enabled) {
            _syncStatusMessage.value = "Sync Enabled"
            syncWithFirebase()
        } else {
            _syncStatusMessage.value = "Local Mode Active"
        }
    }

    fun loginUser(email: String, password: String, rememberMe: Boolean, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            val result = firebaseAuthService.signIn(_firebaseApiKey.value, email, password)
            when (result) {
                is FirebaseAuthService.AuthResult.Success -> {
                    saveUserSession(result.idToken, result.refreshToken, result.email, rememberMe)
                    onSuccess()
                }
                is FirebaseAuthService.AuthResult.Failure -> {
                    onError(result.message)
                }
            }
        }
    }

    fun registerUser(email: String, password: String, rememberMe: Boolean, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            val result = firebaseAuthService.signUp(_firebaseApiKey.value, email, password)
            when (result) {
                is FirebaseAuthService.AuthResult.Success -> {
                    saveUserSession(result.idToken, result.refreshToken, result.email, rememberMe)
                    onSuccess()
                }
                is FirebaseAuthService.AuthResult.Failure -> {
                    onError(result.message)
                }
            }
        }
    }

    fun forgotPassword(email: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            val result = firebaseAuthService.resetPassword(_firebaseApiKey.value, email)
            when (result) {
                is FirebaseAuthService.ResetResult.Success -> {
                    onSuccess()
                }
                is FirebaseAuthService.ResetResult.Failure -> {
                    onError(result.message)
                }
            }
        }
    }

    private fun saveUserSession(idToken: String, refreshToken: String?, email: String, rememberMe: Boolean) {
        sharedPrefs.edit()
            .putString("id_token", idToken)
            .putString("refresh_token", refreshToken ?: "")
            .putString("user_email", email)
            .putBoolean("remember_me", rememberMe)
            .putString("remembered_email", if (rememberMe) email.trim() else "")
            .apply()
        _idToken.value = idToken
        _userEmail.value = email
        _rememberMe.value = rememberMe
        _rememberedEmail.value = if (rememberMe) email.trim() else ""
    }

    fun updateRememberMeChecked(checked: Boolean) {
        sharedPrefs.edit()
            .putBoolean("remember_me", checked)
            .apply()
        _rememberMe.value = checked
        if (!checked) {
            sharedPrefs.edit()
                .putString("remembered_email", "")
                .apply()
            _rememberedEmail.value = ""
        }
    }

    fun logoutUser() {
        sharedPrefs.edit()
            .remove("id_token")
            .remove("refresh_token")
            .remove("user_email")
            .apply()
        _idToken.value = null
        _userEmail.value = null
    }

    private var isSyncing = false

    fun syncWithFirebase() {
        if (!_isSyncEnabled.value) {
            _syncStatusMessage.value = "Offline Local"
            return
        }
        val url = _firebaseUrl.value
        if (url.isBlank() || url == "https://" || url == "http://") {
            _syncStatusMessage.value = "Setup Cloud URL"
            return
        }
        if (isSyncing) return
        isSyncing = true

        viewModelScope.launch {
            _syncStatusMessage.value = "Syncing..."
            try {
                // 1. Fetch remote records from Firebase
                val remoteRecords = firebaseService.fetchAllRecords(url)
                
                // 2. Query local records
                val localRecords = repository.getAllRecords()

                // 3. Process remote -> local sync
                for (remote in remoteRecords) {
                    val match = localRecords.find { it.firebaseId == remote.firebaseId }
                    if (match == null) {
                        // Attempt to find content match to link offline records that don't have a firebaseId yet
                        val contentMatch = localRecords.find {
                            it.firebaseId.isNullOrBlank() &&
                            it.date == remote.date &&
                            it.modelName.equals(remote.modelName, ignoreCase = true) &&
                            it.problem.equals(remote.problem, ignoreCase = true) &&
                            Math.abs(it.customerAmount - remote.customerAmount) < 0.01 &&
                            Math.abs(it.wholesalerAmount - remote.wholesalerAmount) < 0.01
                        }
                        if (contentMatch != null) {
                            // Link existing local record with remote ID to avoid duplication
                            repository.update(contentMatch.copy(firebaseId = remote.firebaseId))
                        } else {
                            repository.insert(remote)
                        }
                    }
                }

                // 4. Process local -> remote sync
                val updatedLocal = repository.getAllRecords()
                for (local in updatedLocal) {
                    if (local.firebaseId.isNullOrBlank()) {
                        val newFirebaseId = UUID.randomUUID().toString()
                        val updated = local.copy(firebaseId = newFirebaseId)
                        repository.update(updated)
                        firebaseService.uploadRecord(url, updated, newFirebaseId)
                    } else {
                        firebaseService.uploadRecord(url, local, local.firebaseId)
                    }
                }

                // --- Sync Received Amounts ---
                // A. Fetch remote received amounts
                val remoteReceived = firebaseService.fetchAllReceivedAmounts(url)

                // B. Query local received amounts
                val localReceived = repository.getAllReceived()

                // C. Process remote -> local received amounts sync
                for (remote in remoteReceived) {
                    val match = localReceived.find { it.firebaseId == remote.firebaseId }
                    if (match == null) {
                        // Content match to link offline received amounts first
                        val contentMatch = localReceived.find {
                            it.firebaseId.isNullOrBlank() &&
                            it.date == remote.date &&
                            Math.abs(it.amountReceived - remote.amountReceived) < 0.01 &&
                            it.description.equals(remote.description, ignoreCase = true)
                        }
                        if (contentMatch != null) {
                            repository.updateReceived(contentMatch.copy(firebaseId = remote.firebaseId))
                        } else {
                            repository.insertReceived(remote)
                        }
                    }
                }

                // D. Process local -> remote received amounts sync
                val updatedLocalReceived = repository.getAllReceived()
                for (local in updatedLocalReceived) {
                    if (local.firebaseId.isNullOrBlank()) {
                        // Push new local record using POST (push)
                        val fId = firebaseService.uploadReceivedAmount(url, local, null)
                        if (fId != null) {
                            repository.updateReceived(local.copy(firebaseId = fId))
                        }
                    } else {
                        firebaseService.uploadReceivedAmount(url, local, local.firebaseId)
                    }
                }

                _syncStatusMessage.value = "Cloud Synced!"
            } catch (e: Exception) {
                _syncStatusMessage.value = "Sync fail: ${e.message}"
            } finally {
                isSyncing = false
            }
        }
    }

    fun insertRecord(
        date: String,
        brand: String,
        modelName: String,
        problem: String,
        customerAmount: Double,
        wholesalerAmount: Double
    ) {
        viewModelScope.launch {
            val fId = if (_isSyncEnabled.value) UUID.randomUUID().toString() else null
            val record = RepairRecord(
                date = date,
                brand = brand,
                modelName = modelName,
                problem = problem,
                customerAmount = customerAmount,
                wholesalerAmount = wholesalerAmount,
                firebaseId = fId
            )
            val insertedId = repository.insert(record)
            
            if (_isSyncEnabled.value && fId != null) {
                val fullRecord = record.copy(id = insertedId.toInt())
                firebaseService.uploadRecord(_firebaseUrl.value, fullRecord, fId)
            }
        }
    }

    fun updateRecord(
        id: Int,
        date: String,
        brand: String,
        modelName: String,
        problem: String,
        customerAmount: Double,
        wholesalerAmount: Double,
        existingFirebaseId: String? = null
    ) {
        viewModelScope.launch {
            var fId = existingFirebaseId
            if (_isSyncEnabled.value && fId.isNullOrBlank()) {
                fId = UUID.randomUUID().toString()
            }
            val record = RepairRecord(
                id = id,
                date = date,
                brand = brand,
                modelName = modelName,
                problem = problem,
                customerAmount = customerAmount,
                wholesalerAmount = wholesalerAmount,
                firebaseId = fId
            )
            repository.update(record)
            
            if (_isSyncEnabled.value && fId != null) {
                firebaseService.uploadRecord(_firebaseUrl.value, record, fId)
            }
        }
    }

    fun deleteRecord(record: RepairRecord) {
        viewModelScope.launch {
            repository.delete(record)
            if (_isSyncEnabled.value && !record.firebaseId.isNullOrBlank()) {
                firebaseService.deleteRecord(_firebaseUrl.value, record.firebaseId)
            }
        }
    }

    fun deleteRecordById(id: Int) {
        viewModelScope.launch {
            val records = repository.getAllRecords()
            val target = records.find { it.id == id }
            repository.deleteById(id)
            if (target != null && _isSyncEnabled.value && !target.firebaseId.isNullOrBlank()) {
                firebaseService.deleteRecord(_firebaseUrl.value, target.firebaseId)
            }
        }
    }

    fun addDemoData() {
        viewModelScope.launch {
            val demo = listOf(
                RepairRecord(date = "2026-06-18", brand = "Apple", modelName = "iPhone 15 Pro", problem = "Screen Replacement", customerAmount = 180.0, wholesalerAmount = 70.0),
                RepairRecord(date = "2026-06-17", brand = "Samsung", modelName = "Galaxy S24 Ultra", problem = "Back Glass & Charging Port", customerAmount = 240.0, wholesalerAmount = 100.0),
                RepairRecord(date = "2026-06-15", brand = "Google", modelName = "Pixel 8 Pro", problem = "Battery Swap", customerAmount = 90.0, wholesalerAmount = 30.0),
                RepairRecord(date = "2026-06-12", brand = "Apple", modelName = "iPad Air 5th Gen", problem = "Digitizer glass repair", customerAmount = 200.0, wholesalerAmount = 80.0),
                RepairRecord(date = "2026-06-10", brand = "OnePlus", modelName = "OnePlus 11", problem = "Camera Lens replacement", customerAmount = 80.0, wholesalerAmount = 20.0)
            )
            for (record in demo) {
                repository.insert(record)
            }
        }
    }
}

data class Stats(
    val totalJobs: Int = 0,
    val totalRevenue: Double = 0.0,
    val totalCost: Double = 0.0,
    val totalNetProfit: Double = 0.0,
    val totalMyProfit: Double = 0.0,
    val totalReceivedAmount: Double = 0.0,
    val availableBalance: Double = 0.0,
    val profitMarginPercent: Double = 0.0,
    val recentActivities: List<RepairRecord> = emptyList()
)

class RepairRecordViewModelFactory(
    private val repository: RepairRecordRepository,
    private val application: Application
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(RepairRecordViewModel::class.java)) {
            return RepairRecordViewModel(repository, application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
