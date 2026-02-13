package com.hybristools.index.parser

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.nio.file.Paths

class BeansXmlParserTest {

    private lateinit var definitions: List<com.hybristools.index.model.BeanDefinition>

    @BeforeEach
    fun setUp() {
        val path = Paths.get(
            javaClass.classLoader.getResource("fixtures/sample-beans.xml")!!.toURI()
        )
        definitions = BeansXmlParser.parse(path, "testextension")
    }

    @Test
    fun `should parse all definitions`() {
        assertThat(definitions).hasSize(3)
    }

    @Test
    fun `should parse bean definition`() {
        val productData = definitions.find { it.className == "com.hybris.data.ProductData" }!!
        assertThat(productData.type).isEqualTo("bean")
        assertThat(productData.extendsType).isEqualTo("de.hybris.platform.commercefacades.product.data.ProductData")
        assertThat(productData.template).isEqualTo("resources/template.vm")
        assertThat(productData.description).isEqualTo("Product DTO")
        assertThat(productData.extensionName).isEqualTo("testextension")
    }

    @Test
    fun `should parse bean properties`() {
        val productData = definitions.find { it.className == "com.hybris.data.ProductData" }!!
        assertThat(productData.properties).hasSize(3)

        val codeProp = productData.properties.find { it.name == "code" }!!
        assertThat(codeProp.type).isEqualTo("java.lang.String")
        assertThat(codeProp.description).isEqualTo("product code")
        assertThat(codeProp.equals).isFalse()

        val nameProp = productData.properties.find { it.name == "name" }!!
        assertThat(nameProp.equals).isTrue()
    }

    @Test
    fun `should parse event definition`() {
        val event = definitions.find { it.className == "com.hybris.event.OrderPlacedEvent" }!!
        assertThat(event.type).isEqualTo("event")
        assertThat(event.properties).hasSize(2)
        assertThat(event.properties.map { it.name }).containsExactly("orderId", "userId")
    }

    @Test
    fun `should parse enum definition`() {
        val enumDef = definitions.find { it.className == "com.hybris.enums.MyStatus" }!!
        assertThat(enumDef.type).isEqualTo("enum")
        assertThat(enumDef.deprecatedSince).isEqualTo("2020")
        assertThat(enumDef.description).isEqualTo("My custom status")
        assertThat(enumDef.properties).hasSize(3)
        assertThat(enumDef.properties.map { it.name }).containsExactly("ACTIVE", "INACTIVE", "PENDING")
        enumDef.properties.forEach { prop ->
            assertThat(prop.type).isEqualTo("String")
        }
    }

    @Test
    fun `should set extension name on all definitions`() {
        definitions.forEach { def ->
            assertThat(def.extensionName).isEqualTo("testextension")
        }
    }
}
