package com.hybristools.index.indexer

import com.hybristools.index.db.Database
import com.hybristools.index.model.BeanAlias
import com.hybristools.index.model.Extension
import com.hybristools.index.parser.BeansXmlParser
import com.hybristools.index.parser.SpringXmlParser
import com.hybristools.index.store.BeanStore
import mu.KotlinLogging
import java.nio.file.Files
import java.nio.file.Paths

private val logger = KotlinLogging.logger {}

class BeanSystemIndexer(private val db: Database) {

    fun index(extensions: List<Extension>) {
        val beanStore = BeanStore(db)
        logger.info { "Indexing bean system for ${extensions.size} extensions" }

        for (ext in extensions) {
            val dir = Paths.get(ext.directory)
            val resourcesDir = dir.resolve("resources")

            // Spring XML files
            val springFiles = listOf(
                resourcesDir.resolve("${ext.name}-spring.xml"),
                resourcesDir.resolve("${ext.name}-web-spring.xml")
            )

            for (springFile in springFiles) {
                if (!Files.isRegularFile(springFile)) continue

                logger.info { "Parsing Spring XML: $springFile" }
                val result = SpringXmlParser.parse(springFile, ext.name)

                if (result.beans.isNotEmpty()) {
                    beanStore.insertBeans(result.beans)
                    for (bean in result.beans) {
                        if (bean.properties.isNotEmpty()) {
                            beanStore.insertProperties(bean.properties)
                        }
                    }
                }
                if (result.aliases.isNotEmpty()) {
                    // Set loadOrder from the extension's loadOrder
                    val aliasesWithOrder = result.aliases.map { alias ->
                        alias.copy(loadOrder = ext.loadOrder)
                    }
                    beanStore.insertAliases(aliasesWithOrder)
                }
            }

            // Beans XML (DTOs, events, enums)
            val beansFile = resourcesDir.resolve("${ext.name}-beans.xml")
            if (Files.isRegularFile(beansFile)) {
                logger.info { "Parsing beans XML: $beansFile" }
                val definitions = BeansXmlParser.parse(beansFile, ext.name)

                if (definitions.isNotEmpty()) {
                    // Insert definitions one by one to get IDs for properties
                    for (def in definitions) {
                        val defId = beanStore.insertBeanDefinition(def)
                        if (def.properties.isNotEmpty()) {
                            val propsWithId = def.properties.map { it.copy(beanDefinitionId = defId) }
                            beanStore.insertBeanDefinitionProperties(propsWithId)
                        }
                    }
                }
            }
        }

        logger.info { "Bean system indexing complete" }
    }
}
