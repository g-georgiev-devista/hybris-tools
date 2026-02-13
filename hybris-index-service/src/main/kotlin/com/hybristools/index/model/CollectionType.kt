package com.hybristools.index.model

data class CollectionType(
    val code: String,
    val elementType: String,
    val autocreate: Boolean = true,
    val generate: Boolean = false,
    val type: String = "collection",
    val extensionName: String
)
