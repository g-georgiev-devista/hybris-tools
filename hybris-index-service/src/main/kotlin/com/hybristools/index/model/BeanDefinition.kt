package com.hybristools.index.model

data class BeanDefinition(
    val id: Long? = null,
    val className: String,
    val type: String = "bean",  // "bean", "event", "enum"
    val extendsType: String? = null,
    val template: String? = null,
    val description: String? = null,
    val deprecatedSince: String? = null,
    val extensionName: String,
    val properties: List<BeanDefinitionProperty> = emptyList()
)
