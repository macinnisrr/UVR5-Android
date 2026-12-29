package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.RoomDatabase
import androidx.room.Transaction
import com.example.audio.DspAlgorithmKind
import com.example.audio.ModelArchitecture
import com.example.audio.SeparationModel
import com.example.audio.StemRole
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "separation_jobs")
data class SeparationJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackName: String,
    val modelId: String,
    val modelDisplayName: String,
    val categoryTag: String,
    val fftSize: Int,
    val overlapPercent: Int,
    val aggressiveness: Float,
    val outputFormatId: String,
    val sampleRate: Int,
    val durationMs: Long,
    val totalSizeBytes: Long,
    val originalFilePath: String,
    val jobDirPath: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "stems",
    foreignKeys = [
        ForeignKey(
            entity = SeparationJobEntity::class,
            parentColumns = ["id"],
            childColumns = ["jobId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("jobId")]
)
data class StemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val jobId: Long,
    val roleKey: String,
    val filePath: String,
    val sizeBytes: Long,
    val peakDb: Float,
    val rmsDb: Float,
    val waveformCsv: String
) {
    fun parsedWaveform(): List<Float> =
        if (waveformCsv.isBlank()) emptyList()
        else waveformCsv.split(',').mapNotNull { it.toFloatOrNull() }
}

@Entity(tableName = "custom_models")
data class CustomModelEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val architectureName: String,
    val categoryTag: String,
    val algorithmName: String,
    val stemRoleKeysCsv: String,
    val defaultFftSize: Int,
    val defaultOverlapPercent: Int,
    val defaultAggressiveness: Float,
    val description: String,
    val sourceFileName: String?,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    fun toSeparationModel(): SeparationModel {
        val arch = ModelArchitecture.entries.find { it.name == architectureName } ?: ModelArchitecture.CUSTOM
        val algo = DspAlgorithmKind.entries.find { it.name == algorithmName } ?: DspAlgorithmKind.VOCAL_MS_BALANCED
        val roles = stemRoleKeysCsv.split(',').mapNotNull { k ->
            val trimmed = k.trim()
            if (trimmed.isEmpty()) null else StemRole.fromKey(trimmed)
        }.ifEmpty { listOf(StemRole.VOCALS, StemRole.INSTRUMENTAL) }

        return SeparationModel(
            id = id,
            displayName = displayName,
            shortName = displayName.take(14),
            architecture = arch,
            categoryTag = categoryTag,
            description = description,
            dspStrategy = sourceFileName?.let { "Custom checkpoint profile ($it) • STFT DSP" }
                ?: "Custom user-defined UVR5 STFT DSP preset",
            algorithm = algo,
            stemRoles = roles,
            defaultFftSize = defaultFftSize,
            defaultOverlapPercent = defaultOverlapPercent,
            defaultAggressiveness = defaultAggressiveness,
            qualityScore = 5,
            speedScore = if (defaultFftSize >= 4096) 3 else 4,
            estimatedRamMb = if (roles.size >= 6) 240 else if (roles.size >= 4) 180 else 110,
            isCustom = true,
            sourceFileName = sourceFileName
        )
    }
}

data class JobWithStems(
    @Embedded val job: SeparationJobEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "jobId"
    )
    val stems: List<StemEntity>
)

@Dao
interface UvrDao {
    @Transaction
    @Query("SELECT * FROM separation_jobs ORDER BY createdAtMs DESC")
    fun observeAllJobsWithStems(): Flow<List<JobWithStems>>

    @Transaction
    @Query("SELECT * FROM separation_jobs WHERE id = :jobId")
    suspend fun getJobWithStems(jobId: Long): JobWithStems?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJob(job: SeparationJobEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStems(stems: List<StemEntity>)

    @Query("DELETE FROM separation_jobs WHERE id = :jobId")
    suspend fun deleteJobById(jobId: Long)

    @Query("DELETE FROM separation_jobs")
    suspend fun deleteAllJobs()

    @Query("SELECT * FROM custom_models ORDER BY createdAtMs DESC")
    fun observeCustomModels(): Flow<List<CustomModelEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomModel(model: CustomModelEntity)

    @Query("DELETE FROM custom_models WHERE id = :modelId")
    suspend fun deleteCustomModelById(modelId: String)
}

@Database(
    entities = [SeparationJobEntity::class, StemEntity::class, CustomModelEntity::class],
    version = 2,
    exportSchema = false
)
abstract class UvrDatabase : RoomDatabase() {
    abstract fun uvrDao(): UvrDao
}
