package com.hybristools.index.indexer

import com.hybristools.index.config.HybrisProject
import com.hybristools.index.db.Database
import com.hybristools.index.store.BeanStore
import com.hybristools.index.store.ExtensionStore
import com.hybristools.index.store.FileContentStore
import com.hybristools.index.store.TypeStore
import mu.KotlinLogging
import java.time.Instant

private val logger = KotlinLogging.logger {}

data class IndexResult(
    val extensionCount: Int,
    val itemTypeCount: Int,
    val enumTypeCount: Int,
    val springBeanCount: Int,
    val beanDefinitionCount: Int,
    val sourceFileCount: Int,
    val durationMs: Long
)

class IndexOrchestrator(private val project: HybrisProject) {

    fun build(): IndexResult {
        val startTime = System.currentTimeMillis()
        logger.info { "Starting index build for project at ${project.rootDir}" }

        Database.open(project.indexDbPath).use { db ->
            rebuildAll(db)

            val extensionStore = ExtensionStore(db)
            val typeStore = TypeStore(db)
            val beanStore = BeanStore(db)
            val fileContentStore = FileContentStore(db)

            val extensionCount = extensionStore.count()
            val itemTypeCount = typeStore.countItemTypes()
            val enumTypeCount = typeStore.countEnumTypes()
            val springBeanCount = beanStore.countBeans()
            val beanDefinitionCount = beanStore.countBeanDefinitions()
            val sourceFileCount = fileContentStore.count()
            val durationMs = System.currentTimeMillis() - startTime

            storeMeta(db, "last_build_time", Instant.now().toString())
            storeMeta(db, "extension_count", extensionCount.toString())
            storeMeta(db, "item_type_count", itemTypeCount.toString())
            storeMeta(db, "enum_type_count", enumTypeCount.toString())
            storeMeta(db, "spring_bean_count", springBeanCount.toString())
            storeMeta(db, "bean_definition_count", beanDefinitionCount.toString())
            storeMeta(db, "source_file_count", sourceFileCount.toString())
            storeMeta(db, "build_duration_ms", durationMs.toString())

            logger.info { "Index build complete in ${durationMs}ms" }

            return IndexResult(
                extensionCount = extensionCount,
                itemTypeCount = itemTypeCount,
                enumTypeCount = enumTypeCount,
                springBeanCount = springBeanCount,
                beanDefinitionCount = beanDefinitionCount,
                sourceFileCount = sourceFileCount,
                durationMs = durationMs
            )
        }
    }

    fun rebuildAll(db: Database) {
        logger.info { "Full rebuild for project at ${project.rootDir}" }

        val beanStore = BeanStore(db)
        val typeStore = TypeStore(db)
        val extensionStore = ExtensionStore(db)

        beanStore.deleteAll()
        typeStore.deleteAll()
        extensionStore.deleteAll()

        val discovery = ExtensionDiscovery(project)
        val extensions = discovery.discover()

        logger.info { "Storing ${extensions.size} extensions" }
        extensionStore.insertAll(extensions)

        logger.info { "Indexing type system" }
        val typeIndexer = TypeSystemIndexer(db)
        typeIndexer.index(extensions)

        logger.info { "Indexing bean system" }
        val beanIndexer = BeanSystemIndexer(db)
        beanIndexer.index(extensions)

        logger.info { "Indexing file content" }
        val fileContentIndexer = FileContentIndexer(db)
        fileContentIndexer.index(extensions)

        storeMeta(db, "last_build_time", Instant.now().toString())
        logger.info { "Full rebuild complete" }
    }

    fun rebuildMetadata(db: Database) {
        val startTime = System.currentTimeMillis()
        logger.info { "Rebuilding metadata (types + beans) for project at ${project.rootDir}" }

        val beanStore = BeanStore(db)
        val typeStore = TypeStore(db)
        val extensionStore = ExtensionStore(db)

        // Clear metadata tables but leave source_files intact
        beanStore.deleteAll()
        typeStore.deleteAll()
        extensionStore.deleteAll()

        val discovery = ExtensionDiscovery(project)
        val extensions = discovery.discover()

        extensionStore.insertAll(extensions)

        logger.info { "Indexing type system" }
        val typeIndexer = TypeSystemIndexer(db)
        typeIndexer.index(extensions)

        logger.info { "Indexing bean system" }
        val beanIndexer = BeanSystemIndexer(db)
        beanIndexer.index(extensions)

        val durationMs = System.currentTimeMillis() - startTime
        storeMeta(db, "last_build_time", Instant.now().toString())
        storeMeta(db, "build_duration_ms", durationMs.toString())
        logger.info { "Metadata rebuild complete in ${durationMs}ms" }
    }

    fun rebuildFileContent(db: Database) {
        val startTime = System.currentTimeMillis()
        logger.info { "Rebuilding file content for project at ${project.rootDir}" }

        val extensionStore = ExtensionStore(db)
        val extensions = extensionStore.findAll()

        if (extensions.isEmpty()) {
            logger.warn { "No extensions found in database, running full extension discovery" }
            val discovery = ExtensionDiscovery(project)
            val discovered = discovery.discover()
            extensionStore.insertAll(discovered)
            val fileContentIndexer = FileContentIndexer(db)
            fileContentIndexer.index(discovered)
        } else {
            val fileContentIndexer = FileContentIndexer(db)
            fileContentIndexer.index(extensions)
        }

        val durationMs = System.currentTimeMillis() - startTime
        storeMeta(db, "last_build_time", Instant.now().toString())
        storeMeta(db, "build_duration_ms", durationMs.toString())
        logger.info { "File content rebuild complete in ${durationMs}ms" }
    }

    private fun storeMeta(db: Database, key: String, value: String) {
        db.connection.prepareStatement(
            "INSERT OR REPLACE INTO index_meta (key, value) VALUES (?, ?)"
        ).use { stmt ->
            stmt.setString(1, key)
            stmt.setString(2, value)
            stmt.executeUpdate()
        }
    }
}
