package com.example.smartgeo_taggedlandmarks.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartgeo_taggedlandmarks.database.LandmarkEntity
import com.example.smartgeo_taggedlandmarks.repository.VisitRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

class VisitViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository =
        VisitRepository(application)

    // =====================================
    // COMPLETED VISIT HISTORY
    // =====================================

    val visitHistory = repository.visitHistory
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // =====================================
    // PENDING AND FAILED VISITS
    // =====================================

    val pendingVisits = repository.pendingVisits
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // =====================================
    // LOADING STATE
    // =====================================

    private val _isLoading =
        MutableStateFlow(false)

    val isLoading: StateFlow<Boolean> =
        _isLoading

    // =====================================
    // OPERATION MESSAGE
    // =====================================

    data class VisitMessage(
        val text: String,
        val isSuccess: Boolean
    )

    private val _message =
        MutableStateFlow<VisitMessage?>(null)

    val message: StateFlow<VisitMessage?> =
        _message

    // =====================================
    // BACKGROUND VISIT RESULT MESSAGES
    // =====================================

    private val resultChannel =
        Channel<VisitMessage>(Channel.UNLIMITED)

    val resultMessages =
        resultChannel.receiveAsFlow()

    private val observerReady =
        CompletableDeferred<Unit>()

    init {

        observeVisitResults()
    }

    // =====================================
    // OBSERVE COMPLETED AND FAILED VISITS
    // =====================================

    private fun observeVisitResults() {

        viewModelScope.launch {

            var previousCompletedIds: Set<Int>? = null

            var previousFailedIds: Set<Int>? = null

            try {

                combine(
                    repository.visitHistory,
                    repository.pendingVisits
                ) { history, pending ->

                    Pair(history, pending)

                }.collect { (history, pending) ->

                    val failedVisits = pending.filter {

                        it.status == "failed"
                    }

                    val completedIds =
                        history.map { it.id }.toSet()

                    val failedIds =
                        failedVisits.map { it.id }.toSet()

                    // Ignore historical records on first load
                    if (
                        previousCompletedIds == null ||
                        previousFailedIds == null
                    ) {

                        previousCompletedIds = completedIds

                        previousFailedIds = failedIds

                        observerReady.complete(Unit)

                    } else {

                        val oldCompletedIds =
                            previousCompletedIds.orEmpty()

                        val oldFailedIds =
                            previousFailedIds.orEmpty()

                        // Detect newly completed visits
                        history.filter {

                            it.id !in oldCompletedIds

                        }.forEach { visit ->

                            val distance = String.format(
                                Locale.getDefault(),
                                "%.2f",
                                visit.distance
                            )

                            resultChannel.trySend(

                                VisitMessage(

                                    text =
                                        "Visit completed: " +
                                                "${visit.landmarkTitle}\n" +
                                                "Distance: $distance metres",

                                    isSuccess = true
                                )
                            )
                        }

                        // Detect newly failed visits
                        failedVisits.filter {

                            it.id !in oldFailedIds

                        }.forEach { visit ->

                            resultChannel.trySend(

                                VisitMessage(

                                    text =
                                        "Unable to complete visit to " +
                                                "${visit.landmarkTitle}.",

                                    isSuccess = false
                                )
                            )
                        }

                        // Update observed records
                        previousCompletedIds = completedIds

                        previousFailedIds = failedIds
                    }
                }

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                observerReady.completeExceptionally(e)

                resultChannel.trySend(

                    VisitMessage(

                        text = "Unable to observe visit results.",

                        isSuccess = false
                    )
                )
            }
        }
    }

    // =====================================
    // QUEUE LANDMARK VISIT
    // =====================================

    fun queueVisit(
        landmark: LandmarkEntity,
        userLatitude: Double,
        userLongitude: Double
    ) {

        if (_isLoading.value) return

        _isLoading.value = true

        _message.value = null

        viewModelScope.launch {

            try {

                // Ensure existing history has been observed
                observerReady.await()

                repository.queueVisit(

                    landmark = landmark,

                    userLatitude = userLatitude,

                    userLongitude = userLongitude
                )

                _message.value = VisitMessage(

                    text = "Visit queued for processing.",

                    isSuccess = true
                )

            } catch (e: CancellationException) {

                throw e

            } catch (e: IllegalArgumentException) {

                _message.value = VisitMessage(

                    text = e.message
                        ?: "Invalid visit information.",

                    isSuccess = false
                )

            } catch (e: Exception) {

                _message.value = VisitMessage(

                    text = "Unable to queue visit. " +
                            "Please try again.",

                    isSuccess = false
                )

            } finally {

                _isLoading.value = false
            }
        }
    }

    // =====================================
    // RECOVER UNFINISHED VISITS
    // =====================================

    fun resumePendingVisits() {

        viewModelScope.launch {

            try {

                repository.resumePendingVisits()

            } catch (e: CancellationException) {

                throw e

            } catch (e: Exception) {

                _message.value = VisitMessage(

                    text = "Unable to resume pending visits.",

                    isSuccess = false
                )
            }
        }
    }

    // =====================================
    // CLEAR OPERATION MESSAGE
    // =====================================

    fun clearMessage() {

        _message.value = null
    }
}