package com.example.data

import android.content.SharedPreferences
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.util.Log

class FirebaseService(private val sharedPrefs: SharedPreferences) {

    private val client = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val originalRequest = chain.request()
            val originalUrl = originalRequest.url
            
            if (originalUrl.host.endsWith("firebaseio.com")) {
                val token = sharedPrefs.getString("id_token", null)
                val apiKey = sharedPrefs.getString("firebase_api_key", "AIzaSyDLk_5c8N0RwbgS0W0QlvvIQ7HrMYf4Fbw") ?: ""
                
                var requestToProceed = originalRequest
                if (!token.isNullOrBlank()) {
                    val newUrl = originalUrl.newBuilder()
                        .addQueryParameter("auth", token)
                        .build()
                    requestToProceed = originalRequest.newBuilder().url(newUrl).build()
                }
                
                var response = chain.proceed(requestToProceed)
                if (response.code == 401 || response.code == 403) {
                    val refreshToken = sharedPrefs.getString("refresh_token", null)
                    if (!refreshToken.isNullOrBlank() && apiKey.isNotBlank()) {
                        val refreshedToken = syncRefreshIdToken(apiKey, refreshToken)
                        if (!refreshedToken.isNullOrBlank()) {
                            response.close()
                            val newUrl = originalUrl.newBuilder()
                                .addQueryParameter("auth", refreshedToken)
                                .build()
                            val retryRequest = originalRequest.newBuilder().url(newUrl).build()
                            return@addInterceptor chain.proceed(retryRequest)
                        }
                    }
                }
                response
            } else {
                chain.proceed(originalRequest)
            }
        }
        .build()

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    // Data class to represent Firebase's response to POST
    data class PostResponse(val name: String)

    // Data class to easily represent and serialize a ReceivedAmountEntry for Firebase under /amountReceived
    data class FirebaseAmountReceived(
        val date: String,
        val amount: Double,
        val note: String,
        val localId: Int
    )

    // Data class to easily represent and serialize a Repair entry for Firebase
    data class FirebaseRepair(
        val date: String,
        val brand: String = "",
        val modelName: String,
        val problem: String,
        val customerAmount: Double,
        val wholesalerAmount: Double,
        val localId: Int
    )

    private val firebaseRepairAdapter = moshi.adapter(FirebaseRepair::class.java)
    private val firebaseAmountAdapter = moshi.adapter(FirebaseAmountReceived::class.java)
    private val postResponseAdapter = moshi.adapter(PostResponse::class.java)
    private val mapAdapter = moshi.adapter(Map::class.java)

    data class FirebaseRepairTemplate(
        val modelName: String = "",
        val repairType: List<String> = emptyList(),
        val customerAmount: Double = 0.0,
        val wholesalerAmount: Double = 0.0,
        val problem: String = "",
        val status: String = "Completed"
    )

    private val templateAdapter = moshi.adapter(FirebaseRepairTemplate::class.java)

    /**
     * Uploads or updates a repair record to Firebase Realtime Database under "repairs/{firebaseId}.json".
     * Returns the Firebase ID on success, or null on failure.
     */
    suspend fun uploadRecord(baseUrl: String, record: RepairRecord, firebaseIdToUse: String): String? {
        return withContext(Dispatchers.IO) {
            val dbUrl = cleanUrl(baseUrl) ?: return@withContext null
            val url = "$dbUrl/repairs/$firebaseIdToUse.json"

            val bodyObj = FirebaseRepair(
                date = record.date,
                brand = record.brand,
                modelName = record.modelName,
                problem = record.problem,
                customerAmount = record.customerAmount,
                wholesalerAmount = record.wholesalerAmount,
                localId = record.id
            )

            val jsonStr = firebaseRepairAdapter.toJson(bodyObj)
            val requestBody = jsonStr.toRequestBody("application/json; charset=utf-8".toMediaType())

            val request = Request.Builder()
                .url(url)
                .put(requestBody)
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        Log.d("FirebaseService", "Successfully uploaded record $firebaseIdToUse")
                        firebaseIdToUse
                    } else {
                        Log.e("FirebaseService", "Fail upload record: code ${response.code} - ${response.body?.string()}")
                        null
                    }
                }
            } catch (e: Exception) {
                Log.e("FirebaseService", "Exception upload record: ${e.message}", e)
                null
            }
        }
    }

    /**
     * Deletes a repair record from Firebase Realtime Database.
     */
    suspend fun deleteRecord(baseUrl: String, firebaseId: String): Boolean {
        return withContext(Dispatchers.IO) {
            val dbUrl = cleanUrl(baseUrl) ?: return@withContext false
            val url = "$dbUrl/repairs/$firebaseId.json"

            val request = Request.Builder()
                .url(url)
                .delete()
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    response.isSuccessful
                }
            } catch (e: Exception) {
                Log.e("FirebaseService", "Exception deleting record: ${e.message}", e)
                false
            }
        }
    }

    /**
     * Fetches all records from Firebase Realtime Database.
     * Returns a list of parsed RepairRecords.
     */
    suspend fun fetchAllRecords(baseUrl: String): List<RepairRecord> {
        return withContext(Dispatchers.IO) {
            val dbUrl = cleanUrl(baseUrl) ?: return@withContext emptyList()
            val url = "$dbUrl/repairs.json"

            val request = Request.Builder()
                .url(url)
                .get()
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    val bodyString = response.body?.string() ?: return@withContext emptyList()
                    if (bodyString == "null" || bodyString.isBlank()) return@withContext emptyList()

                    // Parse map of firebaseKey -> Map of fields
                    val rootMap = mapAdapter.fromJson(bodyString) ?: return@withContext emptyList()
                    val recordList = mutableListOf<RepairRecord>()

                    for ((key, value) in rootMap) {
                        if (value is Map<*, *>) {
                            val recordMap = value as Map<String, Any>
                            val date = recordMap["date"] as? String ?: ""
                            val brand = recordMap["brand"] as? String ?: ""
                            val modelName = recordMap["modelName"] as? String ?: ""
                            val problem = recordMap["problem"] as? String ?: ""
                            val customerAmount = (recordMap["customerAmount"] as? Number)?.toDouble() ?: 0.0
                            val wholesalerAmount = (recordMap["wholesalerAmount"] as? Number)?.toDouble() ?: 0.0

                            recordList.add(
                                RepairRecord(
                                    date = date,
                                    brand = brand,
                                    modelName = modelName,
                                    problem = problem,
                                    customerAmount = customerAmount,
                                    wholesalerAmount = wholesalerAmount,
                                    firebaseId = key.toString()
                                )
                            )
                        }
                    }
                    recordList
                }
            } catch (e: Exception) {
                Log.e("FirebaseService", "Exception fetching records: ${e.message}", e)
                emptyList()
            }
        }
    }

    /**
     * Uploads or updates a received amount record to Firebase Realtime Database under "amountReceived/{firebaseId}.json".
     * If firebaseIdToUse is null or empty, it uses push() i.e. POST to "amountReceived.json", which returns the generated name.
     * Returns the Firebase ID on success, or null on failure.
     */
    suspend fun uploadReceivedAmount(baseUrl: String, amount: ReceivedAmountEntity, firebaseIdToUse: String?): String? {
        return withContext(Dispatchers.IO) {
            val dbUrl = cleanUrl(baseUrl) ?: return@withContext null
            val isPush = firebaseIdToUse.isNullOrBlank()
            val url = if (isPush) {
                "$dbUrl/amountReceived.json"
            } else {
                "$dbUrl/amountReceived/$firebaseIdToUse.json"
            }

            val bodyObj = FirebaseAmountReceived(
                date = amount.date,
                amount = amount.amountReceived,
                note = amount.description,
                localId = amount.id
            )

            val jsonStr = firebaseAmountAdapter.toJson(bodyObj)
            val requestBody = jsonStr.toRequestBody("application/json; charset=utf-8".toMediaType())

            val request = Request.Builder()
                .url(url).apply {
                    if (isPush) {
                        post(requestBody)
                    } else {
                        put(requestBody)
                    }
                }
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val bodyString = response.body?.string() ?: ""
                        if (isPush) {
                            val postResponse = postResponseAdapter.fromJson(bodyString)
                            val name = postResponse?.name
                            Log.d("FirebaseService", "Successfully pushed received amount. Generated name: $name")
                            name
                        } else {
                            Log.d("FirebaseService", "Successfully updated received amount $firebaseIdToUse")
                            firebaseIdToUse
                        }
                    } else {
                        Log.e("FirebaseService", "Fail upload received amount: code ${response.code} - ${response.body?.string()}")
                        null
                    }
                }
            } catch (e: Exception) {
                Log.e("FirebaseService", "Exception upload received amount: ${e.message}", e)
                null
            }
        }
    }

    /**
     * Deletes a received amount record from Firebase Realtime Database.
     */
    suspend fun deleteReceivedAmount(baseUrl: String, firebaseId: String): Boolean {
        return withContext(Dispatchers.IO) {
            val dbUrl = cleanUrl(baseUrl) ?: return@withContext false
            val url = "$dbUrl/amountReceived/$firebaseId.json"

            val request = Request.Builder()
                .url(url)
                .delete()
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    response.isSuccessful
                }
            } catch (e: Exception) {
                Log.e("FirebaseService", "Exception deleting received amount: ${e.message}", e)
                false
            }
        }
    }

    /**
     * Fetches all received amounts from Firebase Realtime Database.
     * Returns a list of parsed ReceivedAmountEntity elements.
     */
    suspend fun fetchAllReceivedAmounts(baseUrl: String): List<ReceivedAmountEntity> {
        return withContext(Dispatchers.IO) {
            val dbUrl = cleanUrl(baseUrl) ?: return@withContext emptyList()
            val url = "$dbUrl/amountReceived.json"

            val request = Request.Builder()
                .url(url)
                .get()
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    val bodyString = response.body?.string() ?: return@withContext emptyList()
                    if (bodyString == "null" || bodyString.isBlank()) return@withContext emptyList()

                    // Parse map of firebaseKey -> Map of fields
                    val rootMap = mapAdapter.fromJson(bodyString) ?: return@withContext emptyList()
                    val amountList = mutableListOf<ReceivedAmountEntity>()

                    for ((key, value) in rootMap) {
                        if (value is Map<*, *>) {
                            val entryMap = value as Map<String, Any>
                            val date = entryMap["date"] as? String ?: ""
                            val amount = (entryMap["amount"] as? Number)?.toDouble() ?: 0.0
                            val note = entryMap["note"] as? String ?: ""

                            amountList.add(
                                ReceivedAmountEntity(
                                    date = date,
                                    amountReceived = amount,
                                    description = note,
                                    firebaseId = key.toString()
                                )
                            )
                        }
                    }
                    amountList
                }
            } catch (e: Exception) {
                Log.e("FirebaseService", "Exception fetching received amounts: ${e.message}", e)
                emptyList()
            }
        }
    }

    /**
     * Fetches all default repair templates from Firebase Realtime Database.
     */
    suspend fun fetchAllTemplates(baseUrl: String): Map<String, FirebaseRepairTemplate> {
        return withContext(Dispatchers.IO) {
            val dbUrl = cleanUrl(baseUrl) ?: return@withContext emptyMap()
            val url = "$dbUrl/defaultRepairTemplates.json"

            val request = Request.Builder()
                .url(url)
                .get()
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyMap()
                    val bodyString = response.body?.string() ?: return@withContext emptyMap()
                    if (bodyString == "null" || bodyString.isBlank()) return@withContext emptyMap()

                    val rawMap = mapAdapter.fromJson(bodyString) ?: return@withContext emptyMap()
                    val resultMap = mutableMapOf<String, FirebaseRepairTemplate>()

                    for ((key, value) in rawMap) {
                        if (value is Map<*, *>) {
                            val valMap = value as Map<*, *>
                            val modelName = valMap["modelName"]?.toString() ?: ""
                            
                            val repairType = when (val rawRepair = valMap["repairType"]) {
                                is List<*> -> rawRepair.mapNotNull { it?.toString() }
                                is String -> listOf(rawRepair)
                                else -> emptyList()
                            }
                            
                            val customerAmount = valMap["customerAmount"]?.toString()?.toDoubleOrNull() ?: 0.0
                            val wholesalerAmount = valMap["wholesalerAmount"]?.toString()?.toDoubleOrNull() ?: 0.0
                            val problem = valMap["problem"]?.toString() ?: ""
                            val status = valMap["status"]?.toString() ?: "Completed"

                            resultMap[key.toString()] = FirebaseRepairTemplate(
                                modelName = modelName,
                                repairType = repairType,
                                customerAmount = customerAmount,
                                wholesalerAmount = wholesalerAmount,
                                problem = problem,
                                status = status
                            )
                        }
                    }
                    resultMap
                }
            } catch (e: Exception) {
                Log.e("FirebaseService", "Exception fetching templates: ${e.message}", e)
                emptyMap()
            }
        }
    }

    /**
     * Saves a default template under defaultRepairTemplates/{brand}.
     */
    suspend fun saveTemplate(baseUrl: String, brand: String, template: FirebaseRepairTemplate): Boolean {
        return withContext(Dispatchers.IO) {
            val dbUrl = cleanUrl(baseUrl) ?: return@withContext false
            val encodedBrand = java.net.URLEncoder.encode(brand.trim(), "UTF-8")
                .replace("+", "%20")
            val url = "$dbUrl/defaultRepairTemplates/$encodedBrand.json"

            val jsonStr = templateAdapter.toJson(template)
            val requestBody = jsonStr.toRequestBody("application/json; charset=utf-8".toMediaType())

            val request = Request.Builder()
                .url(url)
                .put(requestBody)
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        Log.d("FirebaseService", "Successfully saved template for brand $brand")
                        true
                    } else {
                        Log.e("FirebaseService", "Failed to save template: code ${response.code} - ${response.body?.string()}")
                        false
                    }
                }
            } catch (e: Exception) {
                Log.e("FirebaseService", "Exception saving template: ${e.message}", e)
                false
            }
        }
    }

    private fun cleanUrl(url: String): String? {
        var clean = url.trim()
        if (clean.isEmpty()) return null
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
            clean = "https://$clean"
        }
        if (clean.endsWith("/")) {
            clean = clean.substring(0, clean.length - 1)
        }
        return clean
    }

    private fun syncRefreshIdToken(apiKey: String, refreshToken: String): String? {
        val refreshUrl = "https://securetoken.googleapis.com/v1/token?key=$apiKey"
        val formBody = okhttp3.FormBody.Builder()
            .add("grant_type", "refresh_token")
            .add("refresh_token", refreshToken)
            .build()
            
        val request = okhttp3.Request.Builder()
            .url(refreshUrl)
            .post(formBody)
            .build()
            
        val refreshClient = okhttp3.OkHttpClient()
        
        try {
            refreshClient.newCall(request).execute().use { response ->
                val bodyString = response.body?.string() ?: ""
                if (response.isSuccessful) {
                    val map = mapAdapter.fromJson(bodyString)
                    val newIdToken = map?.get("id_token")?.toString()
                    val newRefreshToken = map?.get("refresh_token")?.toString()
                    
                    if (!newIdToken.isNullOrBlank()) {
                        sharedPrefs.edit().apply {
                            putString("id_token", newIdToken)
                            if (!newRefreshToken.isNullOrBlank()) {
                                putString("refresh_token", newRefreshToken)
                            }
                            apply()
                        }
                        return newIdToken
                    }
                } else {
                    Log.e("FirebaseService", "Error response from securetoken: code ${response.code} - $bodyString")
                }
            }
        } catch (e: Exception) {
            Log.e("FirebaseService", "Exception in syncRefreshIdToken: ${e.message}", e)
        }
        return null
    }
}
