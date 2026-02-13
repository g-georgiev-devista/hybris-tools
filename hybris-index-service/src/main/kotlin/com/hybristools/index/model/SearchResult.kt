package com.hybristools.index.model

data class SearchResult(
    val type: String,          // "item_type", "spring_bean", "enum_type", "bean_definition"
    val name: String,          // code or id or class_name
    val extensionName: String,
    val description: String? = null,
    val rank: Double = 0.0,
    val details: Map<String, Any?> = emptyMap()
)
