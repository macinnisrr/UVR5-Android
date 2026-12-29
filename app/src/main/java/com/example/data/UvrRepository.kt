package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import android.provider.OpenableColumns
import com.example.audio.AudioMetadata
import com.example.audio.DspAlgorithmKind
import com.example.audio.ModelArchitecture
import com.example.audio.SeparationModel
import com.example.audio.SeparationParams
import com.example.audio.SeparationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.UUID

class UvrRepository(
    private val context: Context,
    private val dao: UvrDao
) {
    val jobsWithStems: Flow<List<JobWithStems>> = dao.observeAllJobsWithStems()

    val customModels: Flow<List<SeparationModel>> = dao.observeCustomModels().map { list ->
        list.map { it.toSeparationModel() }
    }

    suspend fun addCustomModel(
        displayName: String,
        architecture: ModelArchitecture,
        algorithm: DspAlgorithmKind,
        fftSize: Int,
        overlapPercent: Int,
        aggressiveness: Float,
        description: String,
        sourceFileName: String? = null
    ): SeparationModel = withContext(Dispatchers.IO) {
        val (categoryTag, rolesCsv) = when (algorithm) {
            DspAlgorithmKind.SIX_STEM_SPLIT -> "6-Stem" to "vocals,drums,bass,guitar,piano,other"
            DspAlgorithmKind.FOUR_STEM_SPLIT -> "4-Stem" to "vocals,drums,bass,other"
            DspAlgorithmKind.DEREVERB_DECAY -> "De-Reverb" to "dry,reverb"
            DspAlgorithmKind.DENOISE_FLOOR -> "Denoise" to "dry,noise"
            DspAlgorithmKind.CROWD_DIFFUSE -> "Denoise" to "dry,crowd"
            DspAlgorithmKind.WIND_LEAD_BAND -> "Single-Stem" to "wind,residual"
            DspAlgorithmKind.SINGLE_DRUMS_FOCUS -> "Single-Stem" to "drums,residual"
            DspAlgorithmKind.SINGLE_BASS_FOCUS -> "Single-Stem" to "bass,residual"
            DspAlgorithmKind.SINGLE_OTHER_FOCUS -> "Single-Stem" to "other,residual"
            else -> "2-Stem" to "vocals,instrumental"
        }
        val entity = CustomModelEntity(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            displayName = displayName.trim(),
            architectureName = architecture.name,
            categoryTag = categoryTag,
            algorithmName = algorithm.name,
            stemRoleKeysCsv = rolesCsv,
            defaultFftSize = fftSize,
            defaultOverlapPercent = overlapPercent,
            defaultAggressiveness = aggressiveness.coerceIn(0.15f, 1.0f),
            description = description.trim().ifBlank { "Custom UVR5 model preset registered on device." },
            sourceFileName = sourceFileName
        )
        dao.insertCustomModel(entity)
        entity.toSeparationModel()
    }

    suspend fun deleteCustomModel(modelId: String) = withContext(Dispatchers.IO) {
        dao.deleteCustomModelById(modelId)
    }

    suspend fun readDocumentDisplayName(uri: Uri): String = withContext(Dispatchers.IO) {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "custom_model.onnx"
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx)?.let { name = it }
                }
            }
        }
        name
    }

    suspend fun saveCompletedJob(
        metadata: AudioMetadata,
        params: SeparationParams,
        result: SeparationResult
    ): Long = withContext(Dispatchers.IO) {
        val jobEntity = SeparationJobEntity(
            trackName = metadata.displayName.substringBeforeLast('.').ifBlank { metadata.displayName },
            modelId = params.model.id,
            modelDisplayName = params.model.displayName,
            categoryTag = params.model.categoryTag,
            fftSize = params.fftSize,
            overlapPercent = params.overlapPercent,
            aggressiveness = params.aggressiveness,
            outputFormatId = params.outputFormat.id,
            sampleRate = result.sampleRate,
            durationMs = result.durationMs,
            totalSizeBytes = result.totalOutputBytes,
            originalFilePath = result.originalCopyPath,
            jobDirPath = result.jobDir.absolutePath
        )
        val jobId = dao.insertJob(jobEntity)
        val stemEntities = result.stems.map { stem ->
            StemEntity(
                jobId = jobId,
                roleKey = stem.role.key,
                filePath = stem.filePath,
                sizeBytes = stem.sizeBytes,
                peakDb = stem.peakDb,
                rmsDb = stem.rmsDb,
                waveformCsv = stem.waveformPeaks.joinToString(",") { "%.3f".format(it) }
            )
        }
        dao.insertStems(stemEntities)
        jobId
    }

    suspend fun getJobWithStems(jobId: Long): JobWithStems? = withContext(Dispatchers.IO) {
        dao.getJobWithStems(jobId)
    }

    suspend fun deleteJob(item: JobWithStems) = withContext(Dispatchers.IO) {
        dao.deleteJobById(item.job.id)
        try {
            val dir = File(item.job.jobDirPath)
            if (dir.exists()) dir.deleteRecursively()
        } catch (_: Exception) {}
    }

    suspend fun clearAllStemsAndCache(): Long = withContext(Dispatchers.IO) {
        val freed = calculateCacheSizeBytes()
        dao.deleteAllJobs()
        val stemsDir = File(context.filesDir, "stems")
        if (stemsDir.exists()) stemsDir.deleteRecursively()
        val testDir = File(context.cacheDir, "test_mix")
        if (testDir.exists()) testDir.deleteRecursively()
        freed
    }

    suspend fun calculateCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        var total = 0L
        fun dirSize(f: File) {
            if (!f.exists()) return
            if (f.isFile) {
                total += f.length()
            } else {
                f.listFiles()?.forEach { dirSize(it) }
            }
        }
        dirSize(File(context.filesDir, "stems"))
        dirSize(File(context.cacheDir, "test_mix"))
        total
    }

    suspend fun exportStemToUri(sourcePath: String, destinationUri: Uri): Result<Long> =
        withContext(Dispatchers.IO) {
            runCatching {
                val source = File(sourcePath)
                require(source.exists()) { "Stem file not found on disk." }
                val out = context.contentResolver.openOutputStream(destinationUri)
                    ?: error("Unable to open destination file.")
                out.use { output ->
                    FileInputStream(source).use { input ->
                        input.copyTo(output, 32 * 1024)
                    }
                }
                source.length()
            }
        }

    fun buildShareIntent(filePath: String, title: String): Intent? {
        val file = File(filePath)
        if (!file.exists()) return null
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "audio/wav"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
