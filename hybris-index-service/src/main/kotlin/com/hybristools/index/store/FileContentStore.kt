package com.hybristools.index.store

import com.hybristools.index.db.Database
import com.hybristools.index.model.FileInfo
import com.hybristools.index.model.FileSearchResult
import com.hybristools.index.model.LineMatch
import com.hybristools.index.model.SourceFileRecord
import mu.KotlinLogging
import java.util.regex.PatternSyntaxException

private val logger = KotlinLogging.logger {}

class FileContentStore(private val db: Database) {

    fun insertBatch(files: List<SourceFileRecord>) {
        if (files.isEmpty()) return

        db.transaction { conn ->
            val sql = """
                INSERT INTO source_files (file_path, relative_path, extension_name, file_type, content, line_count, size_bytes)
                VALUES (?, ?, ?, ?, ?, ?, ?)
            """
            conn.prepareStatement(sql).use { stmt ->
                for ((i, file) in files.withIndex()) {
                    stmt.setString(1, file.filePath)
                    stmt.setString(2, file.relativePath)
                    stmt.setString(3, file.extensionName)
                    stmt.setString(4, file.fileType)
                    stmt.setString(5, file.content)
                    stmt.setInt(6, file.lineCount)
                    stmt.setLong(7, file.sizeBytes)
                    stmt.addBatch()
                    if ((i + 1) % BATCH_SIZE == 0) {
                        stmt.executeBatch()
                    }
                }
                stmt.executeBatch()
            }
        }
    }

    fun deleteAll() {
        db.connection.createStatement().use { stmt ->
            stmt.execute("DELETE FROM source_files")
        }
    }

    fun count(): Int {
        return db.connection.prepareStatement("SELECT COUNT(*) FROM source_files").use { stmt ->
            val rs = stmt.executeQuery()
            if (rs.next()) rs.getInt(1) else 0
        }
    }

    fun search(query: String, fileType: String? = null, extensionName: String? = null, limit: Int = 50, regex: Boolean = false): List<FileSearchResult> {
        // When regex mode, validate and compile the pattern early
        val regexPattern: Regex? = if (regex) {
            try {
                Regex(query, RegexOption.IGNORE_CASE)
            } catch (e: PatternSyntaxException) {
                logger.warn { "Invalid regex pattern: $query" }
                return emptyList()
            }
        } else null

        // For FTS narrowing, build query from words
        val ftsQuery = if (regex) {
            // Use OR semantics for regex: any extracted word narrows candidates
            val words = extractAlphanumericWords(query)
            if (words.isEmpty()) return emptyList()
            words.joinToString(" OR ") { "\"${it}\"*" }
        } else {
            SearchStore.sanitizeFtsQuery(query)
        }
        if (ftsQuery.isBlank()) return emptyList()

        // Phase 1: FTS5 MATCH to find matching files
        val filterClauses = mutableListOf<String>()
        val params = mutableListOf<Any>()

        // FTS match on content column
        val ftsFilter = "fts_source_files MATCH ?"
        params.add("content:$ftsQuery")

        if (fileType != null) {
            filterClauses.add("sf.file_type = ?")
            params.add(fileType)
        }
        if (extensionName != null) {
            filterClauses.add("sf.extension_name = ?")
            params.add(extensionName)
        }

        val whereExtra = if (filterClauses.isNotEmpty()) " AND " + filterClauses.joinToString(" AND ") else ""

        val sql = """
            SELECT sf.file_path, sf.relative_path, sf.extension_name, sf.file_type, sf.content,
                   bm25(fts_source_files) as rank
            FROM fts_source_files fts
            JOIN source_files sf ON sf.id = fts.rowid
            WHERE $ftsFilter$whereExtra
            ORDER BY rank
            LIMIT ?
        """

        val matchedFiles = db.connection.prepareStatement(sql).use { stmt ->
            var idx = 1
            for (param in params) {
                when (param) {
                    is String -> stmt.setString(idx++, param)
                    is Int -> stmt.setInt(idx++, param)
                }
            }
            stmt.setInt(idx, limit)

            val rs = stmt.executeQuery()
            val files = mutableListOf<RawFileMatch>()
            while (rs.next()) {
                files.add(RawFileMatch(
                    filePath = rs.getString("file_path"),
                    relativePath = rs.getString("relative_path"),
                    extensionName = rs.getString("extension_name"),
                    fileType = rs.getString("file_type"),
                    content = rs.getString("content"),
                    rank = rs.getDouble("rank")
                ))
            }
            files
        }

        // Phase 2: Extract exact line numbers from content
        return if (regex && regexPattern != null) {
            matchedFiles.map { file ->
                val lineMatches = mutableListOf<LineMatch>()
                file.content.lineSequence().forEachIndexed { index, line ->
                    if (regexPattern.containsMatchIn(line)) {
                        lineMatches.add(LineMatch(lineNumber = index + 1, lineContent = line))
                    }
                }
                FileSearchResult(
                    filePath = file.filePath,
                    relativePath = file.relativePath,
                    extensionName = file.extensionName,
                    fileType = file.fileType,
                    matches = lineMatches,
                    rank = file.rank
                )
            }
        } else {
            val queryTerms = query.trim().lowercase().split("\\s+".toRegex()).filter { it.isNotBlank() }
            matchedFiles.map { file ->
                val lineMatches = mutableListOf<LineMatch>()
                file.content.lineSequence().forEachIndexed { index, line ->
                    val lineLower = line.lowercase()
                    if (queryTerms.any { term -> lineLower.contains(term) }) {
                        lineMatches.add(LineMatch(lineNumber = index + 1, lineContent = line))
                    }
                }
                FileSearchResult(
                    filePath = file.filePath,
                    relativePath = file.relativePath,
                    extensionName = file.extensionName,
                    fileType = file.fileType,
                    matches = lineMatches,
                    rank = file.rank
                )
            }
        }
    }

    fun searchFiles(query: String, regex: Boolean = false, limit: Int = 50): List<FileInfo> {
        if (regex) {
            val regexPattern = try {
                Regex(query, RegexOption.IGNORE_CASE)
            } catch (e: PatternSyntaxException) {
                logger.warn { "Invalid regex pattern for file search: $query" }
                return emptyList()
            }
            // Fetch candidates and filter in Kotlin
            val sql = "SELECT file_path, relative_path, extension_name, file_type, line_count, size_bytes FROM source_files"
            return db.connection.prepareStatement(sql).use { stmt ->
                val rs = stmt.executeQuery()
                val results = mutableListOf<FileInfo>()
                while (rs.next()) {
                    val relativePath = rs.getString("relative_path")
                    if (regexPattern.containsMatchIn(relativePath)) {
                        results.add(FileInfo(
                            filePath = rs.getString("file_path"),
                            relativePath = relativePath,
                            extensionName = rs.getString("extension_name"),
                            fileType = rs.getString("file_type"),
                            lineCount = rs.getInt("line_count"),
                            sizeBytes = rs.getLong("size_bytes")
                        ))
                        if (results.size >= limit) break
                    }
                }
                results
            }
        } else {
            val sql = """
                SELECT file_path, relative_path, extension_name, file_type, line_count, size_bytes
                FROM source_files
                WHERE relative_path LIKE ?
                LIMIT ?
            """
            return db.connection.prepareStatement(sql).use { stmt ->
                stmt.setString(1, "%$query%")
                stmt.setInt(2, limit)
                val rs = stmt.executeQuery()
                val results = mutableListOf<FileInfo>()
                while (rs.next()) {
                    results.add(FileInfo(
                        filePath = rs.getString("file_path"),
                        relativePath = rs.getString("relative_path"),
                        extensionName = rs.getString("extension_name"),
                        fileType = rs.getString("file_type"),
                        lineCount = rs.getInt("line_count"),
                        sizeBytes = rs.getLong("size_bytes")
                    ))
                }
                results
            }
        }
    }

    fun getFileContent(filePath: String): String? {
        return db.connection.prepareStatement(
            "SELECT content FROM source_files WHERE file_path = ?"
        ).use { stmt ->
            stmt.setString(1, filePath)
            val rs = stmt.executeQuery()
            if (rs.next()) rs.getString("content") else null
        }
    }

    private data class RawFileMatch(
        val filePath: String,
        val relativePath: String,
        val extensionName: String?,
        val fileType: String,
        val content: String,
        val rank: Double
    )

    companion object {
        private const val BATCH_SIZE = 500

        /** Extract alphanumeric words (2+ chars) from a regex pattern for FTS narrowing. */
        fun extractAlphanumericWords(pattern: String): List<String> {
            return Regex("[a-zA-Z0-9]{2,}").findAll(pattern).map { it.value }.toList()
        }
    }
}
