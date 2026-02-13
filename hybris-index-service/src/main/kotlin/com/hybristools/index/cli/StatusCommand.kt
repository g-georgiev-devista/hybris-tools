package com.hybristools.index.cli

import com.hybristools.index.config.ProjectDetector
import com.hybristools.index.db.Database
import picocli.CommandLine.Command
import picocli.CommandLine.Option
import java.nio.file.Files

@Command(
    name = "status",
    description = ["Show index status and statistics"]
)
class StatusCommand : Runnable {

    @Option(names = ["--project", "-p"], description = ["Path to Hybris project root"])
    var projectPath: String? = null

    override fun run() {
        val project = ProjectDetector.detect(projectPath)
        if (project == null) {
            println("ERROR: Could not detect Hybris project. Use --project flag.")
            return
        }

        println("Hybris Project: ${project.rootDir}")
        println("Platform Dir:   ${project.platformDir}")
        println("Config Dir:     ${project.configDir}")
        println("Index DB:       ${project.indexDbPath}")

        if (!Files.exists(project.indexDbPath)) {
            println("\nIndex not built yet. Run 'hybris-index build' first.")
            return
        }

        Database.open(project.indexDbPath).use { db ->
            println("\nIndex Statistics:")
            val tables = listOf(
                "extensions", "item_types", "type_attributes", "enum_types",
                "enum_values", "relations", "collection_types", "map_types",
                "atomic_types", "spring_beans", "spring_bean_aliases",
                "spring_bean_properties", "bean_definitions"
            )
            for (table in tables) {
                val count = db.connection.prepareStatement("SELECT COUNT(*) FROM $table").use { stmt ->
                    val rs = stmt.executeQuery()
                    if (rs.next()) rs.getInt(1) else 0
                }
                println("  %-30s %,d".format(table, count))
            }

            // Last build time
            db.connection.prepareStatement("SELECT value FROM index_meta WHERE key = 'last_build_time'").use { stmt ->
                val rs = stmt.executeQuery()
                if (rs.next()) {
                    println("\nLast built: ${rs.getString("value")}")
                }
            }
        }
    }
}
