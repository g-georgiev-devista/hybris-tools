package com.hybristools.index.store

import com.hybristools.index.db.Database
import com.hybristools.index.model.Extension
import mu.KotlinLogging

private val logger = KotlinLogging.logger {}

class ExtensionStore(private val db: Database) {

    fun insert(extension: Extension) {
        val sql = """
            INSERT OR REPLACE INTO extensions
            (name, directory, core_module, web_module, requires_extension, load_order, version, classprefix, is_platform)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
        """
        db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, extension.name)
            stmt.setString(2, extension.directory)
            stmt.setInt(3, if (extension.coreModule) 1 else 0)
            stmt.setInt(4, if (extension.webModule) 1 else 0)
            stmt.setString(5, extension.requiresExtension.joinToString(",").ifEmpty { null })
            stmt.setInt(6, extension.loadOrder)
            stmt.setString(7, extension.version)
            stmt.setString(8, extension.classprefix)
            stmt.setInt(9, if (extension.isPlatform) 1 else 0)
            stmt.executeUpdate()
        }
        logger.debug { "Inserted extension: ${extension.name}" }
    }

    fun insertAll(extensions: List<Extension>) {
        db.transaction { conn ->
            val sql = """
                INSERT OR REPLACE INTO extensions
                (name, directory, core_module, web_module, requires_extension, load_order, version, classprefix, is_platform)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """
            conn.prepareStatement(sql).use { stmt ->
                for (ext in extensions) {
                    stmt.setString(1, ext.name)
                    stmt.setString(2, ext.directory)
                    stmt.setInt(3, if (ext.coreModule) 1 else 0)
                    stmt.setInt(4, if (ext.webModule) 1 else 0)
                    stmt.setString(5, ext.requiresExtension.joinToString(",").ifEmpty { null })
                    stmt.setInt(6, ext.loadOrder)
                    stmt.setString(7, ext.version)
                    stmt.setString(8, ext.classprefix)
                    stmt.setInt(9, if (ext.isPlatform) 1 else 0)
                    stmt.addBatch()
                }
                stmt.executeBatch()
            }
        }
        logger.debug { "Inserted ${extensions.size} extensions" }
    }

    fun findByName(name: String): Extension? {
        val sql = "SELECT * FROM extensions WHERE name = ?"
        db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, name)
            val rs = stmt.executeQuery()
            return if (rs.next()) mapExtension(rs) else null
        }
    }

    fun findAll(): List<Extension> {
        val sql = "SELECT * FROM extensions ORDER BY load_order"
        db.connection.createStatement().use { stmt ->
            val rs = stmt.executeQuery(sql)
            val results = mutableListOf<Extension>()
            while (rs.next()) {
                results.add(mapExtension(rs))
            }
            return results
        }
    }

    fun findDependencies(extensionName: String): List<Extension> {
        val ext = findByName(extensionName) ?: return emptyList()
        if (ext.requiresExtension.isEmpty()) return emptyList()

        val placeholders = ext.requiresExtension.joinToString(",") { "?" }
        val sql = "SELECT * FROM extensions WHERE name IN ($placeholders) ORDER BY load_order"
        db.connection.prepareStatement(sql).use { stmt ->
            ext.requiresExtension.forEachIndexed { index, name ->
                stmt.setString(index + 1, name)
            }
            val rs = stmt.executeQuery()
            val results = mutableListOf<Extension>()
            while (rs.next()) {
                results.add(mapExtension(rs))
            }
            return results
        }
    }

    fun findDependents(extensionName: String): List<Extension> {
        // Scan all extensions whose requires_extension CSV contains the given name
        val sql = "SELECT * FROM extensions ORDER BY load_order"
        db.connection.createStatement().use { stmt ->
            val rs = stmt.executeQuery(sql)
            val results = mutableListOf<Extension>()
            while (rs.next()) {
                val ext = mapExtension(rs)
                if (ext.requiresExtension.contains(extensionName)) {
                    results.add(ext)
                }
            }
            return results
        }
    }

    fun deleteAll() {
        db.connection.createStatement().use { it.execute("DELETE FROM extensions") }
        logger.debug { "Deleted all extensions" }
    }

    fun count(): Int {
        db.connection.createStatement().use { stmt ->
            val rs = stmt.executeQuery("SELECT COUNT(*) FROM extensions")
            rs.next()
            return rs.getInt(1)
        }
    }

    private fun mapExtension(rs: java.sql.ResultSet): Extension {
        val requiresStr = rs.getString("requires_extension")
        val requires = if (requiresStr.isNullOrBlank()) emptyList()
        else requiresStr.split(",").map { it.trim() }.filter { it.isNotEmpty() }

        return Extension(
            name = rs.getString("name"),
            directory = rs.getString("directory"),
            coreModule = rs.getInt("core_module") == 1,
            webModule = rs.getInt("web_module") == 1,
            requiresExtension = requires,
            loadOrder = rs.getInt("load_order"),
            version = rs.getString("version"),
            classprefix = rs.getString("classprefix"),
            isPlatform = rs.getInt("is_platform") == 1
        )
    }
}
