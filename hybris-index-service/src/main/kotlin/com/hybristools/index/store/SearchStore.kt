package com.hybristools.index.store

import com.hybristools.index.db.Database
import com.hybristools.index.model.SearchResult
import mu.KotlinLogging

private val logger = KotlinLogging.logger {}

class SearchStore(private val db: Database) {

    fun search(query: String, limit: Int = 50): List<SearchResult> {
        val ftsQuery = sanitizeFtsQuery(query)
        if (ftsQuery.isBlank()) return emptyList()

        val results = mutableListOf<SearchResult>()
        results.addAll(searchTypes(query, limit))
        results.addAll(searchBeans(query, limit))
        results.addAll(searchEnums(query, limit))
        results.addAll(searchBeanDefinitions(query, limit))

        return results.sortedBy { it.rank }.take(limit)
    }

    fun searchTypes(query: String, limit: Int = 20): List<SearchResult> {
        val ftsQuery = sanitizeFtsQuery(query)
        if (ftsQuery.isBlank()) return emptyList()

        val sql = """
            SELECT code, extends_type, description, extension_name, deployment_table, bm25(fts_types) as rank
            FROM fts_types WHERE fts_types MATCH ? ORDER BY rank LIMIT ?
        """
        return db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, ftsQuery)
            stmt.setInt(2, limit)
            val rs = stmt.executeQuery()
            val results = mutableListOf<SearchResult>()
            while (rs.next()) {
                results.add(SearchResult(
                    type = "item_type",
                    name = rs.getString("code"),
                    extensionName = rs.getString("extension_name"),
                    description = rs.getString("description"),
                    rank = rs.getDouble("rank"),
                    details = mapOf(
                        "extends_type" to rs.getString("extends_type"),
                        "deployment_table" to rs.getString("deployment_table")
                    )
                ))
            }
            results
        }
    }

    fun searchBeans(query: String, limit: Int = 20): List<SearchResult> {
        val ftsQuery = sanitizeFtsQuery(query)
        if (ftsQuery.isBlank()) return emptyList()

        val sql = """
            SELECT id, class_name, parent_bean, extension_name, bm25(fts_beans) as rank
            FROM fts_beans WHERE fts_beans MATCH ? ORDER BY rank LIMIT ?
        """
        return db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, ftsQuery)
            stmt.setInt(2, limit)
            val rs = stmt.executeQuery()
            val results = mutableListOf<SearchResult>()
            while (rs.next()) {
                results.add(SearchResult(
                    type = "spring_bean",
                    name = rs.getString("id"),
                    extensionName = rs.getString("extension_name"),
                    rank = rs.getDouble("rank"),
                    details = mapOf(
                        "class_name" to rs.getString("class_name"),
                        "parent_bean" to rs.getString("parent_bean")
                    )
                ))
            }
            results
        }
    }

    fun searchEnums(query: String, limit: Int = 20): List<SearchResult> {
        val ftsQuery = sanitizeFtsQuery(query)
        if (ftsQuery.isBlank()) return emptyList()

        val sql = """
            SELECT code, description, extension_name, bm25(fts_enums) as rank
            FROM fts_enums WHERE fts_enums MATCH ? ORDER BY rank LIMIT ?
        """
        return db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, ftsQuery)
            stmt.setInt(2, limit)
            val rs = stmt.executeQuery()
            val results = mutableListOf<SearchResult>()
            while (rs.next()) {
                results.add(SearchResult(
                    type = "enum_type",
                    name = rs.getString("code"),
                    extensionName = rs.getString("extension_name"),
                    description = rs.getString("description"),
                    rank = rs.getDouble("rank")
                ))
            }
            results
        }
    }

    fun searchBeanDefinitions(query: String, limit: Int = 20): List<SearchResult> {
        val ftsQuery = sanitizeFtsQuery(query)
        if (ftsQuery.isBlank()) return emptyList()

        val sql = """
            SELECT class_name, type, extends_type, description, extension_name, bm25(fts_bean_definitions) as rank
            FROM fts_bean_definitions WHERE fts_bean_definitions MATCH ? ORDER BY rank LIMIT ?
        """
        return db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, ftsQuery)
            stmt.setInt(2, limit)
            val rs = stmt.executeQuery()
            val results = mutableListOf<SearchResult>()
            while (rs.next()) {
                results.add(SearchResult(
                    type = "bean_definition",
                    name = rs.getString("class_name"),
                    extensionName = rs.getString("extension_name"),
                    description = rs.getString("description"),
                    rank = rs.getDouble("rank"),
                    details = mapOf(
                        "bean_type" to rs.getString("type"),
                        "extends_type" to rs.getString("extends_type")
                    )
                ))
            }
            results
        }
    }

    companion object {
        fun sanitizeFtsQuery(query: String): String {
            // Split into words, sanitize each, and add prefix matching with *
            return query.trim()
                .split("\\s+".toRegex())
                .filter { it.isNotBlank() }
                .joinToString(" ") { word ->
                    val clean = word.replace("\"", "")
                    "\"${clean}\"*"
                }
        }
    }
}
