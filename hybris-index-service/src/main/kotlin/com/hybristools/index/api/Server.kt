package com.hybristools.index.api

import com.fasterxml.jackson.databind.PropertyNamingStrategies
import com.fasterxml.jackson.databind.SerializationFeature
import com.hybristools.index.api.routes.*
import com.hybristools.index.db.Database
import io.ktor.http.*
import io.ktor.serialization.jackson.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.routing.*

object Server {
    fun start(db: Database, port: Int) {
        embeddedServer(Netty, port = port) {
            install(ContentNegotiation) {
                jackson {
                    enable(SerializationFeature.INDENT_OUTPUT)
                    propertyNamingStrategy = PropertyNamingStrategies.SNAKE_CASE
                }
            }
            install(CORS) {
                anyHost()
                allowHeader(HttpHeaders.ContentType)
                allowMethod(HttpMethod.Get)
            }
            routing {
                typeRoutes(db)
                beanRoutes(db)
                extensionRoutes(db)
                searchRoutes(db)
                findRoutes(db)
                fileRoutes(db)
                statusRoutes(db)
            }
        }.start(wait = true)
    }
}
