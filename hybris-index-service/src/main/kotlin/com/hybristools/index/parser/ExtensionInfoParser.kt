package com.hybristools.index.parser

import com.hybristools.index.model.Extension
import mu.KotlinLogging
import java.nio.file.Path
import javax.xml.stream.XMLInputFactory
import javax.xml.stream.XMLStreamConstants

private val logger = KotlinLogging.logger {}

object ExtensionInfoParser {

    fun parse(path: Path): Extension {
        logger.info { "Parsing extensioninfo.xml from $path" }
        val factory = XMLInputFactory.newInstance()
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false)
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false)

        var name = ""
        var version: String? = null
        var classprefix: String? = null
        val requires = mutableListOf<String>()
        var coreModule = false
        var webModule = false
        val directory = path.parent.toAbsolutePath().toString()

        path.toFile().inputStream().use { input ->
            val reader = factory.createXMLStreamReader(input)
            while (reader.hasNext()) {
                when (reader.next()) {
                    XMLStreamConstants.START_ELEMENT -> {
                        when (reader.localName) {
                            "extension" -> {
                                val n = reader.getAttributeValue(null, "name")
                                if (n != null) name = n
                                version = reader.getAttributeValue(null, "version")
                                classprefix = reader.getAttributeValue(null, "classprefix")
                            }
                            "requires-extension" -> {
                                val reqName = reader.getAttributeValue(null, "name")
                                if (reqName != null) requires.add(reqName)
                            }
                            "coremodule" -> coreModule = true
                            "webmodule" -> webModule = true
                        }
                    }
                }
            }
            reader.close()
        }

        logger.info { "Parsed extension: $name" }
        return Extension(
            name = name,
            directory = directory,
            coreModule = coreModule,
            webModule = webModule,
            requiresExtension = requires,
            version = version,
            classprefix = classprefix
        )
    }
}
