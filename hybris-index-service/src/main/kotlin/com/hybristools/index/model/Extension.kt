package com.hybristools.index.model

data class Extension(
    val name: String,
    val directory: String,
    val coreModule: Boolean = false,
    val webModule: Boolean = false,
    val requiresExtension: List<String> = emptyList(),
    val loadOrder: Int = 0,
    val version: String? = null,
    val classprefix: String? = null,
    val isPlatform: Boolean = false
)
