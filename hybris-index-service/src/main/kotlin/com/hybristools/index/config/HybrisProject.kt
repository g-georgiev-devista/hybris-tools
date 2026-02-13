package com.hybristools.index.config

import java.nio.file.Path

data class HybrisProject(
    val platformDir: Path,         // bin/platform
    val configDir: Path,           // config/
    val customDir: Path?,          // bin/custom/ (optional)
    val modulesDir: Path?,         // bin/modules/ (optional)
    val localExtensionsFile: Path, // config/localextensions.xml
    val indexDbPath: Path           // .hybris-index/index.db
) {
    val binDir: Path get() = platformDir.parent
    val rootDir: Path get() = binDir.parent

    companion object {
        fun from(platformDir: Path): HybrisProject {
            val binDir = platformDir.parent
            val rootDir = binDir.parent
            val configDir = rootDir.resolve("config")
            return HybrisProject(
                platformDir = platformDir,
                configDir = configDir,
                customDir = binDir.resolve("custom").takeIf { java.nio.file.Files.isDirectory(it) },
                modulesDir = binDir.resolve("modules").takeIf { java.nio.file.Files.isDirectory(it) },
                localExtensionsFile = configDir.resolve("localextensions.xml"),
                indexDbPath = rootDir.resolve(".hybris-index").resolve("index.db")
            )
        }
    }
}
