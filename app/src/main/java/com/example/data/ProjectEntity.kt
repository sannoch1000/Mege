package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val clipsJson: String,
    val musicUriString: String?,
    val musicName: String?,
    val musicDurationMs: Long,
    val musicIsDemo: Boolean,
    val videoVolume: Float,
    val musicVolume: Float,
    val smoothTransitions: Boolean,
    val aspectRatioName: String,
    val clipCount: Int,
    val totalDurationMs: Long,
    val thumbnailPath: String?,
    val updatedAt: Long
)

@JsonClass(generateAdapter = true)
data class SerializedClip(
    val id: String,
    val uriString: String,
    val displayName: String,
    val durationMs: Long,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val width: Int,
    val height: Int,
    val fps: Float,
    val sizeBytes: Long,
    val formatLabel: String,
    val isSample: Boolean
)
