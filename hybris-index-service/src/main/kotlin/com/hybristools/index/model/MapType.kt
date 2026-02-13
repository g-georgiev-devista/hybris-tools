package com.hybristools.index.model

data class MapType(
    val code: String,
    val argumentType: String,
    val returnType: String,
    val autocreate: Boolean = true,
    val generate: Boolean = false,
    val extensionName: String
)
