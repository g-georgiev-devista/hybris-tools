package com.hybristools.index.api.routes

import com.hybristools.index.db.Database
import com.hybristools.index.store.ExtensionStore
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.extensionRoutes(db: Database) {
    val store = ExtensionStore(db)

    route("/api/extensions") {
        get {
            val extensions = store.findAll()
            call.respond(mapOf(
                "total" to extensions.size,
                "items" to extensions
            ))
        }

        get("/{name}") {
            val name = call.parameters["name"]!!
            val ext = store.findByName(name)
            if (ext != null) {
                call.respond(ext)
            } else {
                call.respond(HttpStatusCode.NotFound, mapOf("error" to "Extension '$name' not found"))
            }
        }

        get("/{name}/dependencies") {
            val name = call.parameters["name"]!!
            val ext = store.findByName(name)
            if (ext == null) {
                call.respond(HttpStatusCode.NotFound, mapOf("error" to "Extension '$name' not found"))
                return@get
            }
            val deps = store.findDependencies(name)
            call.respond(mapOf(
                "extension" to name,
                "dependencies" to deps
            ))
        }

        get("/{name}/dependents") {
            val name = call.parameters["name"]!!
            val ext = store.findByName(name)
            if (ext == null) {
                call.respond(HttpStatusCode.NotFound, mapOf("error" to "Extension '$name' not found"))
                return@get
            }
            val dependents = store.findDependents(name)
            call.respond(mapOf(
                "extension" to name,
                "dependents" to dependents
            ))
        }
    }
}
