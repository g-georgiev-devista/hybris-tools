package com.hybristools.index.indexer

import com.hybristools.index.db.Database
import com.hybristools.index.model.Extension
import com.hybristools.index.model.SourceFileRecord
import com.hybristools.index.store.FileContentStore
import mu.KotlinLogging
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

private val logger = KotlinLogging.logger {}

class FileContentIndexer(private val db: Database) {

    private val store = FileContentStore(db)

    fun index(extensions: List<Extension>): Int {
        logger.info { "Indexing file content for ${extensions.size} extensions" }
        store.deleteAll()

        var totalFiles = 0
        val batch = mutableListOf<SourceFileRecord>()

        for (ext in extensions) {
            val extDir = Paths.get(ext.directory)
            if (!Files.isDirectory(extDir)) continue

            val dirsToWalk = if (ext.isPlatform) {
                // Platform: walk src/ and resources/ at top level,
                // plus src/ and resources/ within each sub-extension under ext/
                val dirs = mutableListOf(extDir.resolve("src"), extDir.resolve("resources"))
                val extSubDir = extDir.resolve("ext")
                if (Files.isDirectory(extSubDir)) {
                    Files.list(extSubDir).use { stream ->
                        stream.filter { Files.isDirectory(it) }.forEach { subExt ->
                            dirs.add(subExt.resolve("src"))
                            dirs.add(subExt.resolve("resources"))
                        }
                    }
                }
                dirs
            } else {
                // Custom extensions: walk entire dir tree
                listOf(extDir)
            }

            for (dir in dirsToWalk) {
                if (!Files.isDirectory(dir)) continue

                Files.walkFileTree(dir, object : SimpleFileVisitor<Path>() {
                    override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                        val dirName = dir.fileName?.toString() ?: ""
                        if (dirName in SKIP_DIRS) return FileVisitResult.SKIP_SUBTREE
                        if (ext.isPlatform && dirName in PLATFORM_SKIP_DIRS) return FileVisitResult.SKIP_SUBTREE
                        return FileVisitResult.CONTINUE
                    }

                    override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                        val fileName = file.fileName?.toString() ?: return FileVisitResult.CONTINUE
                        val fileType = getFileType(fileName) ?: return FileVisitResult.CONTINUE
                        val fileSize = attrs.size()

                        // Max file size: 2MB, except .impex (no limit)
                        if (fileType != "impex" && fileSize > MAX_FILE_SIZE) return FileVisitResult.CONTINUE

                        // Skip binary files
                        if (isBinary(file)) return FileVisitResult.CONTINUE

                        val content = try {
                            Files.readString(file)
                        } catch (e: Exception) {
                            logger.debug { "Could not read file $file: ${e.message}" }
                            return FileVisitResult.CONTINUE
                        }

                        val relativePath = extDir.relativize(file).toString()
                        val record = SourceFileRecord(
                            filePath = file.toAbsolutePath().toString(),
                            relativePath = relativePath,
                            extensionName = ext.name,
                            fileType = fileType,
                            content = content,
                            lineCount = content.count { it == '\n' } + if (content.isNotEmpty() && !content.endsWith("\n")) 1 else 0,
                            sizeBytes = fileSize
                        )
                        batch.add(record)

                        if (batch.size >= BATCH_SIZE) {
                            store.insertBatch(batch)
                            totalFiles += batch.size
                            logger.info { "Indexed $totalFiles files so far..." }
                            batch.clear()
                        }

                        return FileVisitResult.CONTINUE
                    }

                    override fun visitFileFailed(file: Path, exc: IOException): FileVisitResult {
                        logger.debug { "Failed to visit file $file: ${exc.message}" }
                        return FileVisitResult.CONTINUE
                    }
                })
            }
        }

        // Flush remaining batch
        if (batch.isNotEmpty()) {
            store.insertBatch(batch)
            totalFiles += batch.size
        }

        logger.info { "File content indexing complete: $totalFiles files indexed" }
        return totalFiles
    }

    companion object {
        private const val BATCH_SIZE = 500
        private const val MAX_FILE_SIZE = 2L * 1024 * 1024 // 2MB

        private val ALLOWED_EXTENSIONS = setOf("java", "xml", "properties", "impex", "groovy")

        private val SKIP_DIRS = setOf(
            "classes", "gensrc", "testclasses", "eclipsebin",
            "node_modules", ".git", "build", "target"
        )

        private val PLATFORM_SKIP_DIRS = setOf(
            "testsrc", "testdata", "sampledata"
        )

        fun getFileType(fileName: String): String? {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return if (ext in ALLOWED_EXTENSIONS) ext else null
        }

        fun isBinary(file: Path): Boolean {
            return try {
                val bytes = ByteArray(8192)
                Files.newInputStream(file).use { input ->
                    val read = input.read(bytes)
                    if (read <= 0) return false
                    for (i in 0 until read) {
                        if (bytes[i] == 0.toByte()) return true
                    }
                }
                false
            } catch (e: Exception) {
                true
            }
        }
    }
}
