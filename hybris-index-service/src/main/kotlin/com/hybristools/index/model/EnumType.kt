package com.hybristools.index.model

data class EnumType(
    val code: String,
    val dynamic: Boolean = false,
    val autocreate: Boolean = true,
    val generate: Boolean = true,
    val jaloClass: String? = null,
    val extensionName: String,
    val description: String? = null,
    val values: List<EnumValue> = emptyList()
)
