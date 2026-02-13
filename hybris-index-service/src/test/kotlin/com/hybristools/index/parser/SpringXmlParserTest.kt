package com.hybristools.index.parser

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.nio.file.Paths

class SpringXmlParserTest {

    private lateinit var result: SpringXmlResult

    @BeforeEach
    fun setUp() {
        val path = Paths.get(
            javaClass.classLoader.getResource("fixtures/sample-spring.xml")!!.toURI()
        )
        result = SpringXmlParser.parse(path, "testextension")
    }

    @Test
    fun `should parse beans`() {
        assertThat(result.beans).hasSize(3)
    }

    @Test
    fun `should parse abstract bean`() {
        val abstractBean = result.beans.find { it.id == "abstractService" }!!
        assertThat(abstractBean.className).isEqualTo("com.hybris.AbstractService")
        assertThat(abstractBean.abstract).isTrue()
        assertThat(abstractBean.properties).hasSize(1)
        assertThat(abstractBean.properties[0].propertyName).isEqualTo("sessionService")
        assertThat(abstractBean.properties[0].ref).isEqualTo("sessionService")
    }

    @Test
    fun `should parse bean with parent and scope`() {
        val cartService = result.beans.find { it.id == "cartService" }!!
        assertThat(cartService.className).isEqualTo("com.hybris.DefaultCartService")
        assertThat(cartService.scope).isEqualTo("singleton")
        assertThat(cartService.parentBean).isEqualTo("abstractService")
        assertThat(cartService.lazyInit).isFalse()
    }

    @Test
    fun `should parse bean properties with ref and value`() {
        val cartService = result.beans.find { it.id == "cartService" }!!
        assertThat(cartService.properties).hasSize(2)
        val modelProp = cartService.properties.find { it.propertyName == "modelService" }!!
        assertThat(modelProp.ref).isEqualTo("modelService")
        assertThat(modelProp.value).isNull()
        val timeoutProp = cartService.properties.find { it.propertyName == "timeout" }!!
        assertThat(timeoutProp.value).isEqualTo("30")
        assertThat(timeoutProp.ref).isNull()
    }

    @Test
    fun `should parse bean with factory and lifecycle methods`() {
        val factory = result.beans.find { it.id == "orderFactory" }!!
        assertThat(factory.factoryMethod).isEqualTo("getInstance")
        assertThat(factory.initMethod).isEqualTo("init")
        assertThat(factory.destroyMethod).isEqualTo("cleanup")
    }

    @Test
    fun `should parse aliases`() {
        assertThat(result.aliases).hasSize(2)
    }

    @Test
    fun `should parse alias name and target`() {
        val cartAlias = result.aliases.find { it.aliasName == "cartService" }!!
        assertThat(cartAlias.targetBean).isEqualTo("defaultCartService")
    }

    @Test
    fun `should set source file on beans and aliases`() {
        result.beans.forEach { bean ->
            assertThat(bean.sourceFile).isEqualTo("sample-spring.xml")
        }
        result.aliases.forEach { alias ->
            assertThat(alias.sourceFile).isEqualTo("sample-spring.xml")
        }
    }

    @Test
    fun `should set extension name on beans and aliases`() {
        result.beans.forEach { bean ->
            assertThat(bean.extensionName).isEqualTo("testextension")
        }
        result.aliases.forEach { alias ->
            assertThat(alias.extensionName).isEqualTo("testextension")
        }
    }

    @Test
    fun `should set bean id on properties`() {
        val cartService = result.beans.find { it.id == "cartService" }!!
        cartService.properties.forEach { prop ->
            assertThat(prop.beanId).isEqualTo("cartService")
        }
    }
}
