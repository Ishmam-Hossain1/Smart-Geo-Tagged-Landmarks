package com.example.smartgeo_taggedlandmarks.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartgeo_taggedlandmarks.repository.LandmarkRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException

class LandmarkViewModel(application: Application) :
    AndroidViewModel(application) {

    private val repository = LandmarkRepository(application)

    // Minimum score filter
    private val _minimumScore = MutableStateFlow<Double?>(null)

    // Sorting order
    private val _descending = MutableStateFlow(true)

    // Loading state
    private val _isLoading = MutableStateFlow(false)
    val isLoading = _isLoading.asStateFlow()

    // Error message state
    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage = _errorMessage.asStateFlow()

    // Observe, filter and sort cached landmarks
    val landmarks = combine(
        repository.landmarks,
        _minimumScore,
        _descending
    ) { items, minimumScore, descending ->

        val filtered = items.filter {
            minimumScore == null || it.score >= minimumScore
        }

        if (descending) {
            filtered.sortedByDescending { it.score }
        } else {
            filtered.sortedBy { it.score }
        }

    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    // Fetch updated landmarks from the API
    fun refreshLandmarks() {

        if (_isLoading.value) return

        _isLoading.value = true
        _errorMessage.value = null

        viewModelScope.launch {

            try {
                repository.refreshLandmarks()

            } catch (e: CancellationException) {
                throw e

//            } catch (e: IOException) {
//                _errorMessage.value =
//                    "Unable to connect. Showing cached landmarks if available."
            } catch (e: IOException) {

                _errorMessage.value =
                    "Connection error: ${e.javaClass.simpleName}. " +
                            "Showing cached landmarks."


            } catch (e: HttpException) {

                _errorMessage.value = when (e.code()) {
                    403 -> "Invalid or expired API key."
                    500 -> "Server error. Please try again."
                    else -> "API error: ${e.code()}"
                }

//            } catch (e: Exception) {
//                _errorMessage.value =
//                    "Unable to refresh landmarks."

            } catch (e: Exception) {

                android.util.Log.e(
                    "API_DEBUG",
                    "Refresh failed: ${e.javaClass.simpleName}",
                    e
                )

                _errorMessage.value =
                    "Unable to refresh landmarks."


            } finally {
                _isLoading.value = false
            }
        }
    }

    // Update minimum score filter
    fun setMinimumScore(score: Double?) {
        _minimumScore.value = score
    }

    // Update sorting order
    fun setSortOrder(descending: Boolean) {
        _descending.value = descending
    }

    // Clear displayed error message
    fun clearError() {
        _errorMessage.value = null
    }
}