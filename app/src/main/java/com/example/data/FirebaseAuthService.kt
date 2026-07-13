package com.example.data

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.util.Log

class FirebaseAuthService {

    private val client = OkHttpClient.Builder().build()
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    // Moshi adapters
    private val authRequestAdapter = moshi.adapter(AuthRequest::class.java)
    private val authResponseAdapter = moshi.adapter(AuthResponse::class.java)
    private val resetRequestAdapter = moshi.adapter(ResetRequest::class.java)
    private val authErrorAdapter = moshi.adapter(AuthErrorContainer::class.java)

    sealed class AuthResult {
        data class Success(val idToken: String, val refreshToken: String?, val email: String, val localId: String) : AuthResult()
        data class Failure(val message: String) : AuthResult()
    }

    sealed class ResetResult {
        object Success : ResetResult()
        data class Failure(val message: String) : ResetResult()
    }

    // Auth request and response data structures
    data class AuthRequest(
        val email: String,
        val password: String,
        val returnSecureToken: Boolean = true
    )

    data class AuthResponse(
        val idToken: String?,
        val email: String?,
        val refreshToken: String?,
        val expiresIn: String?,
        val localId: String?,
        val registered: Boolean?
    )

    data class ResetRequest(
        val requestType: String = "PASSWORD_RESET",
        val email: String
    )

    // Error parsing structures
    data class AuthErrorContainer(val error: AuthErrorDetail?)
    data class AuthErrorDetail(
        val code: Int?,
        val message: String?
    )

    /**
     * Sign in a user with email and password using the Firebase Auth REST API.
     */
    suspend fun signIn(apiKey: String, email: String, password: String): AuthResult {
        if (apiKey.isBlank()) {
            return AuthResult.Failure("Firebase API Key is missing. Please configure it in Connection Settings.")
        }
        return withContext(Dispatchers.IO) {
            val url = "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=$apiKey"
            val bodyObj = AuthRequest(email = email, password = password)
            val jsonStr = authRequestAdapter.toJson(bodyObj)
            val requestBody = jsonStr.toRequestBody("application/json; charset=utf-8".toMediaType())

            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    val bodyString = response.body?.string() ?: ""
                    if (response.isSuccessful) {
                        val authResponse = authResponseAdapter.fromJson(bodyString)
                        if (authResponse != null && !authResponse.idToken.isNullOrBlank() && !authResponse.email.isNullOrBlank()) {
                            AuthResult.Success(
                                idToken = authResponse.idToken,
                                refreshToken = authResponse.refreshToken,
                                email = authResponse.email,
                                localId = authResponse.localId ?: ""
                            )
                        } else {
                            AuthResult.Failure("Invalid response from server.")
                        }
                    } else {
                        val errorMessage = parseErrorMessage(bodyString)
                        AuthResult.Failure(errorMessage)
                    }
                }
            } catch (e: Exception) {
                Log.e("FirebaseAuthService", "Sign-in network failure", e)
                AuthResult.Failure("Network error. Please check your internet connection and try again.")
            }
        }
    }

    /**
     * Register a new user with email and password using the Firebase Auth REST API.
     */
    suspend fun signUp(apiKey: String, email: String, password: String): AuthResult {
        if (apiKey.isBlank()) {
            return AuthResult.Failure("Firebase API Key is missing. Please configure it in Connection Settings.")
        }
        return withContext(Dispatchers.IO) {
            val url = "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$apiKey"
            val bodyObj = AuthRequest(email = email, password = password)
            val jsonStr = authRequestAdapter.toJson(bodyObj)
            val requestBody = jsonStr.toRequestBody("application/json; charset=utf-8".toMediaType())

            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    val bodyString = response.body?.string() ?: ""
                    if (response.isSuccessful) {
                        val authResponse = authResponseAdapter.fromJson(bodyString)
                        if (authResponse != null && !authResponse.idToken.isNullOrBlank() && !authResponse.email.isNullOrBlank()) {
                            AuthResult.Success(
                                idToken = authResponse.idToken,
                                refreshToken = authResponse.refreshToken,
                                email = authResponse.email,
                                localId = authResponse.localId ?: ""
                            )
                        } else {
                            AuthResult.Failure("Invalid response from server.")
                        }
                    } else {
                        val errorMessage = parseErrorMessage(bodyString)
                        AuthResult.Failure(errorMessage)
                    }
                }
            } catch (e: Exception) {
                Log.e("FirebaseAuthService", "Registration network failure", e)
                AuthResult.Failure("Network error. Please check your internet connection and try again.")
            }
        }
    }

    /**
     * Send a Password Reset Email using the Firebase Auth REST API.
     */
    suspend fun resetPassword(apiKey: String, email: String): ResetResult {
        if (apiKey.isBlank()) {
            return ResetResult.Failure("Firebase API Key is missing. Please configure it in Connection Settings.")
        }
        return withContext(Dispatchers.IO) {
            val url = "https://identitytoolkit.googleapis.com/v1/accounts:sendOobCode?key=$apiKey"
            val bodyObj = ResetRequest(email = email)
            val jsonStr = resetRequestAdapter.toJson(bodyObj)
            val requestBody = jsonStr.toRequestBody("application/json; charset=utf-8".toMediaType())

            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    val bodyString = response.body?.string() ?: ""
                    if (response.isSuccessful) {
                        ResetResult.Success
                    } else {
                        val errorMessage = parseErrorMessage(bodyString)
                        ResetResult.Failure(errorMessage)
                    }
                }
            } catch (e: Exception) {
                Log.e("FirebaseAuthService", "Password reset network failure", e)
                ResetResult.Failure("Network error. Please check your internet connection.")
            }
        }
    }

    private fun parseErrorMessage(errorJson: String): String {
        return try {
            val container = authErrorAdapter.fromJson(errorJson)
            val rawMessage = container?.error?.message ?: ""
            when {
                rawMessage.startsWith("EMAIL_NOT_FOUND") -> "No account found with this email."
                rawMessage.startsWith("INVALID_PASSWORD") -> "Incorrect password. Please try again."
                rawMessage.startsWith("INVALID_EMAIL") -> "Please enter a valid email address."
                rawMessage.startsWith("EMAIL_EXISTS") -> "This email address is already registered."
                rawMessage.startsWith("WEAK_PASSWORD") -> "Password must be at least 6 characters."
                rawMessage.startsWith("USER_DISABLED") -> "This user account has been disabled."
                rawMessage.startsWith("TOO_MANY_ATTEMPTS_TRY_LATER") -> "Too many attempts. Please try again later."
                rawMessage.isNotBlank() -> rawMessage.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }
                else -> "Authentication failed. Please try again."
            }
        } catch (e: Exception) {
            "An authentication error occurred. Please try again."
        }
    }
}
