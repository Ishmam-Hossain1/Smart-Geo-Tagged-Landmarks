package com.example.smartgeo_taggedlandmarks.api

import okhttp3.MultipartBody
import retrofit2.http.*

interface ApiService {

    // =====================================
    // GET ALL ACTIVE LANDMARKS
    // =====================================

    @GET("api.php?action=get_landmarks")
    suspend fun getLandmarks(
        @Query("key") key: String
    ): List<Landmark>

    // =====================================
    // SUBMIT LANDMARK VISIT
    // =====================================

    @POST("api.php?action=visit_landmark")
    suspend fun visitLandmark(
        @Query("key") key: String,
        @Body request: VisitRequest
    ): VisitResponse

    // =====================================
    // CHECK BACKGROUND VISIT JOB STATUS
    // =====================================

    @GET("api.php?action=get_job_status")
    suspend fun getJobStatus(
        @Query("key") key: String,
        @Query("job_id") jobId: Int
    ): JobStatusResponse

    // =====================================
    // CREATE LANDMARK
    // =====================================

    @POST("api.php?action=create_landmark")
    suspend fun createLandmark(
        @Query("key") key: String,
        @Body body: MultipartBody
    ): CreateLandmarkResponse

    // =====================================
    // SOFT DELETE LANDMARK
    // =====================================

    @FormUrlEncoded
    @POST("api.php?action=delete_landmark")
    suspend fun deleteLandmark(
        @Query("key") key: String,
        @Field("id") id: Int
    ): StatusResponse

    // =====================================
    // RESTORE LANDMARK
    // =====================================

    @FormUrlEncoded
    @POST("api.php?action=restore_landmark")
    suspend fun restoreLandmark(
        @Query("key") key: String,
        @Field("id") id: Int
    ): StatusResponse
}