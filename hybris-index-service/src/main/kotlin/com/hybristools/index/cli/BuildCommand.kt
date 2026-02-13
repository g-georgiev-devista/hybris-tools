package com.hybristools.index.cli

import com.hybristools.index.config.ProjectDetector
import com.hybristools.index.indexer.FileWatcher
import com.hybristools.index.indexer.IndexOrchestrator
import picocli.CommandLine.Command
import picocli.CommandLine.Option

@Command(
    name = "build",
    mixinStandardHelpOptions = true,
    description = ["Build the index from a Hybris project"]
)
class BuildCommand : Runnable {

    @Option(names = ["--project", "-p"], description = ["Path to Hybris project root"])
    var projectPath: String? = null

    @Option(names = ["--watch", "-w"], description = ["Watch for changes and re-index"])
    var watch: Boolean = false

    override fun run() {
        val project = ProjectDetector.detect(projectPath)
        if (project == null) {
            println("ERROR: Could not detect Hybris project. Use --project flag.")
            return
        }

        println("Building index for project at ${project.rootDir}")

        val orchestrator = IndexOrchestrator(project)
        val result = orchestrator.build()

        println()
        println("Index build complete in ${result.durationMs}ms:")
        println("  Extensions:        ${result.extensionCount}")
        println("  Item Types:        ${result.itemTypeCount}")
        println("  Enum Types:        ${result.enumTypeCount}")
        println("  Spring Beans:      ${result.springBeanCount}")
        println("  Bean Definitions:  ${result.beanDefinitionCount}")
        println("  Source Files:      ${result.sourceFileCount}")

        if (watch) {
            println()
            println("Watching for changes... (press Ctrl+C to stop)")
            val watcher = FileWatcher(project)
            Runtime.getRuntime().addShutdownHook(Thread { watcher.stop() })
            watcher.watch { changeType ->
                println()
                println("Changes detected ($changeType), rebuilding index...")
                val rebuildResult = orchestrator.build()
                println("Rebuild complete in ${rebuildResult.durationMs}ms")
            }
            // Block the main thread
            Thread.currentThread().join()
        }
    }
}
