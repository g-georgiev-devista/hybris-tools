package com.hybristools.index.indexer

import com.hybristools.index.config.HybrisProject
import com.hybristools.index.model.Extension
import com.hybristools.index.parser.ExtensionInfoParser
import com.hybristools.index.parser.LocalExtensionsParser
import mu.KotlinLogging
import java.nio.file.Files
import java.nio.file.Path

private val logger = KotlinLogging.logger {}

class ExtensionDiscovery(private val project: HybrisProject) {

    fun discover(): List<Extension> {
        logger.info { "Discovering extensions for project at ${project.rootDir}" }

        val extensionNames = LocalExtensionsParser.parse(project.localExtensionsFile)
        logger.info { "Found ${extensionNames.size} extensions in localextensions.xml" }

        val extensions = mutableListOf<Extension>()

        // Discover the platform extension itself
        val platformExtInfoFile = project.platformDir.resolve("extensioninfo.xml")
        if (Files.isRegularFile(platformExtInfoFile)) {
            val platformExt = ExtensionInfoParser.parse(platformExtInfoFile).copy(isPlatform = true)
            extensions.add(platformExt)
        } else {
            // Synthesize a platform extension entry
            extensions.add(
                Extension(
                    name = "platform",
                    directory = project.platformDir.toAbsolutePath().toString(),
                    isPlatform = true
                )
            )
        }

        // Resolve each extension name to a directory and parse extensioninfo.xml
        for (name in extensionNames) {
            val dir = resolveExtensionDir(name)
            if (dir == null) {
                logger.warn { "Could not resolve directory for extension: $name" }
                continue
            }
            val extInfoFile = dir.resolve("extensioninfo.xml")
            if (!Files.isRegularFile(extInfoFile)) {
                logger.warn { "extensioninfo.xml not found in $dir for extension: $name" }
                continue
            }
            val ext = ExtensionInfoParser.parse(extInfoFile)
            extensions.add(ext)
        }

        logger.info { "Resolved ${extensions.size} extensions, performing topological sort" }
        return topologicalSort(extensions)
    }

    private fun resolveExtensionDir(name: String): Path? {
        // Check bin/custom/<name>/
        val customDir = project.binDir.resolve("custom").resolve(name)
        if (Files.isDirectory(customDir)) return customDir

        // Check bin/modules/*/<name>/
        val modulesDir = project.binDir.resolve("modules")
        if (Files.isDirectory(modulesDir)) {
            try {
                Files.list(modulesDir).use { stream ->
                    for (moduleGroup in stream) {
                        if (Files.isDirectory(moduleGroup)) {
                            val candidate = moduleGroup.resolve(name)
                            if (Files.isDirectory(candidate)) return candidate
                        }
                    }
                }
            } catch (e: Exception) {
                logger.debug { "Error scanning modules dir: ${e.message}" }
            }
        }

        // Check bin/platform/ext/<name>/
        val platformExtDir = project.binDir.resolve("platform").resolve("ext").resolve(name)
        if (Files.isDirectory(platformExtDir)) return platformExtDir

        // Check platform/ext/<name>/ (platformDir directly)
        val platformExtDir2 = project.platformDir.resolve("ext").resolve(name)
        if (Files.isDirectory(platformExtDir2)) return platformExtDir2

        return null
    }

    /**
     * Topological sort using Kahn's algorithm.
     * Extensions with no dependencies come first. Assigns load_order incrementally.
     */
    private fun topologicalSort(extensions: List<Extension>): List<Extension> {
        val extByName = extensions.associateBy { it.name }
        val knownNames = extByName.keys

        // Build adjacency: for each extension, its dependencies (filtered to known extensions)
        val inDegree = mutableMapOf<String, Int>()
        val dependents = mutableMapOf<String, MutableList<String>>()

        for (ext in extensions) {
            inDegree.putIfAbsent(ext.name, 0)
            dependents.putIfAbsent(ext.name, mutableListOf())
        }

        for (ext in extensions) {
            for (dep in ext.requiresExtension) {
                if (dep in knownNames) {
                    inDegree[ext.name] = (inDegree[ext.name] ?: 0) + 1
                    dependents.getOrPut(dep) { mutableListOf() }.add(ext.name)
                }
            }
        }

        // Kahn's algorithm
        val queue = ArrayDeque<String>()
        for ((name, degree) in inDegree) {
            if (degree == 0) queue.add(name)
        }

        val sorted = mutableListOf<Extension>()
        var loadOrder = 0

        while (queue.isNotEmpty()) {
            val name = queue.removeFirst()
            val ext = extByName[name] ?: continue
            sorted.add(ext.copy(loadOrder = loadOrder))
            loadOrder++

            for (dependent in dependents[name] ?: emptyList()) {
                inDegree[dependent] = (inDegree[dependent] ?: 1) - 1
                if (inDegree[dependent] == 0) {
                    queue.add(dependent)
                }
            }
        }

        // If some extensions couldn't be sorted (cyclic deps), append them at the end
        if (sorted.size < extensions.size) {
            val sortedNames = sorted.map { it.name }.toSet()
            for (ext in extensions) {
                if (ext.name !in sortedNames) {
                    logger.warn { "Extension ${ext.name} has unresolved dependencies, appending at end" }
                    sorted.add(ext.copy(loadOrder = loadOrder))
                    loadOrder++
                }
            }
        }

        logger.info { "Topological sort complete: ${sorted.size} extensions" }
        return sorted
    }
}
