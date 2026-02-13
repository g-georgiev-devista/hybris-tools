package com.hybristools.index.parser

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.nio.file.Paths

class LocalExtensionsParserTest {

    private val fixturePath = Paths.get(
        javaClass.classLoader.getResource("fixtures/localextensions.xml")!!.toURI()
    )

    @Test
    fun `should parse extension names`() {
        val extensions = LocalExtensionsParser.parse(fixturePath)
        assertThat(extensions).contains("core", "catalog", "commerceservices")
    }

    @Test
    fun `should extract name from dir attribute`() {
        val extensions = LocalExtensionsParser.parse(fixturePath)
        assertThat(extensions).contains("myextension")
    }

    @Test
    fun `should return correct number of extensions`() {
        val extensions = LocalExtensionsParser.parse(fixturePath)
        assertThat(extensions).hasSize(4)
    }
}
