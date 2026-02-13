package com.hybristools.index.model

data class Relation(
    val code: String,
    val sourceType: String,
    val sourceCardinality: String,
    val sourceQualifier: String? = null,
    val sourceOrdered: Boolean = false,
    val sourceNavigable: Boolean = true,
    val targetType: String,
    val targetCardinality: String,
    val targetQualifier: String? = null,
    val targetOrdered: Boolean = false,
    val targetNavigable: Boolean = true,
    val deploymentTable: String? = null,
    val deploymentTypecode: Int? = null,
    val localized: Boolean = false,
    val autocreate: Boolean = true,
    val extensionName: String,
    val description: String? = null
)
