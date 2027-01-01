package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.model.AspectRatioMode
import com.example.model.BackgroundMusic
import com.example.model.EditorSnapshot
import com.example.model.ProjectSummary
import com.example.model.VideoClip
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class LoadedProject(
    val id: String,
    val title: String,
    val snapshot: EditorSnapshot
)

class ProjectRepository(
    private val context: Context,
    private val projectDao: ProjectDao
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val clipListType = Types.newParameterizedType(List::class.java, SerializedClip::class.java)
    private val clipListAdapter = moshi.adapter<List<SerializedClip>>(clipListType)

    val recentProjects: Flow<List<ProjectSummary>> = projectDao.getAllProjects().map { list ->
        list.map { entity ->
            ProjectSummary(
                id = entity.id,
                title = entity.title,
                clipCount = entity.clipCount,
                totalDurationMs = entity.totalDurationMs,
                thumbnailPath = entity.thumbnailPath,
                updatedAt = entity.updatedAt
            )
        }
    }

    suspend fun saveProject(
        id: String,
        title: String,
        snapshot: EditorSnapshot
    ) = withContext(Dispatchers.IO) {
        if (snapshot.clips.isEmpty()) return@withContext

        val serialized = snapshot.clips.mapNotNull { clip ->
            val uri = clip.uri ?: return@mapNotNull null
            SerializedClip(
                id = clip.id,
                uriString = uri.toString(),
                displayName = clip.displayName,
                durationMs = clip.durationMs,
                trimStartMs = clip.trimStartMs,
                trimEndMs = clip.trimEndMs,
                width = clip.width,
                height = clip.height,
                fps = clip.fps,
                sizeBytes = clip.sizeBytes,
                formatLabel = clip.formatLabel,
                isSample = clip.isSample
            )
        }

        val clipsJson = clipListAdapter.toJson(serialized)
        val thumbBitmap = snapshot.clips.firstOrNull { it.thumbnailBitmap != null }?.thumbnailBitmap
        val thumbPath = saveThumbnail(id, thumbBitmap)

        val entity = ProjectEntity(
            id = id,
            title = title.ifBlank { "Untitled Project" },
            clipsJson = clipsJson,
            musicUriString = snapshot.backgroundMusic?.uri?.toString(),
            musicName = snapshot.backgroundMusic?.displayName,
            musicDurationMs = snapshot.backgroundMusic?.durationMs ?: 0L,
            musicIsDemo = snapshot.backgroundMusic?.isDemo ?: false,
            videoVolume = snapshot.videoVolume,
            musicVolume = snapshot.musicVolume,
            smoothTransitions = snapshot.smoothTransitions,
            aspectRatioName = snapshot.aspectRatio.name,
            clipCount = snapshot.clips.size,
            totalDurationMs = snapshot.totalDurationMs,
            thumbnailPath = thumbPath,
            updatedAt = System.currentTimeMillis()
        )
        projectDao.upsertProject(entity)
    }

    suspend fun loadProject(
        projectId: String,
        thumbnailLoader: suspend (Uri) -> Bitmap?
    ): LoadedProject? = withContext(Dispatchers.IO) {
        val entity = projectDao.getProjectById(projectId) ?: return@withContext null
        val serializedList = try {
            clipListAdapter.fromJson(entity.clipsJson) ?: emptyList()
        } catch (e: Exception) {
            Log.e("ProjectRepository", "Failed to parse clips JSON", e)
            emptyList()
        }

        val clips = serializedList.map { sc ->
            val uri = Uri.parse(sc.uriString)
            val thumb = try {
                thumbnailLoader(uri)
            } catch (_: Exception) {
                null
            }
            VideoClip(
                id = sc.id,
                uri = uri,
                displayName = sc.displayName,
                durationMs = sc.durationMs,
                trimStartMs = sc.trimStartMs,
                trimEndMs = sc.trimEndMs,
                width = sc.width,
                height = sc.height,
                fps = sc.fps,
                sizeBytes = sc.sizeBytes,
                formatLabel = sc.formatLabel,
                thumbnailBitmap = thumb,
                isSample = sc.isSample
            )
        }

        val music = entity.musicUriString?.let { uriStr ->
            BackgroundMusic(
                uri = Uri.parse(uriStr),
                displayName = entity.musicName ?: "Background Music",
                durationMs = entity.musicDurationMs,
                isDemo = entity.musicIsDemo
            )
        }

        val aspect = try {
            AspectRatioMode.valueOf(entity.aspectRatioName)
        } catch (_: Exception) {
            AspectRatioMode.AUTO_FIT
        }

        LoadedProject(
            id = entity.id,
            title = entity.title,
            snapshot = EditorSnapshot(
                clips = clips,
                backgroundMusic = music,
                videoVolume = entity.videoVolume,
                musicVolume = entity.musicVolume,
                smoothTransitions = entity.smoothTransitions,
                aspectRatio = aspect
            )
        )
    }

    suspend fun deleteProject(projectId: String) = withContext(Dispatchers.IO) {
        projectDao.deleteProjectById(projectId)
        val thumbFile = File(File(context.filesDir, "project_thumbs"), "$projectId.jpg")
        if (thumbFile.exists()) {
            thumbFile.delete()
        }
    }

    private fun saveThumbnail(projectId: String, bitmap: Bitmap?): String? {
        if (bitmap == null) return null
        return try {
            val dir = File(context.filesDir, "project_thumbs").apply { mkdirs() }
            val file = File(dir, "$projectId.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            file.absolutePath
        } catch (e: Exception) {
            Log.w("ProjectRepository", "Failed to save thumbnail", e)
            null
        }
    }

    fun decodeThumbnail(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        val f = File(path)
        if (!f.exists()) return null
        return BitmapFactory.decodeFile(f.absolutePath)
    }
}
