package com.hybristools.index.parser

import mu.KotlinLogging
import java.nio.file.Path
import javax.xml.stream.XMLInputFactory
import javax.xml.stream.XMLStreamConstants

private val logger = KotlinLogging.logger {}

object LocalExtensionsParser {

    fun parse(path: Path): List<String> {
        logger.info { "Parsing localextensions.xml from $path" }
        val extensions = mutableListOf<String>()
        val factory = XMLInputFactory.newInstance()
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false)
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false)

        path.toFile().inputStream().use { input ->
            val reader = factory.createXMLStreamReader(input)
            while (reader.hasNext()) {
                when (reader.next()) {
                    XMLStreamConstants.START_ELEMENT -> {
                        if (reader.localName == "extension") {
                            val name = reader.getAttributeValue(null, "name")
                            if (name != null) {
                                extensions.add(name)
                            } else {
                                val dir = reader.getAttributeValue(null, "dir")
                                if (dir != null) {
                                    val lastSegment = dir.trimEnd('/').substringAfterLast('/')
                                    extensions.add(lastSegment)
                                }
                            }
                        }
                    }
                }
            }
            reader.close()
        }

        logger.info { "Found ${extensions.size} extensions in localextensions.xml" }
        return extensions
    }
}
