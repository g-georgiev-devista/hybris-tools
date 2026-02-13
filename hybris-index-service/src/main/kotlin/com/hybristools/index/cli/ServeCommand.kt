package com.hybristools.index.cli

import com.hybristools.index.api.Server
import com.hybristools.index.config.ProjectDetector
import com.hybristools.index.db.Database
import com.hybristools.index.indexer.ChangeType
import com.hybristools.index.indexer.FileWatcher
import com.hybristools.index.indexer.IndexOrchestrator
import picocli.CommandLine.Command
import picocli.CommandLine.Option
import java.nio.file.Files

@Command(
    name = "serve",
    mixinStandardHelpOptions = true,
    description = ["Start the REST API server"]
)
class ServeCommand : Runnable {

    @Option(names = ["--project", "-p"], description = ["Path to Hybris project root"])
    var projectPath: String? = null

    @Option(names = ["--port"], description = ["Server port"], defaultValue = "8088")
    var port: Int = 8088

    @Option(names = ["--watch", "-w"], description = ["Watch for file changes and re-index automatically"])
    var watch: Boolean = false

    override fun run() {
        val project = ProjectDetector.detect(projectPath)
        if (project == null) {
            println("ERROR: Could not detect Hybris project. Use --project flag.")
            return
        }

        if (!Files.exists(project.indexDbPath)) {
            println("Index not built yet, building automatically...")
            val orchestrator = IndexOrchestrator(project)
            val result = orchestrator.build()
            println("Index build complete in ${result.durationMs}ms: ${result.extensionCount} extensions, ${result.itemTypeCount} item types, ${result.springBeanCount} beans, ${result.sourceFileCount} source files")
        }

        val db = Database.open(project.indexDbPath)
        Runtime.getRuntime().addShutdownHook(Thread { db.close() })

        if (watch) {
            val orchestrator = IndexOrchestrator(project)
            val watcher = FileWatcher(project)
            Runtime.getRuntime().addShutdownHook(Thread { watcher.stop() })

            watcher.watch { changeType ->
                println("Changes detected ($changeType), rebuilding index...")
                when (changeType) {
                    ChangeType.METADATA -> orchestrator.rebuildMetadata(db)
                    ChangeType.SOURCE -> orchestrator.rebuildFileContent(db)
                    ChangeType.EXTENSION_LIST -> orchestrator.rebuildAll(db)
                }
                println("Rebuild complete.")
            }
            println("Watching for file changes...")
        }

        println("Starting server on port $port for project at ${project.rootDir}")
        Server.start(db, port)
    }
}
