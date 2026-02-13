package com.hybristools.index.model

data class SourceFileRecord(
    val filePath: String,
    val relativePath: String,
    val extensionName: String?,
    val fileType: String,
    val content: String,
    val lineCount: Int,
    val sizeBytes: Long
)

data class FileSearchResult(
    val filePath: String,
    val relativePath: String,
    val extensionName: String?,
    val fileType: String,
    val matches: List<LineMatch>,
    val rank: Double
)

data class LineMatch(
    val lineNumber: Int,
    val lineContent: String
)

data class FileInfo(
    val filePath: String,
    val relativePath: String,
    val extensionName: String?,
    val fileType: String,
    val lineCount: Int,
    val sizeBytes: Long
)
