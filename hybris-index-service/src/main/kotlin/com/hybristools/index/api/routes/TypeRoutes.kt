package com.hybristools.index.api.routes

import com.hybristools.index.db.Database
import com.hybristools.index.store.TypeStore
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.typeRoutes(db: Database) {
    val store = TypeStore(db)

    route("/api/types") {
        get {
            val page = call.request.queryParameters["page"]?.toIntOrNull() ?: 1
            val size = call.request.queryParameters["size"]?.toIntOrNull() ?: 50
            val allTypes = store.findAllItemTypes()
            val offset = (page - 1) * size
            val pageItems = allTypes.drop(offset).take(size)
            call.respond(mapOf(
                "page" to page,
                "size" to size,
                "total" to allTypes.size,
                "items" to pageItems
            ))
        }

        get("/{code}") {
            val code = call.parameters["code"]!!
            val type = store.findItemTypeByCode(code)
            if (type != null) {
                call.respond(type)
            } else {
                call.respond(HttpStatusCode.NotFound, mapOf("error" to "Item type '$code' not found"))
            }
        }

        get("/{code}/attributes") {
            val code = call.parameters["code"]!!
            val type = store.findItemTypeByCode(code)
            if (type == null) {
                call.respond(HttpStatusCode.NotFound, mapOf("error" to "Item type '$code' not found"))
                return@get
            }
            val attrs = store.findAttributesByType(code)
            call.respond(mapOf(
                "type_code" to code,
                "attributes" to attrs
            ))
        }

        get("/{code}/all-attributes") {
            val code = call.parameters["code"]!!
            val type = store.findItemTypeByCode(code)
            if (type == null) {
                call.respond(HttpStatusCode.NotFound, mapOf("error" to "Item type '$code' not found"))
                return@get
            }
            val attrs = store.findAllAttributes(code)
            call.respond(mapOf(
                "type_code" to code,
                "attributes" to attrs
            ))
        }

        get("/{code}/hierarchy") {
            val code = call.parameters["code"]!!
            val type = store.findItemTypeByCode(code)
            if (type == null) {
                call.respond(HttpStatusCode.NotFound, mapOf("error" to "Item type '$code' not found"))
                return@get
            }
            val hierarchy = store.findTypeHierarchy(code)
            call.respond(mapOf(
                "type_code" to code,
                "hierarchy" to hierarchy
            ))
        }

        get("/{code}/subtypes") {
            val code = call.parameters["code"]!!
            val type = store.findItemTypeByCode(code)
            if (type == null) {
                call.respond(HttpStatusCode.NotFound, mapOf("error" to "Item type '$code' not found"))
                return@get
            }
            val subtypes = store.findSubtypes(code)
            call.respond(mapOf(
                "type_code" to code,
                "subtypes" to subtypes
            ))
        }

        get("/{code}/relations") {
            val code = call.parameters["code"]!!
            val type = store.findItemTypeByCode(code)
            if (type == null) {
                call.respond(HttpStatusCode.NotFound, mapOf("error" to "Item type '$code' not found"))
                return@get
            }
            val relations = store.findRelationsByType(code)
            call.respond(mapOf(
                "type_code" to code,
                "relations" to relations
            ))
        }
    }

    route("/api/enums") {
        get {
            val page = call.request.queryParameters["page"]?.toIntOrNull() ?: 1
            val size = call.request.queryParameters["size"]?.toIntOrNull() ?: 50
            val allEnums = store.findAllEnumTypes()
            val offset = (page - 1) * size
            val pageItems = allEnums.drop(offset).take(size)
            call.respond(mapOf(
                "page" to page,
                "size" to size,
                "total" to allEnums.size,
                "items" to pageItems
            ))
        }

        get("/{code}") {
            val code = call.parameters["code"]!!
            val enumType = store.findEnumByCode(code)
            if (enumType == null) {
                call.respond(HttpStatusCode.NotFound, mapOf("error" to "Enum type '$code' not found"))
                return@get
            }
            val values = store.findEnumValues(code)
            call.respond(enumType.copy(values = values))
        }
    }
}
