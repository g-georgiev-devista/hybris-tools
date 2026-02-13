package com.hybristools.index.api.routes

import com.hybristools.index.db.Database
import com.hybristools.index.store.BeanStore
import com.hybristools.index.store.ExtensionStore
import com.hybristools.index.store.FileContentStore
import com.hybristools.index.store.TypeStore
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.statusRoutes(db: Database) {
    val typeStore = TypeStore(db)
    val beanStore = BeanStore(db)
    val extensionStore = ExtensionStore(db)
    val fileContentStore = FileContentStore(db)

    route("/api/status") {
        get {
            val lastBuildTime = try {
                db.connection.prepareStatement(
                    "SELECT value FROM index_meta WHERE key = 'last_build_time'"
                ).use { stmt ->
                    val rs = stmt.executeQuery()
                    if (rs.next()) rs.getString("value") else null
                }
            } catch (_: Exception) {
                null
            }

            val dbPath = try {
                db.connection.prepareStatement(
                    "SELECT value FROM index_meta WHERE key = 'db_path'"
                ).use { stmt ->
                    val rs = stmt.executeQuery()
                    if (rs.next()) rs.getString("value") else null
                }
            } catch (_: Exception) {
                null
            }

            call.respond(mapOf(
                "status" to "ok",
                "extensions" to extensionStore.count(),
                "item_types" to typeStore.countItemTypes(),
                "enum_types" to typeStore.countEnumTypes(),
                "spring_beans" to beanStore.countBeans(),
                "bean_definitions" to beanStore.countBeanDefinitions(),
                "source_files" to fileContentStore.count(),
                "last_build_time" to lastBuildTime,
                "db_path" to dbPath
            ))
        }
    }
}
