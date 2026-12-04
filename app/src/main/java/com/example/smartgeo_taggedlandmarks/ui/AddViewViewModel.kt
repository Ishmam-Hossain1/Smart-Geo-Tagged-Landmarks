package com.example.smartgeo_taggedlandmarks.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartgeo_taggedlandmarks.database.LandmarkEntity
import com.example.smartgeo_taggedlandmarks.database.DeletedLandmarkEntity
import com.example.smartgeo_taggedlandmarks.repository.LandmarkRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import okhttp3.MultipartBody
import retrofit2.HttpException
import java.io.IOException

class AddViewViewModel(application: Application) :
    AndroidViewModel(application) {

    private val repository = LandmarkRepository(application)

    // =====================================
    // ACTIVE AND DELETED LANDMARKS
    // =====================================

    val landmarks = repository.landmarks.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val deletedLandmarks = repository.deletedLandmarks.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    // =====================================
    // LOADING STATE
    // =====================================

    private val _isLoading = MutableStateFlow(false)

    val isLoading = _isLoading.asStateFlow()

    // =====================================
    // OPERATION TYPES
    // =====================================

    enum class Operation {
        REFRESH,
        CREATE,
        DELETE,
        RESTORE
    }

    // =====================================
    // SUCCESS AND ERROR MESSAGES
    // =====================================

    data class OperationMessage(
        val text: String,
        val isSuccess: Boolean,
        val operation: Operation
    )

    private val _message =
        MutableStateFlow<OperationMessage?>(null)

    val message = _message.asStateFlow()

    // =====================================
    // REFRESH LANDMARKS
    // =====================================

    fun refreshLandmarks() {

        executeOperation(Operation.REFRESH) {

            repository.refreshLandmarks()

            "Landmarks refreshed successfully."
        }
    }

    // =====================================
    // CREATE LANDMARK
    // =====================================

    fun createLandmark(
        title: String,
        latitude: Double,
        longitude: Double,
        image: MultipartBody.Part?
    ) {

        executeOperation(Operation.CREATE) {

            val refreshed = repository.createLandmark(
                title = title,
                latitude = latitude,
                longitude = longitude,
                image = image
            )

            if (refreshed) {

                "Landmark created successfully."

            } else {

                "Landmark created successfully, " +
                        "but the local list could not be refreshed."
            }
        }
    }

    // =====================================
    // SOFT DELETE LANDMARK
    // =====================================

    fun deleteLandmark(
        landmark: LandmarkEntity
    ) {

        executeOperation(Operation.DELETE) {

            val refreshed = repository.deleteLandmark(
                landmark
            )

            if (refreshed) {

                "Landmark deleted successfully."

            } else {

                "Landmark deleted successfully, " +
                        "but the local list could not be refreshed."
            }
        }
    }

    // =====================================
    // RESTORE LANDMARK
    // =====================================

    fun restoreLandmark(
        landmark: DeletedLandmarkEntity
    ) {

        executeOperation(Operation.RESTORE) {

            val refreshed = repository.restoreLandmark(
                landmark
            )

            if (refreshed) {

                "Landmark restored successfully."

            } else {

                "Landmark restored successfully, " +
                        "but the local list could not be refreshed."
            }
        }
    }

    // =====================================
    // COMMON OPERATION HANDLER
    // =====================================

    private fun executeOperation(
        operation: Operation,
        action: suspend () -> String
    ) {

        // Prevent duplicate submissions
        if (_isLoading.value) return

        _isLoading.value = true

        _message.value = null

        viewModelScope.launch {

            try {

                val successMessage = action()

                _message.value = OperationMessage(
                    text = successMessage,
                    isSuccess = true,
                    operation = operation
                )

            } catch (e: CancellationException) {

                throw e

            } catch (e: IllegalArgumentException) {

                _message.value = OperationMessage(
                    text = e.message ?: "Invalid input.",
                    isSuccess = false,
                    operation = operation
                )

            } catch (e: IOException) {

                val errorText =
                    if (operation == Operation.REFRESH) {

                        "Unable to connect. Showing cached landmarks."

                    } else {

                        "Network error. Unable to confirm the operation. " +
                                "Refresh landmarks before trying again."
                    }

                _message.value = OperationMessage(
                    text = errorText,
                    isSuccess = false,
                    operation = operation
                )

            } catch (e: HttpException) {

                val response = e.response()

                val requestUrl = response?.raw()?.request()?.url()

                val errorBody = response?.errorBody()?.string()

                android.util.Log.e(
                    "CREATE_DEBUG",
                    "HTTP Code: ${e.code()}"
                )

                android.util.Log.e(
                    "CREATE_DEBUG",
                    "Action: ${requestUrl?.queryParameter("action")}"
                )

                android.util.Log.e(
                    "CREATE_DEBUG",
                    "Key included: ${!requestUrl?.queryParameter("key").isNullOrBlank()}"
                )

                android.util.Log.e(
                    "CREATE_DEBUG",
                    "Server response: $errorBody"
                )

                val errorText = when (e.code()) {

                    400 -> "Invalid request."

//                    403 -> "Invalid or expired API key."

                    403 -> {
                        val serverError = try {
                            org.json.JSONObject(errorBody ?: "")
                                .optString("error", "Unknown error")
                        } catch (ex: Exception) {
                            "Non-JSON server response"
                        }

                        "HTTP 403: $serverError"
                    }

                    404 -> "Landmark not found."

                    413 -> "Selected image is too large."

                    500 -> "Server error. Please try again."

                    else -> "API error: ${e.code()}"
                }

                _message.value = OperationMessage(
                    text = errorText,
                    isSuccess = false,
                    operation = operation
                )

            } catch (e: Exception) {

                _message.value = OperationMessage(
                    text = e.message ?: "Operation failed.",
                    isSuccess = false,
                    operation = operation
                )

            } finally {

                _isLoading.value = false
            }
        }
    }

    // =====================================
    // CLEAR MESSAGE
    // =====================================

    fun clearMessage() {

        _message.value = null
    }
}