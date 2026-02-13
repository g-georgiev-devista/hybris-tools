package com.hybristools.index.parser

import com.hybristools.index.model.BeanDefinition
import com.hybristools.index.model.BeanDefinitionProperty
import mu.KotlinLogging
import java.nio.file.Path
import javax.xml.stream.XMLInputFactory
import javax.xml.stream.XMLStreamConstants
import javax.xml.stream.XMLStreamReader

private val logger = KotlinLogging.logger {}

object BeansXmlParser {

    fun parse(path: Path, extensionName: String): List<BeanDefinition> {
        logger.info { "Parsing beans XML from $path for extension $extensionName" }
        val factory = XMLInputFactory.newInstance()
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false)
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false)

        val definitions = mutableListOf<BeanDefinition>()

        path.toFile().inputStream().use { input ->
            val reader = factory.createXMLStreamReader(input)
            while (reader.hasNext()) {
                when (reader.next()) {
                    XMLStreamConstants.START_ELEMENT -> {
                        when (reader.localName) {
                            "bean" -> definitions.add(parseBeanOrEvent(reader, "bean", extensionName))
                            "event" -> definitions.add(parseBeanOrEvent(reader, "event", extensionName))
                            "enum" -> definitions.add(parseEnum(reader, extensionName))
                        }
                    }
                }
            }
            reader.close()
        }

        logger.info { "Parsed beans XML: ${definitions.size} definitions" }
        return definitions
    }

    private fun parseBeanOrEvent(reader: XMLStreamReader, type: String, extensionName: String): BeanDefinition {
        val className = reader.getAttributeValue(null, "class") ?: ""
        val extendsType = reader.getAttributeValue(null, "extends")
        val template = reader.getAttributeValue(null, "template")
        val deprecatedSince = reader.getAttributeValue(null, "deprecated.since")
        var description: String? = null
        val properties = mutableListOf<BeanDefinitionProperty>()

        var depth = 1
        while (reader.hasNext() && depth > 0) {
            when (reader.next()) {
                XMLStreamConstants.START_ELEMENT -> {
                    depth++
                    when (reader.localName) {
                        "description" -> {
                            if (depth == 2) {
                                description = reader.elementText
                                depth--
                            }
                        }
                        "property" -> {
                            properties.add(parseProperty(reader))
                            depth--
                        }
                    }
                }
                XMLStreamConstants.END_ELEMENT -> depth--
            }
        }

        return BeanDefinition(
            className = className,
            type = type,
            extendsType = extendsType,
            template = template,
            description = description,
            deprecatedSince = deprecatedSince,
            extensionName = extensionName,
            properties = properties
        )
    }

    private fun parseProperty(reader: XMLStreamReader): BeanDefinitionProperty {
        val name = reader.getAttributeValue(null, "name") ?: ""
        val type = reader.getAttributeValue(null, "type") ?: ""
        val equals = reader.getAttributeValue(null, "equals")?.toBoolean() ?: false
        val deprecatedSince = reader.getAttributeValue(null, "deprecated.since")
        var description: String? = null

        var depth = 1
        while (reader.hasNext() && depth > 0) {
            when (reader.next()) {
                XMLStreamConstants.START_ELEMENT -> {
                    depth++
                    if (reader.localName == "description") {
                        description = reader.elementText
                        depth--
                    }
                }
                XMLStreamConstants.END_ELEMENT -> depth--
            }
        }

        return BeanDefinitionProperty(
            name = name,
            type = type,
            description = description,
            equals = equals,
            deprecatedSince = deprecatedSince
        )
    }

    private fun parseEnum(reader: XMLStreamReader, extensionName: String): BeanDefinition {
        val className = reader.getAttributeValue(null, "class") ?: ""
        val deprecatedSince = reader.getAttributeValue(null, "deprecated.since")
        var description: String? = null
        val properties = mutableListOf<BeanDefinitionProperty>()

        var depth = 1
        while (reader.hasNext() && depth > 0) {
            when (reader.next()) {
                XMLStreamConstants.START_ELEMENT -> {
                    depth++
                    when (reader.localName) {
                        "description" -> {
                            if (depth == 2) {
                                description = reader.elementText
                                depth--
                            }
                        }
                        "value" -> {
                            val valueText = reader.elementText
                            depth--
                            properties.add(
                                BeanDefinitionProperty(
                                    name = valueText,
                                    type = "String"
                                )
                            )
                        }
                    }
                }
                XMLStreamConstants.END_ELEMENT -> depth--
            }
        }

        return BeanDefinition(
            className = className,
            type = "enum",
            description = description,
            deprecatedSince = deprecatedSince,
            extensionName = extensionName,
            properties = properties
        )
    }
}
