package com.hybristools.index.parser

import com.hybristools.index.model.*
import mu.KotlinLogging
import java.nio.file.Path
import javax.xml.stream.XMLInputFactory
import javax.xml.stream.XMLStreamConstants
import javax.xml.stream.XMLStreamReader

private val logger = KotlinLogging.logger {}

data class ItemsXmlResult(
    val atomicTypes: List<AtomicType>,
    val collectionTypes: List<CollectionType>,
    val mapTypes: List<MapType>,
    val enumTypes: List<EnumType>,
    val relations: List<Relation>,
    val itemTypes: List<ItemType>
)

object ItemsXmlParser {

    fun parse(path: Path, extensionName: String): ItemsXmlResult {
        logger.info { "Parsing items XML from $path for extension $extensionName" }
        val factory = XMLInputFactory.newInstance()
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false)
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false)

        val atomicTypes = mutableListOf<AtomicType>()
        val collectionTypes = mutableListOf<CollectionType>()
        val mapTypes = mutableListOf<MapType>()
        val enumTypes = mutableListOf<EnumType>()
        val relations = mutableListOf<Relation>()
        val itemTypes = mutableListOf<ItemType>()

        path.toFile().inputStream().use { input ->
            val reader = factory.createXMLStreamReader(input)
            while (reader.hasNext()) {
                when (reader.next()) {
                    XMLStreamConstants.START_ELEMENT -> {
                        when (reader.localName) {
                            "atomictype" -> atomicTypes.add(parseAtomicType(reader, extensionName))
                            "collectiontype" -> collectionTypes.add(parseCollectionType(reader, extensionName))
                            "maptype" -> mapTypes.add(parseMapType(reader, extensionName))
                            "enumtype" -> enumTypes.add(parseEnumType(reader, extensionName))
                            "relation" -> relations.add(parseRelation(reader, extensionName))
                            "itemtype" -> itemTypes.add(parseItemType(reader, extensionName))
                        }
                    }
                }
            }
            reader.close()
        }

        logger.info { "Parsed items XML: ${atomicTypes.size} atomics, ${collectionTypes.size} collections, ${mapTypes.size} maps, ${enumTypes.size} enums, ${relations.size} relations, ${itemTypes.size} item types" }
        return ItemsXmlResult(atomicTypes, collectionTypes, mapTypes, enumTypes, relations, itemTypes)
    }

    private fun parseAtomicType(reader: XMLStreamReader, extensionName: String): AtomicType {
        val javaClass = reader.getAttributeValue(null, "class") ?: ""
        val extendsType = reader.getAttributeValue(null, "extends")
        val autocreate = reader.getAttributeValue(null, "autocreate")?.toBoolean() ?: true
        val generate = reader.getAttributeValue(null, "generate")?.toBoolean() ?: false
        return AtomicType(
            code = javaClass,
            javaClass = javaClass,
            extendsType = extendsType,
            autocreate = autocreate,
            generate = generate,
            extensionName = extensionName
        )
    }

    private fun parseCollectionType(reader: XMLStreamReader, extensionName: String): CollectionType {
        val code = reader.getAttributeValue(null, "code") ?: ""
        val elementType = reader.getAttributeValue(null, "elementtype") ?: ""
        val autocreate = reader.getAttributeValue(null, "autocreate")?.toBoolean() ?: true
        val generate = reader.getAttributeValue(null, "generate")?.toBoolean() ?: false
        val type = reader.getAttributeValue(null, "type") ?: "collection"
        return CollectionType(
            code = code,
            elementType = elementType,
            autocreate = autocreate,
            generate = generate,
            type = type,
            extensionName = extensionName
        )
    }

    private fun parseMapType(reader: XMLStreamReader, extensionName: String): MapType {
        val code = reader.getAttributeValue(null, "code") ?: ""
        val argumentType = reader.getAttributeValue(null, "argumenttype") ?: ""
        val returnType = reader.getAttributeValue(null, "returntype") ?: ""
        val autocreate = reader.getAttributeValue(null, "autocreate")?.toBoolean() ?: true
        val generate = reader.getAttributeValue(null, "generate")?.toBoolean() ?: false
        return MapType(
            code = code,
            argumentType = argumentType,
            returnType = returnType,
            autocreate = autocreate,
            generate = generate,
            extensionName = extensionName
        )
    }

    private fun parseEnumType(reader: XMLStreamReader, extensionName: String): EnumType {
        val code = reader.getAttributeValue(null, "code") ?: ""
        val dynamic = reader.getAttributeValue(null, "dynamic")?.toBoolean() ?: false
        val autocreate = reader.getAttributeValue(null, "autocreate")?.toBoolean() ?: true
        val generate = reader.getAttributeValue(null, "generate")?.toBoolean() ?: true
        val jaloClass = reader.getAttributeValue(null, "jaloclass")
        var description: String? = null
        val values = mutableListOf<EnumValue>()

        var depth = 1
        while (reader.hasNext() && depth > 0) {
            when (reader.next()) {
                XMLStreamConstants.START_ELEMENT -> {
                    depth++
                    when (reader.localName) {
                        "description" -> description = reader.elementText.also { depth-- }
                        "value" -> {
                            val valueCode = reader.getAttributeValue(null, "code") ?: ""
                            values.add(EnumValue(enumCode = code, code = valueCode, extensionName = extensionName))
                        }
                    }
                }
                XMLStreamConstants.END_ELEMENT -> depth--
            }
        }

        return EnumType(
            code = code,
            dynamic = dynamic,
            autocreate = autocreate,
            generate = generate,
            jaloClass = jaloClass,
            extensionName = extensionName,
            description = description,
            values = values
        )
    }

    private fun parseRelation(reader: XMLStreamReader, extensionName: String): Relation {
        val code = reader.getAttributeValue(null, "code") ?: ""
        val localized = reader.getAttributeValue(null, "localized")?.toBoolean() ?: false
        val autocreate = reader.getAttributeValue(null, "autocreate")?.toBoolean() ?: true
        var description: String? = null
        var deploymentTable: String? = null
        var deploymentTypecode: Int? = null
        var sourceType = ""
        var sourceCardinality = ""
        var sourceQualifier: String? = null
        var sourceOrdered = false
        var sourceNavigable = true
        var targetType = ""
        var targetCardinality = ""
        var targetQualifier: String? = null
        var targetOrdered = false
        var targetNavigable = true

        var depth = 1
        while (reader.hasNext() && depth > 0) {
            when (reader.next()) {
                XMLStreamConstants.START_ELEMENT -> {
                    depth++
                    when (reader.localName) {
                        "description" -> description = reader.elementText.also { depth-- }
                        "deployment" -> {
                            deploymentTable = reader.getAttributeValue(null, "table")
                            deploymentTypecode = reader.getAttributeValue(null, "typecode")?.toIntOrNull()
                        }
                        "sourceElement" -> {
                            sourceType = reader.getAttributeValue(null, "type") ?: ""
                            sourceCardinality = reader.getAttributeValue(null, "cardinality") ?: ""
                            sourceQualifier = reader.getAttributeValue(null, "qualifier")
                            sourceOrdered = reader.getAttributeValue(null, "ordered")?.toBoolean() ?: false
                            val nav = reader.getAttributeValue(null, "navigable")
                            sourceNavigable = nav?.toBoolean() ?: true
                        }
                        "targetElement" -> {
                            targetType = reader.getAttributeValue(null, "type") ?: ""
                            targetCardinality = reader.getAttributeValue(null, "cardinality") ?: ""
                            targetQualifier = reader.getAttributeValue(null, "qualifier")
                            targetOrdered = reader.getAttributeValue(null, "ordered")?.toBoolean() ?: false
                            val nav = reader.getAttributeValue(null, "navigable")
                            targetNavigable = nav?.toBoolean() ?: true
                        }
                    }
                }
                XMLStreamConstants.END_ELEMENT -> depth--
            }
        }

        return Relation(
            code = code,
            sourceType = sourceType,
            sourceCardinality = sourceCardinality,
            sourceQualifier = sourceQualifier,
            sourceOrdered = sourceOrdered,
            sourceNavigable = sourceNavigable,
            targetType = targetType,
            targetCardinality = targetCardinality,
            targetQualifier = targetQualifier,
            targetOrdered = targetOrdered,
            targetNavigable = targetNavigable,
            deploymentTable = deploymentTable,
            deploymentTypecode = deploymentTypecode,
            localized = localized,
            autocreate = autocreate,
            extensionName = extensionName,
            description = description
        )
    }

    private fun parseItemType(reader: XMLStreamReader, extensionName: String): ItemType {
        val code = reader.getAttributeValue(null, "code") ?: ""
        val extendsType = reader.getAttributeValue(null, "extends")
        val jaloClass = reader.getAttributeValue(null, "jaloclass")
        val abstract = reader.getAttributeValue(null, "abstract")?.toBoolean() ?: false
        val singleton = reader.getAttributeValue(null, "singleton")?.toBoolean() ?: false
        val jaloOnly = reader.getAttributeValue(null, "jaloonly")?.toBoolean() ?: false
        val autocreate = reader.getAttributeValue(null, "autocreate")?.toBoolean() ?: true
        val generate = reader.getAttributeValue(null, "generate")?.toBoolean() ?: true
        var description: String? = null
        var deploymentTable: String? = null
        var deploymentTypecode: Int? = null
        val attributes = mutableListOf<TypeAttribute>()

        var depth = 1
        while (reader.hasNext() && depth > 0) {
            when (reader.next()) {
                XMLStreamConstants.START_ELEMENT -> {
                    depth++
                    when (reader.localName) {
                        "description" -> {
                            // Only parse description at depth 2 (direct child of itemtype)
                            if (depth == 2) {
                                description = reader.elementText
                                depth--
                            }
                        }
                        "deployment" -> {
                            // Only parse deployment at depth 2 (direct child of itemtype)
                            if (depth == 2) {
                                deploymentTable = reader.getAttributeValue(null, "table")
                                deploymentTypecode = reader.getAttributeValue(null, "typecode")?.toIntOrNull()
                            }
                        }
                        "attribute" -> {
                            attributes.add(parseAttribute(reader, code, extensionName))
                            // parseAttribute consumes up to the closing </attribute>, so depth is already back
                            depth--
                        }
                    }
                }
                XMLStreamConstants.END_ELEMENT -> depth--
            }
        }

        return ItemType(
            code = code,
            extendsType = extendsType,
            jaloClass = jaloClass,
            deploymentTable = deploymentTable,
            deploymentTypecode = deploymentTypecode,
            abstract = abstract,
            singleton = singleton,
            jaloOnly = jaloOnly,
            autocreate = autocreate,
            generate = generate,
            extensionName = extensionName,
            description = description,
            attributes = attributes
        )
    }

    private fun parseAttribute(reader: XMLStreamReader, typeCode: String, extensionName: String): TypeAttribute {
        val qualifier = reader.getAttributeValue(null, "qualifier") ?: ""
        val rawType = reader.getAttributeValue(null, "type") ?: ""
        val localized = rawType.startsWith("localized:")
        val attributeType = rawType

        var persistenceType: String? = null
        var databaseColumn: String? = null
        var mandatory = false
        var unique = false
        var initial = false
        var read = true
        var write = true
        var search = false
        var removable = true
        var partof = false
        var defaultValue: String? = null
        var description: String? = null

        var depth = 1
        while (reader.hasNext() && depth > 0) {
            when (reader.next()) {
                XMLStreamConstants.START_ELEMENT -> {
                    depth++
                    when (reader.localName) {
                        "description" -> {
                            description = reader.elementText
                            depth--
                        }
                        "modifiers" -> {
                            val opt = reader.getAttributeValue(null, "optional")
                            mandatory = opt?.toBoolean() == false
                            read = reader.getAttributeValue(null, "read")?.toBoolean() ?: true
                            write = reader.getAttributeValue(null, "write")?.toBoolean() ?: true
                            search = reader.getAttributeValue(null, "search")?.toBoolean() ?: false
                            unique = reader.getAttributeValue(null, "unique")?.toBoolean() ?: false
                            initial = reader.getAttributeValue(null, "initial")?.toBoolean() ?: false
                            removable = reader.getAttributeValue(null, "removable")?.toBoolean() ?: true
                            partof = reader.getAttributeValue(null, "partof")?.toBoolean() ?: false
                        }
                        "persistence" -> {
                            persistenceType = reader.getAttributeValue(null, "type")
                            databaseColumn = reader.getAttributeValue(null, "qualifier")
                        }
                        "defaultvalue" -> {
                            defaultValue = reader.elementText
                            depth--
                        }
                    }
                }
                XMLStreamConstants.END_ELEMENT -> depth--
            }
        }

        return TypeAttribute(
            typeCode = typeCode,
            qualifier = qualifier,
            attributeType = attributeType,
            persistenceType = persistenceType,
            databaseColumn = databaseColumn,
            mandatory = mandatory,
            unique = unique,
            initial = initial,
            read = read,
            write = write,
            search = search,
            removable = removable,
            partof = partof,
            localized = localized,
            defaultValue = defaultValue,
            description = description,
            extensionName = extensionName
        )
    }
}
