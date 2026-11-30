package app.dailyencouragement

// Tied to the schema and FTS index in the bundled excerpts.db.
object CatalogQueries {
    const val findByDate = """
SELECT excerpt.*, wisdom_writing.id AS citation_id, wisdom_writing.title AS citation_title,
       wisdom_writing.context AS citation_context
FROM excerpt LEFT JOIN wisdom_writing ON wisdom_writing.id = excerpt.writing_id
WHERE source = :source AND month = :month AND day = :day
"""
    const val search = """
SELECT excerpt.id, source, month, day,
       snippet(excerpt_search, char(1), char(2), '…', -1, 22) AS excerpt
FROM excerpt_search JOIN excerpt ON excerpt_search.rowid = excerpt.id
WHERE excerpt_search MATCH :terms AND (:source IS NULL OR source = :source)
ORDER BY month, day, CASE WHEN source = 'dailywisdom' THEN 0 ELSE 1 END, source
"""
}
