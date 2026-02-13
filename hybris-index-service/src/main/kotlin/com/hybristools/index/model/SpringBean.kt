package com.hybristools.index.model

data class SpringBean(
    val id: String,
    val className: String? = null,
    val parentBean: String? = null,
    val scope: String? = null,
    val abstract: Boolean = false,
    val lazyInit: Boolean = false,
    val factoryBean: String? = null,
    val factoryMethod: String? = null,
    val initMethod: String? = null,
    val destroyMethod: String? = null,
    val extensionName: String,
    val sourceFile: String,
    val properties: List<BeanProperty> = emptyList(),
    val aliases: List<BeanAlias> = emptyList()
)
