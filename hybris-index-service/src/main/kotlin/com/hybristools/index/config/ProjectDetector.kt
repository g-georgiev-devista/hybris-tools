package com.hybristools.index.config

import mu.KotlinLogging
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

private val logger = KotlinLogging.logger {}

object ProjectDetector {

    fun detect(explicitPath: String? = null): HybrisProject? {
        // 1. Explicit path
        if (explicitPath != null) {
            val path = Paths.get(explicitPath).toAbsolutePath()
            return resolveFromPath(path)?.also {
                logger.info { "Detected Hybris project from explicit path: ${it.rootDir}" }
            }
        }

        // 2. HYBRIS_BIN_DIR env var
        val envBinDir = System.getenv("HYBRIS_BIN_DIR")
        if (envBinDir != null) {
            val binPath = Paths.get(envBinDir)
            val platformDir = binPath.resolve("platform")
            if (Files.isDirectory(platformDir)) {
                return HybrisProject.from(platformDir).also {
                    logger.info { "Detected Hybris project from HYBRIS_BIN_DIR: ${it.rootDir}" }
                }
            }
        }

        // 3. Walk parent dirs for bin/platform/
        //    Also check common subdirectory layouts (e.g. hybris/bin/platform)
        val cwd = Paths.get("").toAbsolutePath()
        var dir: Path? = cwd
        while (dir != null) {
            for (candidate in listOf(dir.resolve("bin/platform"), dir.resolve("hybris/bin/platform"))) {
                if (Files.isDirectory(candidate) && Files.isRegularFile(candidate.resolve("build.number"))) {
                    return HybrisProject.from(candidate).also {
                        logger.info { "Detected Hybris project by walking parents: ${it.rootDir}" }
                    }
                }
            }
            dir = dir.parent
        }

        // 4. Walk parents for config/localextensions.xml
        dir = cwd
        while (dir != null) {
            val localExt = dir.resolve("config/localextensions.xml")
            if (Files.isRegularFile(localExt)) {
                val binDir = dir.resolve("bin")
                val platformDir = binDir.resolve("platform")
                if (Files.isDirectory(platformDir)) {
                    return HybrisProject.from(platformDir).also {
                        logger.info { "Detected Hybris project from localextensions.xml: ${it.rootDir}" }
                    }
                }
            }
            dir = dir.parent
        }

        logger.warn { "Could not detect Hybris project" }
        return null
    }

    private fun resolveFromPath(path: Path): HybrisProject? {
        // Path might be root, bin dir, or platform dir
        val candidates = listOf(
            path.resolve("bin/platform"),
            path.resolve("platform"),
            path
        )
        for (candidate in candidates) {
            if (Files.isDirectory(candidate) && Files.isRegularFile(candidate.resolve("build.number"))) {
                return HybrisProject.from(candidate)
            }
        }
        // Maybe it's a config dir or has localextensions.xml
        val localExt = path.resolve("config/localextensions.xml")
        if (Files.isRegularFile(localExt)) {
            val platformDir = path.resolve("bin/platform")
            if (Files.isDirectory(platformDir)) {
                return HybrisProject.from(platformDir)
            }
        }
        return null
    }
}
