package com.hybristools.index.model

data class TypeAttribute(
    val id: Long? = null,
    val typeCode: String,
    val qualifier: String,
    val attributeType: String,
    val persistenceType: String? = null,
    val databaseColumn: String? = null,
    val mandatory: Boolean = false,
    val unique: Boolean = false,
    val initial: Boolean = false,
    val read: Boolean = true,
    val write: Boolean = true,
    val search: Boolean = false,
    val removable: Boolean = true,
    val partof: Boolean = false,
    val localized: Boolean = false,
    val defaultValue: String? = null,
    val description: String? = null,
    val extensionName: String
)
