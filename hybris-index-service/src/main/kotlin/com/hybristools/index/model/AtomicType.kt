package com.hybristools.index.model

data class AtomicType(
    val code: String,
    val javaClass: String,
    val extendsType: String? = null,
    val autocreate: Boolean = true,
    val generate: Boolean = false,
    val extensionName: String
)
