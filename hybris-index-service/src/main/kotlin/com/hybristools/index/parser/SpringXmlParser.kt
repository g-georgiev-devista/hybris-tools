package com.hybristools.index.parser

import com.hybristools.index.model.BeanAlias
import com.hybristools.index.model.BeanProperty
import com.hybristools.index.model.SpringBean
import mu.KotlinLogging
import java.nio.file.Path
import javax.xml.stream.XMLInputFactory
import javax.xml.stream.XMLStreamConstants
import javax.xml.stream.XMLStreamReader

private val logger = KotlinLogging.logger {}

data class SpringXmlResult(
    val beans: List<SpringBean>,
    val aliases: List<BeanAlias>
)

object SpringXmlParser {

    fun parse(path: Path, extensionName: String): SpringXmlResult {
        logger.info { "Parsing Spring XML from $path for extension $extensionName" }
        val factory = XMLInputFactory.newInstance()
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false)
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false)

        val beans = mutableListOf<SpringBean>()
        val aliases = mutableListOf<BeanAlias>()
        val sourceFile = path.fileName.toString()

        path.toFile().inputStream().use { input ->
            val reader = factory.createXMLStreamReader(input)
            while (reader.hasNext()) {
                when (reader.next()) {
                    XMLStreamConstants.START_ELEMENT -> {
                        when (reader.localName) {
                            "bean" -> {
                                val bean = parseBean(reader, extensionName, sourceFile)
                                if (bean != null) beans.add(bean)
                            }
                            "alias" -> {
                                val alias = parseAlias(reader, extensionName, sourceFile)
                                if (alias != null) aliases.add(alias)
                            }
                        }
                    }
                }
            }
            reader.close()
        }

        logger.info { "Parsed Spring XML: ${beans.size} beans, ${aliases.size} aliases" }
        return SpringXmlResult(beans, aliases)
    }

    private fun parseBean(reader: XMLStreamReader, extensionName: String, sourceFile: String): SpringBean? {
        val id = reader.getAttributeValue(null, "id") ?: return null
        val className = reader.getAttributeValue(null, "class")
        val parent = reader.getAttributeValue(null, "parent")
        val scope = reader.getAttributeValue(null, "scope")
        val abstract = reader.getAttributeValue(null, "abstract")?.toBoolean() ?: false
        val lazyInit = reader.getAttributeValue(null, "lazy-init")?.toBoolean() ?: false
        val factoryBean = reader.getAttributeValue(null, "factory-bean")
        val factoryMethod = reader.getAttributeValue(null, "factory-method")
        val initMethod = reader.getAttributeValue(null, "init-method")
        val destroyMethod = reader.getAttributeValue(null, "destroy-method")

        val properties = mutableListOf<BeanProperty>()

        var depth = 1
        while (reader.hasNext() && depth > 0) {
            when (reader.next()) {
                XMLStreamConstants.START_ELEMENT -> {
                    depth++
                    if (reader.localName == "property") {
                        val name = reader.getAttributeValue(null, "name") ?: ""
                        val value = reader.getAttributeValue(null, "value")
                        val ref = reader.getAttributeValue(null, "ref")
                        properties.add(
                            BeanProperty(
                                beanId = id,
                                propertyName = name,
                                value = value,
                                ref = ref,
                                extensionName = extensionName,
                                sourceFile = sourceFile
                            )
                        )
                    }
                }
                XMLStreamConstants.END_ELEMENT -> depth--
            }
        }

        return SpringBean(
            id = id,
            className = className,
            parentBean = parent,
            scope = scope,
            abstract = abstract,
            lazyInit = lazyInit,
            factoryBean = factoryBean,
            factoryMethod = factoryMethod,
            initMethod = initMethod,
            destroyMethod = destroyMethod,
            extensionName = extensionName,
            sourceFile = sourceFile,
            properties = properties
        )
    }

    private fun parseAlias(reader: XMLStreamReader, extensionName: String, sourceFile: String): BeanAlias? {
        // In Spring XML: <alias name="originalBeanId" alias="aliasName"/>
        val targetBean = reader.getAttributeValue(null, "name") ?: return null
        val aliasName = reader.getAttributeValue(null, "alias") ?: return null
        return BeanAlias(
            aliasName = aliasName,
            targetBean = targetBean,
            extensionName = extensionName,
            sourceFile = sourceFile
        )
    }
}
