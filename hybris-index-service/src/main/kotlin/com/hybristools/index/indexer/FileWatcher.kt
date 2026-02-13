package com.hybristools.index.indexer

import com.hybristools.index.config.HybrisProject
import io.methvin.watcher.DirectoryWatcher
import mu.KotlinLogging
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

private val logger = KotlinLogging.logger {}

enum class ChangeType {
    METADATA,       // *-items.xml, *-spring.xml, *-beans.xml
    SOURCE,         // *.java, *.properties, *.impex, *.groovy
    EXTENSION_LIST  // localextensions.xml
}

class FileWatcher(private val project: HybrisProject) {

    private var watcher: DirectoryWatcher? = null
    private val scheduler = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "file-watcher-debounce").apply { isDaemon = true }
    }
    private val pendingTasks = ConcurrentHashMap<ChangeType, ScheduledFuture<*>>()

    fun watch(onChanged: (ChangeType) -> Unit) {
        val watchDirs = collectWatchDirs()
        if (watchDirs.isEmpty()) {
            logger.warn { "No directories to watch" }
            return
        }

        logger.info { "Watching ${watchDirs.size} directories for changes" }

        watcher = DirectoryWatcher.builder()
            .paths(watchDirs)
            .listener { event ->
                val path = event.path() ?: return@listener
                val changeType = classifyChange(path) ?: return@listener
                logger.info { "Detected $changeType change in $path" }
                debounce(changeType) { onChanged(changeType) }
            }
            .build()

        watcher?.watchAsync()
    }

    fun stop() {
        pendingTasks.values.forEach { it.cancel(false) }
        pendingTasks.clear()
        scheduler.shutdown()
        watcher?.close()
        logger.info { "File watcher stopped" }
    }

    private fun debounce(changeType: ChangeType, action: () -> Unit) {
        pendingTasks[changeType]?.cancel(false)
        pendingTasks[changeType] = scheduler.schedule({
            try {
                action()
            } catch (e: Exception) {
                logger.error(e) { "Error during re-index callback for $changeType" }
            }
        }, 2, TimeUnit.SECONDS)
    }

    private fun collectWatchDirs(): List<Path> {
        val dirs = mutableListOf<Path>()

        // Watch bin/custom/
        val customDir = project.binDir.resolve("custom")
        if (Files.isDirectory(customDir)) {
            dirs.add(customDir)
        }

        // Watch bin/modules/
        val modulesDir = project.binDir.resolve("modules")
        if (Files.isDirectory(modulesDir)) {
            dirs.add(modulesDir)
        }

        // Watch platform/ext/
        val platformExtDir = project.platformDir.resolve("ext")
        if (Files.isDirectory(platformExtDir)) {
            dirs.add(platformExtDir)
        }

        // Watch config dir for localextensions.xml
        if (Files.isDirectory(project.configDir)) {
            dirs.add(project.configDir)
        }

        return dirs
    }

    companion object {
        private val SKIP_DIRS = setOf(
            "classes", "gensrc", "testclasses", "eclipsebin",
            "node_modules", ".git", "build", "target"
        )

        private val SOURCE_EXTENSIONS = setOf("java", "properties", "impex", "groovy")

        internal fun classifyChange(path: Path): ChangeType? {
            // Check if path passes through a skip directory
            for (part in path) {
                if (part.toString() in SKIP_DIRS) return null
            }

            val name = path.fileName?.toString() ?: return null

            // Check for localextensions.xml
            if (name == "localextensions.xml") return ChangeType.EXTENSION_LIST

            // Check for metadata XML files
            if (name.endsWith(".xml")) {
                if (name.contains("-items.xml") ||
                    name.contains("-spring.xml") ||
                    name.contains("-beans.xml")
                ) {
                    return ChangeType.METADATA
                }
                // Other XML files are considered source files
                return ChangeType.SOURCE
            }

            // Check for source file extensions
            val ext = name.substringAfterLast('.', "").lowercase()
            if (ext in SOURCE_EXTENSIONS) return ChangeType.SOURCE

            return null
        }
    }
}
