package com.hybristools.index.api.routes

import com.hybristools.index.db.Database
import com.hybristools.index.store.SearchStore
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.searchRoutes(db: Database) {
    val store = SearchStore(db)

    route("/api/search") {
        get {
            val query = call.request.queryParameters["q"]
            if (query.isNullOrBlank()) {
                call.respond(HttpStatusCode.BadRequest, mapOf("error" to "Query parameter 'q' is required"))
                return@get
            }
            val limit = call.request.queryParameters["limit"]?.toIntOrNull() ?: 50
            val results = store.search(query, limit)
            call.respond(mapOf(
                "query" to query,
                "total" to results.size,
                "results" to results
            ))
        }
    }
}
