package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trials")
data class TrialEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userId: String,
    val activityId: String,
    val trialNumber: Int,
    val fileName: String,
    val savedPath: String,
    val timestamp: Long,
    val durationMs: Long,
    val rowCount: Int
)
