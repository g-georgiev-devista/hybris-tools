package com.hybristools.index.model

data class BeanDefinitionProperty(
    val id: Long? = null,
    val beanDefinitionId: Long? = null,
    val name: String,
    val type: String,
    val description: String? = null,
    val equals: Boolean = false,
    val deprecatedSince: String? = null
)
