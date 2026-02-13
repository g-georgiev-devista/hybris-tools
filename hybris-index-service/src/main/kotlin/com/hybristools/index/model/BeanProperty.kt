package com.hybristools.index.model

data class BeanProperty(
    val beanId: String,
    val propertyName: String,
    val value: String? = null,
    val ref: String? = null,
    val extensionName: String,
    val sourceFile: String
)
