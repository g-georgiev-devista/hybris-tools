package com.hybristools.index.cli

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.SerializationFeature
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import com.hybristools.index.config.ProjectDetector
import com.hybristools.index.db.Database
import com.hybristools.index.store.BeanStore
import com.hybristools.index.store.ExtensionStore
import com.hybristools.index.store.SearchStore
import com.hybristools.index.store.TypeStore
import picocli.CommandLine.Command
import picocli.CommandLine.Option
import picocli.CommandLine.Parameters
import java.nio.file.Files

@Command(
    name = "query",
    mixinStandardHelpOptions = true,
    description = ["Query the index"]
)
class QueryCommand : Runnable {

    @Parameters(index = "0", description = ["Query type: type, bean, extension, search"])
    lateinit var queryType: String

    @Parameters(index = "1", description = ["Search term"])
    lateinit var term: String

    @Option(names = ["--project", "-p"], description = ["Path to Hybris project root"])
    var projectPath: String? = null

    private val mapper = ObjectMapper()
        .registerKotlinModule()
        .enable(SerializationFeature.INDENT_OUTPUT)

    override fun run() {
        val project = ProjectDetector.detect(projectPath)
        if (project == null) {
            println("ERROR: Could not detect Hybris project. Use --project flag.")
            return
        }

        if (!Files.exists(project.indexDbPath)) {
            println("ERROR: Index not built yet. Run 'hybris-index build' first.")
            return
        }

        Database.open(project.indexDbPath).use { db ->
            when (queryType.lowercase()) {
                "type" -> queryType(db)
                "bean" -> queryBean(db)
                "extension" -> queryExtension(db)
                "search" -> querySearch(db)
                else -> println("Unknown query type: $queryType. Use: type, bean, extension, search")
            }
        }
    }

    private fun queryType(db: Database) {
        val typeStore = TypeStore(db)
        val itemType = typeStore.findItemTypeByCode(term)
        if (itemType == null) {
            // Try enum
            val enumType = typeStore.findEnumByCode(term)
            if (enumType != null) {
                val values = typeStore.findEnumValues(term)
                val result = mapOf(
                    "enum" to enumType,
                    "values" to values
                )
                println(mapper.writeValueAsString(result))
            } else {
                println("Type not found: $term")
            }
            return
        }

        val attributes = typeStore.findAttributesByType(term)
        val hierarchy = typeStore.findTypeHierarchy(term)
        val subtypes = typeStore.findSubtypes(term)
        val relations = typeStore.findRelationsByType(term)

        val result = mapOf(
            "itemType" to itemType,
            "attributes" to attributes,
            "hierarchy" to hierarchy.map { it.code },
            "subtypes" to subtypes.map { it.code },
            "relations" to relations
        )
        println(mapper.writeValueAsString(result))
    }

    private fun queryBean(db: Database) {
        val beanStore = BeanStore(db)
        val bean = beanStore.resolveBean(term)
        if (bean == null) {
            println("Bean not found: $term")
            return
        }

        val aliasChain = beanStore.findAliasChain(term)
        val properties = beanStore.findPropertiesByBean(bean.id)

        val result = mapOf(
            "bean" to bean,
            "aliasChain" to aliasChain,
            "properties" to properties
        )
        println(mapper.writeValueAsString(result))
    }

    private fun queryExtension(db: Database) {
        val extensionStore = ExtensionStore(db)
        val ext = extensionStore.findByName(term)
        if (ext == null) {
            println("Extension not found: $term")
            return
        }

        val dependencies = extensionStore.findDependencies(term)
        val dependents = extensionStore.findDependents(term)

        val result = mapOf(
            "extension" to ext,
            "dependencies" to dependencies,
            "dependents" to dependents
        )
        println(mapper.writeValueAsString(result))
    }

    private fun querySearch(db: Database) {
        val searchStore = SearchStore(db)
        val results = searchStore.search(term)
        println(mapper.writeValueAsString(results))
    }
}
