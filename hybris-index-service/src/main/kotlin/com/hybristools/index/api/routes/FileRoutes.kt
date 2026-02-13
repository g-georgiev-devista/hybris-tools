package com.hybristools.index.api.routes

import com.hybristools.index.db.Database
import com.hybristools.index.store.FileContentStore
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.fileRoutes(db: Database) {
    val store = FileContentStore(db)

    route("/api/files") {
        get {
            val query = call.request.queryParameters["q"]
            if (query.isNullOrBlank()) {
                call.respond(HttpStatusCode.BadRequest, mapOf("error" to "Query parameter 'q' is required"))
                return@get
            }
            val regex = call.request.queryParameters["regex"]?.toBoolean() ?: false
            val limit = call.request.queryParameters["limit"]?.toIntOrNull() ?: 50

            val results = store.searchFiles(query, regex, limit)
            call.respond(mapOf(
                "query" to query,
                "total" to results.size,
                "results" to results
            ))
        }
    }
}
