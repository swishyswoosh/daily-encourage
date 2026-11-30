package app.dailyencouragement

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase

@Entity(tableName = "excerpt", indices = [Index(value = ["source", "month", "day"], unique = true)])
data class Excerpt(
    @PrimaryKey val id: Long,
    val source: String,
    val month: Int,
    val day: Int,
    val body: String,
    val page: Int?,
    val events: String?,
    @ColumnInfo(name = "writing_id") val writingId: Int?,
)

@Entity(tableName = "wisdom_writing")
data class WisdomWriting(@PrimaryKey val id: Int, val title: String, val context: String?)

data class ExcerptWithCitation(
    @Embedded val excerpt: Excerpt,
    @Embedded(prefix = "citation_") val citation: WisdomWriting?,
)

@Fts4(tokenizer = FtsOptions.TOKENIZER_UNICODE61, contentEntity = Excerpt::class)
@Entity(tableName = "excerpt_search")
data class ExcerptIndex(val body: String, val events: String?)

data class SearchHit(
    val id: Long,
    val source: String,
    val month: Int,
    val day: Int,
    val excerpt: String,
)

@Dao
interface Excerpts {
    @Query(CatalogQueries.findByDate)
    suspend fun forDate(source: String, month: Int, day: Int): ExcerptWithCitation?

    @Query(CatalogQueries.search)
    suspend fun search(terms: String, source: String?): List<SearchHit>
}

@Database(entities = [Excerpt::class, ExcerptIndex::class, WisdomWriting::class], version = 4, exportSchema = false)
abstract class ExcerptStore : RoomDatabase() {
    abstract fun excerpts(): Excerpts

    companion object {
        private const val CatalogFileName = "excerpts.db"
        @Volatile private var instance: ExcerptStore? = null

        fun open(context: Context): ExcerptStore = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, ExcerptStore::class.java, CatalogFileName
            )
                .createFromAsset(CatalogFileName)
                // The earlier databases contain only bundled excerpts. User and widget preferences live separately.
                .fallbackToDestructiveMigrationFrom(true, 1, 2, 3)
                .build()
                .also { instance = it }
        }
    }
}

class EncouragementPreferences(context: Context) {
    private val settings = context.applicationContext.getSharedPreferences("daily_encouragement", Context.MODE_PRIVATE)

    var source: Source
        get() = Source.fromId(settings.getString("source", null)) ?: Source.default
        set(value) { settings.edit().putString("source", value.id).apply() }

    var themeSelection: ThemeSelection
        get() = ThemeSelection.fromPreferences(
            settings.getString("theme", null),
            settings.getString("light_theme", null),
            settings.getString("dark_theme", null),
        )
        set(value) {
            settings.edit()
                .putString("theme", value.active.name)
                .putString("light_theme", value.light.name)
                .putString("dark_theme", value.dark.name)
                .apply()
        }

    var passageTextSize: PassageTextSize?
        get() = PassageTextSize.fromPreference(settings.getString("passage_text_size", null))
        set(value) { settings.edit().putString("passage_text_size", value?.fontSize?.toString()).apply() }
}
