package com.hybristools.index.indexer

import com.hybristools.index.db.Database
import com.hybristools.index.model.Extension
import com.hybristools.index.parser.ItemsXmlParser
import com.hybristools.index.store.TypeStore
import mu.KotlinLogging
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

private val logger = KotlinLogging.logger {}

class TypeSystemIndexer(private val db: Database) {

    fun index(extensions: List<Extension>) {
        val typeStore = TypeStore(db)
        logger.info { "Indexing type system for ${extensions.size} extensions" }

        for (ext in extensions) {
            val dir = Paths.get(ext.directory)
            val itemsFile = dir.resolve("resources").resolve("${ext.name}-items.xml")

            if (!Files.isRegularFile(itemsFile)) {
                logger.debug { "No items XML found for extension ${ext.name} at $itemsFile" }
                continue
            }

            logger.info { "Parsing items XML for extension ${ext.name}" }
            val result = ItemsXmlParser.parse(itemsFile, ext.name)

            if (result.atomicTypes.isNotEmpty()) {
                typeStore.insertAtomicTypes(result.atomicTypes)
            }
            if (result.collectionTypes.isNotEmpty()) {
                typeStore.insertCollectionTypes(result.collectionTypes)
            }
            if (result.mapTypes.isNotEmpty()) {
                typeStore.insertMapTypes(result.mapTypes)
            }
            if (result.enumTypes.isNotEmpty()) {
                typeStore.insertEnumTypes(result.enumTypes)
                for (enumType in result.enumTypes) {
                    if (enumType.values.isNotEmpty()) {
                        typeStore.insertEnumValues(enumType.values)
                    }
                }
            }
            if (result.relations.isNotEmpty()) {
                typeStore.insertRelations(result.relations)
            }
            if (result.itemTypes.isNotEmpty()) {
                typeStore.insertItemTypes(result.itemTypes)
                for (itemType in result.itemTypes) {
                    if (itemType.attributes.isNotEmpty()) {
                        typeStore.insertAttributes(itemType.attributes)
                    }
                }
            }
        }

        logger.info { "Type system indexing complete" }
    }
}
