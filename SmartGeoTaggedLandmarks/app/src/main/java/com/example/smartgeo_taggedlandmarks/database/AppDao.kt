package com.example.smartgeo_taggedlandmarks.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {

    // ==============================
    // LANDMARKS
    // ==============================

    @Query("SELECT * FROM landmarks ORDER BY score DESC")
    fun getLandmarks(): Flow<List<LandmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLandmarks(
        landmarks: List<LandmarkEntity>
    )

    @Query("DELETE FROM landmarks")
    suspend fun clearLandmarks()

    @Query("DELETE FROM landmarks WHERE id = :landmarkId")
    suspend fun deleteLandmark(landmarkId: Int)

    @Transaction
    suspend fun replaceLandmarks(
        landmarks: List<LandmarkEntity>
    ) {
        clearLandmarks()
        insertLandmarks(landmarks)
    }

    // ==============================
    // VISIT HISTORY
    // ==============================

    @Query("SELECT * FROM visit_history ORDER BY visitTime DESC")
    fun getVisitHistory(): Flow<List<VisitHistoryEntity>>

    @Insert
    suspend fun insertVisitHistory(
        visit: VisitHistoryEntity
    )

    // ==============================
    // PENDING VISITS
    // ==============================

    @Insert
    suspend fun insertPendingVisit(
        visit: PendingVisitEntity
    ): Long

    @Query(
        "SELECT * FROM pending_visits " +
                "WHERE status IN ('queued', 'pending') " +
                "ORDER BY visitTime ASC"
    )
    suspend fun getPendingVisits(): List<PendingVisitEntity>

    @Update
    suspend fun updatePendingVisit(
        visit: PendingVisitEntity
    )

    @Delete
    suspend fun deletePendingVisit(
        visit: PendingVisitEntity
    ): Int

    @Query("SELECT * FROM pending_visits ORDER BY visitTime DESC")
    fun observePendingVisits(): Flow<List<PendingVisitEntity>>

    // Save completed visit and remove pending request
    @Transaction
    suspend fun completeVisit(
        pendingVisit: PendingVisitEntity,
        completedVisit: VisitHistoryEntity
    ) {
        if (deletePendingVisit(pendingVisit) > 0) {
            insertVisitHistory(completedVisit)
        }
    }

    // ==============================
    // DELETED LANDMARKS
    // ==============================

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeletedLandmark(
        landmark: DeletedLandmarkEntity
    )

    @Query("SELECT * FROM deleted_landmarks ORDER BY deletedAt DESC")
    fun getDeletedLandmarks(): Flow<List<DeletedLandmarkEntity>>

    @Delete
    suspend fun deleteDeletedLandmark(
        landmark: DeletedLandmarkEntity
    )
}