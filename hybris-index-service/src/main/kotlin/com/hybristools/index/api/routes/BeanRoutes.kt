package com.hybristools.index.api.routes

import com.hybristools.index.db.Database
import com.hybristools.index.store.BeanStore
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.beanRoutes(db: Database) {
    val store = BeanStore(db)

    route("/api/beans") {
        get {
            val page = call.request.queryParameters["page"]?.toIntOrNull() ?: 1
            val size = call.request.queryParameters["size"]?.toIntOrNull() ?: 50
            val allBeans = store.findAllBeans()
            val offset = (page - 1) * size
            val pageItems = allBeans.drop(offset).take(size)
            call.respond(mapOf(
                "page" to page,
                "size" to size,
                "total" to allBeans.size,
                "items" to pageItems
            ))
        }

        get("/{id}") {
            val id = call.parameters["id"]!!
            val bean = store.resolveBean(id)
            if (bean != null) {
                call.respond(bean)
            } else {
                call.respond(HttpStatusCode.NotFound, mapOf("error" to "Bean '$id' not found"))
            }
        }

        get("/{id}/properties") {
            val id = call.parameters["id"]!!
            val bean = store.resolveBean(id)
            if (bean == null) {
                call.respond(HttpStatusCode.NotFound, mapOf("error" to "Bean '$id' not found"))
                return@get
            }
            val properties = store.findPropertiesByBean(bean.id)
            call.respond(mapOf(
                "bean_id" to bean.id,
                "properties" to properties
            ))
        }

        get("/{id}/alias-chain") {
            val id = call.parameters["id"]!!
            val chain = store.findAliasChain(id)
            val resolvedBean = store.resolveBean(id)
            call.respond(mapOf(
                "original_id" to id,
                "chain" to chain,
                "resolved_bean" to resolvedBean
            ))
        }
    }

    route("/api/bean-definitions") {
        get {
            val typeFilter = call.request.queryParameters["type"]
            val page = call.request.queryParameters["page"]?.toIntOrNull() ?: 1
            val size = call.request.queryParameters["size"]?.toIntOrNull() ?: 50
            val allDefs = if (typeFilter != null) {
                store.findBeanDefinitionsByType(typeFilter)
            } else {
                store.findAllBeanDefinitions()
            }
            val offset = (page - 1) * size
            val pageItems = allDefs.drop(offset).take(size)
            call.respond(mapOf(
                "page" to page,
                "size" to size,
                "total" to allDefs.size,
                "items" to pageItems
            ))
        }

        get("/{className}") {
            val className = call.parameters["className"]!!
            val def = store.findBeanDefinitionByClass(className)
            if (def == null) {
                call.respond(HttpStatusCode.NotFound, mapOf("error" to "Bean definition '$className' not found"))
                return@get
            }
            val props = if (def.id != null) store.findBeanDefinitionProperties(def.id) else emptyList()
            call.respond(def.copy(properties = props))
        }
    }
}
