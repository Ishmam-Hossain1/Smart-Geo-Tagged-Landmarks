package com.example.smartgeo_taggedlandmarks.worker

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object VisitWorkScheduler {

    private const val WORK_NAME = "visit_sync_work"

    fun schedule(context: Context) {

        // Require internet connectivity
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        // Create background work request
        val workRequest =
            OneTimeWorkRequestBuilder<VisitWorker>()

                .setConstraints(constraints)

                .setBackoffCriteria(
                    BackoffPolicy.LINEAR,
                    10,
                    TimeUnit.SECONDS
                )

                .addTag(WORK_NAME)

                .build()

        // Schedule visit processing
        WorkManager.getInstance(
            context.applicationContext
        ).enqueueUniqueWork(

            WORK_NAME,

            ExistingWorkPolicy.KEEP,

            workRequest
        )
    }
}