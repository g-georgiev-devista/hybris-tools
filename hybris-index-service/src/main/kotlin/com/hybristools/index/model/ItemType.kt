package com.hybristools.index.model

data class ItemType(
    val code: String,
    val extendsType: String? = null,
    val jaloClass: String? = null,
    val deploymentTable: String? = null,
    val deploymentTypecode: Int? = null,
    val abstract: Boolean = false,
    val singleton: Boolean = false,
    val jaloOnly: Boolean = false,
    val autocreate: Boolean = true,
    val generate: Boolean = true,
    val extensionName: String,
    val description: String? = null,
    val attributes: List<TypeAttribute> = emptyList()
)
