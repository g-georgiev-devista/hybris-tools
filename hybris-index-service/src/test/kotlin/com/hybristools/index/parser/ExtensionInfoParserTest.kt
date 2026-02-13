package com.hybristools.index.parser

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.nio.file.Paths

class ExtensionInfoParserTest {

    private val fixturePath = Paths.get(
        javaClass.classLoader.getResource("fixtures/extensioninfo.xml")!!.toURI()
    )

    @Test
    fun `should parse extension name`() {
        val ext = ExtensionInfoParser.parse(fixturePath)
        assertThat(ext.name).isEqualTo("myextension")
    }

    @Test
    fun `should parse version and classprefix`() {
        val ext = ExtensionInfoParser.parse(fixturePath)
        assertThat(ext.version).isEqualTo("2.0")
        assertThat(ext.classprefix).isEqualTo("Myext")
    }

    @Test
    fun `should parse requires-extension list`() {
        val ext = ExtensionInfoParser.parse(fixturePath)
        assertThat(ext.requiresExtension).containsExactly("core", "catalog", "commerceservices")
    }

    @Test
    fun `should parse coreModule and webModule flags`() {
        val ext = ExtensionInfoParser.parse(fixturePath)
        assertThat(ext.coreModule).isTrue()
        assertThat(ext.webModule).isTrue()
    }

    @Test
    fun `should set directory to parent of extensioninfo xml`() {
        val ext = ExtensionInfoParser.parse(fixturePath)
        assertThat(ext.directory).isEqualTo(fixturePath.parent.toAbsolutePath().toString())
    }
}
