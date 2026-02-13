package com.hybristools.index.model

data class BeanAlias(
    val aliasName: String,
    val targetBean: String,
    val extensionName: String,
    val sourceFile: String,
    val resolvedClass: String? = null,
    val loadOrder: Int = 0
)
