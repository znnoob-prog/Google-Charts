package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.model.ChartConfig
import com.example.model.ChartDataTable
import com.example.model.ChartDocument
import com.example.model.ChartType
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "charts")
data class ChartEntity(
    @PrimaryKey val id: String,
    val chartType: String,
    val title: String,
    val configJson: String,
    val dataJson: String,
    val spreadsheetId: String?,
    val spreadsheetName: String?,
    val sheetTabName: String?,
    val sheetRange: String?,
    val embeddedChartId: Int?,
    val updatedAtMillis: Long,
)

@Dao
interface ChartDao {
    @Query("SELECT * FROM charts ORDER BY updatedAtMillis DESC")
    fun observeAll(): Flow<List<ChartEntity>>

    @Query("SELECT COUNT(*) FROM charts")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ChartEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ChartEntity>)

    @Query("DELETE FROM charts WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(entities = [ChartEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chartDao(): ChartDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "google_charts.db",
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}

class ChartLocalRepository(private val dao: ChartDao) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val configAdapter = moshi.adapter(ChartConfig::class.java)
    private val dataAdapter = moshi.adapter(ChartDataTable::class.java)

    val charts: Flow<List<ChartDocument>> = dao.observeAll().map { list ->
        list.mapNotNull { entity -> entity.toDocumentOrNull() }
    }

    suspend fun count(): Int = dao.count()

    suspend fun save(doc: ChartDocument) {
        dao.upsert(doc.toEntity())
    }

    suspend fun saveAll(docs: List<ChartDocument>) {
        dao.upsertAll(docs.map { it.toEntity() })
    }

    suspend fun delete(id: String) {
        dao.deleteById(id)
    }

    private fun ChartDocument.toEntity(): ChartEntity = ChartEntity(
        id = id,
        chartType = chartType.name,
        title = config.title,
        configJson = configAdapter.toJson(config),
        dataJson = dataAdapter.toJson(data),
        spreadsheetId = spreadsheetId,
        spreadsheetName = spreadsheetName,
        sheetTabName = sheetTabName,
        sheetRange = sheetRange,
        embeddedChartId = embeddedChartId,
        updatedAtMillis = updatedAtMillis,
    )

    private fun ChartEntity.toDocumentOrNull(): ChartDocument? = runCatching {
        val isLegacyArea3d = chartType == "AREA_3D"
        val type = if (isLegacyArea3d) {
            ChartType.PIE_3D
        } else {
            runCatching { ChartType.valueOf(chartType) }.getOrDefault(ChartType.LINE)
        }
        val rawCfg = configAdapter.fromJson(configJson) ?: ChartConfig(title = title)
        val rawTable = dataAdapter.fromJson(dataJson) ?: ChartDataTable(listOf("Category", "Value"), emptyList())
        val finalTable = if (isLegacyArea3d) {
            com.example.data.ChartDataFormatter.defaultDataForType(ChartType.PIE_3D)
        } else rawTable
        val finalCfg = if (isLegacyArea3d) {
            rawCfg.copy(
                title = if (rawCfg.title.contains("3D Area", ignoreCase = true)) "Market Share (3D Pie)" else rawCfg.title,
                subtitle = if (rawCfg.subtitle.contains("ribbon", ignoreCase = true)) "Perspective extruded 3D slices" else rawCfg.subtitle,
                legendPosition = com.example.model.LegendPosition.RIGHT,
                legendFormat = com.example.model.LegendFormat.NAME_PERCENT,
                seriesStyles = com.example.data.ChartDataFormatter.syncSeriesStyles(
                    ChartType.PIE_3D, finalTable, emptyList(), ChartType.PIE_3D.defaultPalette,
                ),
            )
        } else rawCfg
        ChartDocument(
            id = id,
            chartType = type,
            config = finalCfg,
            data = finalTable,
            spreadsheetId = spreadsheetId,
            spreadsheetName = spreadsheetName,
            sheetTabName = sheetTabName,
            sheetRange = sheetRange,
            embeddedChartId = embeddedChartId,
            updatedAtMillis = updatedAtMillis,
        )
    }.getOrNull()
}
