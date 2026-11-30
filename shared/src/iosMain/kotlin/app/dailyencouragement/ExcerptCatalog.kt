package app.dailyencouragement

import androidx.sqlite.SQLiteException
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver

/**
 * Queries the read-only catalog in the app or widget bundle.
 * Each call owns its connection, so the catalog can be used from different threads.
 */
class ExcerptCatalog @Throws(IllegalStateException::class) constructor(private val path: String) {
    init {
        check(path.isNotBlank()) { "Missing excerpt catalog path" }
    }

    @Throws(IllegalStateException::class)
    fun entry(source: String, month: Int, day: Int): CatalogEntry? =
        query(CatalogQueries.findByDate) { statement ->
            statement.bindText(1, source)
            statement.bindInt(2, month)
            statement.bindInt(3, day)
            if (!statement.step()) return@query null
            // Columns are excerpt.* in schema order, then the three joined citation fields.
            CatalogEntry(
                statement.getLong(0), statement.getText(1), statement.getInt(2), statement.getInt(3),
                statement.getText(4), statement.intOrZero(5), statement.textOrNull(6),
                statement.intOrZero(8), statement.textOrNull(9), statement.textOrNull(10),
            )
        }

    @Throws(IllegalStateException::class)
    fun search(query: String, source: String?): List<CatalogSearchHit> {
        val terms = keywordQuery(query)
        if (terms.isEmpty()) return emptyList()
        return query(CatalogQueries.search) { statement ->
            statement.bindText(1, terms)
            if (source == null) statement.bindNull(2) else statement.bindText(2, source)
            buildList {
                while (statement.step()) {
                    add(CatalogSearchHit(statement.getLong(0), statement.getText(1),
                        statement.getInt(2), statement.getInt(3), statement.getText(4)))
                }
            }
        }
    }

    private fun <T> query(sql: String, read: (SQLiteStatement) -> T): T = try {
        BundledSQLiteDriver().open(path, OpenReadOnly).use { connection ->
            connection.prepare(sql).use(read)
        }
    } catch (failure: SQLiteException) {
        throw IllegalStateException("Could not read the excerpt catalog", failure)
    }

    private fun SQLiteStatement.textOrNull(index: Int): String? = if (isNull(index)) null else getText(index)
    private fun SQLiteStatement.intOrZero(index: Int): Int = if (isNull(index)) 0 else getInt(index)

    private companion object {
        const val OpenReadOnly = 0x00000001 // SQLite SQLITE_OPEN_READONLY
    }
}
