package com.example.smartgeo_taggedlandmarks.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.smartgeo_taggedlandmarks.BuildConfig
import com.example.smartgeo_taggedlandmarks.api.RetrofitClient
import com.example.smartgeo_taggedlandmarks.api.VisitRequest
import com.example.smartgeo_taggedlandmarks.database.AppDatabase
import com.example.smartgeo_taggedlandmarks.database.PendingVisitEntity
import com.example.smartgeo_taggedlandmarks.database.VisitHistoryEntity
import com.example.smartgeo_taggedlandmarks.repository.LandmarkRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import retrofit2.HttpException
import java.io.IOException

class VisitWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    private val database =
        AppDatabase.getDatabase(applicationContext)

    private val dao = database.appDao()

    private val api = RetrofitClient.apiService

    private val landmarkRepository =
        LandmarkRepository(applicationContext)

    companion object {

        private const val TAG = "VisitWorker"

        private const val MAX_POLL_ATTEMPTS = 5

        private const val POLL_INTERVAL = 2000L
    }

    // =====================================
    // BACKGROUND WORK
    // =====================================

    override suspend fun doWork(): Result {

        var landmarkRefreshRequired = false

        try {

            Log.d(
                TAG,
                "Worker started. Attempt: $runAttemptCount"
            )

            val pendingVisits =
                dao.getPendingVisits()

            if (pendingVisits.isEmpty()) {

                return Result.success()
            }

            // Process a limited batch
            for (pendingVisit in pendingVisits.take(5)) {

                val completed =
                    processVisit(pendingVisit)

                if (completed) {

                    landmarkRefreshRequired = true
                }
            }

            // Refresh scores after successful visits
            if (landmarkRefreshRequired) {

                try {

                    Log.d(TAG, "Refreshing landmark scores.")

                    landmarkRepository.refreshLandmarks()

                    Log.d(TAG, "Landmark scores refreshed.")

                } catch (e: CancellationException) {

                    throw e

                } catch (e: Exception) {

                    Log.w(
                        TAG,
                        "Landmark refresh failed."
                    )
                }
            }

            // Retry if unfinished visits remain
            return if (
                dao.getPendingVisits().isNotEmpty()
            ) {

                Result.retry()

            } else {

                Result.success()
            }

        } catch (e: CancellationException) {

            throw e

        } catch (e: Exception) {

            Log.e(
                TAG,
                "Worker execution failed: " +
                        e.javaClass.simpleName
            )

            return Result.retry()
        }
    }

    // =====================================
    // PROCESS INDIVIDUAL VISIT
    // =====================================

    private suspend fun processVisit(
        pendingVisit: PendingVisitEntity
    ): Boolean {

        var visit = pendingVisit

        try {

            // Submit visit if no job ID exists
            if (visit.jobId == null) {

                val request = VisitRequest(

                    landmark_id = visit.landmarkId,

                    user_lat = visit.userLat,

                    user_lon = visit.userLon
                )

                val response = api.visitLandmark(

                    key = BuildConfig.API_KEY,

                    request = request
                )

                if (response.job_id <= 0) {

                    markVisitFailed(
                        visit,
                        "Invalid job ID."
                    )

                    return false
                }

                // Preserve job ID in Room
                visit = visit.copy(

                    jobId = response.job_id,

                    status = "pending"
                )

                dao.updatePendingVisit(visit)

                Log.d(
                    TAG,
                    "Visit submitted. Job ID: ${response.job_id}"
                )
            }

            val jobId =
                visit.jobId ?: return false

            // =====================================
            // IMPROVED BACKGROUND POLLING
            // =====================================

            for (attempt in 1..MAX_POLL_ATTEMPTS) {

                Log.d(
                    TAG,
                    "Checking job $jobId. Poll attempt: $attempt"
                )

                val response = api.getJobStatus(

                    key = BuildConfig.API_KEY,

                    jobId = jobId
                )

                when (response.status.lowercase()) {

                    "pending" -> {

                        Log.d(
                            TAG,
                            "Job $jobId is still pending."
                        )

                        // Wait without blocking a thread
                        if (attempt < MAX_POLL_ATTEMPTS) {

                            delay(POLL_INTERVAL)
                        }
                    }

                    "done" -> {

                        val distance =
                            response.distance

                        if (
                            distance == null ||
                            !distance.isFinite() ||
                            distance < 0.0
                        ) {

                            markVisitFailed(
                                visit,
                                "Invalid distance returned."
                            )

                            return false
                        }

                        val completedVisit =
                            VisitHistoryEntity(

                                landmarkId =
                                    visit.landmarkId,

                                landmarkTitle =
                                    visit.landmarkTitle,

                                visitTime =
                                    visit.visitTime,

                                distance = distance
                            )

                        // Save completed visit and
                        // remove pending visit atomically
                        dao.completeVisit(

                            pendingVisit = visit,

                            completedVisit = completedVisit
                        )

                        Log.d(
                            TAG,
                            "Visit completed. Distance: $distance meters"
                        )

                        return true
                    }

                    "failed" -> {

                        markVisitFailed(
                            visit,
                            "Server failed to process visit."
                        )

                        return false
                    }

                    else -> {

                        markVisitFailed(
                            visit,
                            "Unknown job status."
                        )

                        return false
                    }
                }
            }

            // If still pending after all polling attempts,
            // preserve the job for WorkManager retry
            Log.d(
                TAG,
                "Job $jobId will be retried later."
            )

            return false

        } catch (e: CancellationException) {

            throw e

        } catch (e: IOException) {

            Log.w(
                TAG,
                "Network unavailable. Visit will be retried."
            )

            return false

        } catch (e: HttpException) {

            val code = e.code()

            when {

                code == 408 ||
                        code == 429 ||
                        code >= 500 -> {

                    Log.w(
                        TAG,
                        "Temporary HTTP error: $code"
                    )
                }

                code in 400..499 -> {

                    markVisitFailed(
                        visit,
                        "HTTP error: $code"
                    )
                }

                else -> {

                    Log.w(
                        TAG,
                        "Unexpected HTTP error: $code"
                    )
                }
            }

            return false

        } catch (e: Exception) {

            Log.e(
                TAG,
                "Visit processing error: " +
                        e.javaClass.simpleName
            )

            return false
        }
    }

    // =====================================
    // MARK VISIT AS FAILED
    // =====================================

    private suspend fun markVisitFailed(
        visit: PendingVisitEntity,
        reason: String
    ) {

        dao.updatePendingVisit(

            visit.copy(
                status = "failed"
            )
        )

        Log.e(
            TAG,
            "Visit ${visit.id} failed: $reason"
        )
    }
}