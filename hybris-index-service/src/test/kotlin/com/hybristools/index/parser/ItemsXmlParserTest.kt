package com.hybristools.index.parser

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.nio.file.Paths

class ItemsXmlParserTest {

    private lateinit var result: ItemsXmlResult

    @BeforeEach
    fun setUp() {
        val path = Paths.get(
            javaClass.classLoader.getResource("fixtures/sample-items.xml")!!.toURI()
        )
        result = ItemsXmlParser.parse(path, "testextension")
    }

    // Atomic types
    @Test
    fun `should parse atomic types`() {
        assertThat(result.atomicTypes).hasSize(2)
    }

    @Test
    fun `should parse atomic type class and extends`() {
        val stringType = result.atomicTypes.find { it.javaClass == "java.lang.String" }!!
        assertThat(stringType.code).isEqualTo("java.lang.String")
        assertThat(stringType.extendsType).isEqualTo("java.lang.Object")
        assertThat(stringType.autocreate).isTrue()
        assertThat(stringType.generate).isFalse()
        assertThat(stringType.extensionName).isEqualTo("testextension")
    }

    // Collection types
    @Test
    fun `should parse collection types`() {
        assertThat(result.collectionTypes).hasSize(2)
    }

    @Test
    fun `should parse collection type attributes`() {
        val addressCol = result.collectionTypes.find { it.code == "AddressCollection" }!!
        assertThat(addressCol.elementType).isEqualTo("Address")
        assertThat(addressCol.type).isEqualTo("collection")
        assertThat(addressCol.autocreate).isTrue()
    }

    @Test
    fun `should parse list type`() {
        val productList = result.collectionTypes.find { it.code == "ProductList" }!!
        assertThat(productList.type).isEqualTo("list")
        assertThat(productList.elementType).isEqualTo("Product")
    }

    // Map types
    @Test
    fun `should parse map types`() {
        assertThat(result.mapTypes).hasSize(2)
    }

    @Test
    fun `should parse map type attributes`() {
        val localizedMap = result.mapTypes.find { it.code == "localized:java.lang.String" }!!
        assertThat(localizedMap.argumentType).isEqualTo("Language")
        assertThat(localizedMap.returnType).isEqualTo("java.lang.String")
    }

    // Enum types
    @Test
    fun `should parse enum types`() {
        assertThat(result.enumTypes).hasSize(2)
    }

    @Test
    fun `should parse enum type with description and values`() {
        val orderStatus = result.enumTypes.find { it.code == "OrderStatus" }!!
        assertThat(orderStatus.dynamic).isTrue()
        assertThat(orderStatus.description).isEqualTo("Status of an order")
        assertThat(orderStatus.values).hasSize(3)
        assertThat(orderStatus.values.map { it.code }).containsExactly("CREATED", "COMPLETED", "CANCELLED")
        assertThat(orderStatus.values.all { it.enumCode == "OrderStatus" }).isTrue()
        assertThat(orderStatus.values.all { it.extensionName == "testextension" }).isTrue()
    }

    @Test
    fun `should parse enum type without description`() {
        val approvalStatus = result.enumTypes.find { it.code == "ApprovalStatus" }!!
        assertThat(approvalStatus.dynamic).isFalse()
        assertThat(approvalStatus.description).isNull()
        assertThat(approvalStatus.values).hasSize(2)
    }

    // Relations
    @Test
    fun `should parse relations`() {
        assertThat(result.relations).hasSize(2)
    }

    @Test
    fun `should parse relation with deployment`() {
        val rel = result.relations.find { it.code == "Product2Category" }!!
        assertThat(rel.description).isEqualTo("Product to Category relation")
        assertThat(rel.deploymentTable).isEqualTo("cat2prodrel")
        assertThat(rel.deploymentTypecode).isEqualTo(142)
        assertThat(rel.sourceType).isEqualTo("Category")
        assertThat(rel.sourceCardinality).isEqualTo("many")
        assertThat(rel.sourceQualifier).isEqualTo("supercategories")
        assertThat(rel.sourceOrdered).isFalse()
        assertThat(rel.targetType).isEqualTo("Product")
        assertThat(rel.targetCardinality).isEqualTo("many")
        assertThat(rel.targetQualifier).isEqualTo("products")
        assertThat(rel.targetOrdered).isFalse()
        assertThat(rel.localized).isFalse()
        assertThat(rel.autocreate).isTrue()
    }

    @Test
    fun `should parse relation navigable attribute`() {
        val rel = result.relations.find { it.code == "Principal2Group" }!!
        assertThat(rel.sourceNavigable).isTrue()
        assertThat(rel.targetNavigable).isFalse()
    }

    // Item types
    @Test
    fun `should parse item types`() {
        assertThat(result.itemTypes).hasSize(2)
    }

    @Test
    fun `should parse item type basic attributes`() {
        val product = result.itemTypes.find { it.code == "Product" }!!
        assertThat(product.extendsType).isEqualTo("GenericItem")
        assertThat(product.jaloClass).isEqualTo("de.hybris.platform.jalo.product.Product")
        assertThat(product.abstract).isFalse()
        assertThat(product.autocreate).isTrue()
        assertThat(product.generate).isTrue()
        assertThat(product.description).isEqualTo("A product in the catalog")
        assertThat(product.extensionName).isEqualTo("testextension")
    }

    @Test
    fun `should parse item type deployment`() {
        val product = result.itemTypes.find { it.code == "Product" }!!
        assertThat(product.deploymentTable).isEqualTo("products")
        assertThat(product.deploymentTypecode).isEqualTo(1)
    }

    @Test
    fun `should parse item type attributes`() {
        val product = result.itemTypes.find { it.code == "Product" }!!
        assertThat(product.attributes).hasSize(3)
    }

    @Test
    fun `should parse attribute modifiers`() {
        val product = result.itemTypes.find { it.code == "Product" }!!
        val codeAttr = product.attributes.find { it.qualifier == "code" }!!
        assertThat(codeAttr.attributeType).isEqualTo("java.lang.String")
        assertThat(codeAttr.mandatory).isTrue()
        assertThat(codeAttr.unique).isTrue()
        assertThat(codeAttr.read).isTrue()
        assertThat(codeAttr.write).isTrue()
        assertThat(codeAttr.search).isTrue()
        assertThat(codeAttr.initial).isFalse()
        assertThat(codeAttr.removable).isTrue()
        assertThat(codeAttr.partof).isFalse()
        assertThat(codeAttr.localized).isFalse()
        assertThat(codeAttr.description).isEqualTo("unique product code")
    }

    @Test
    fun `should parse attribute persistence`() {
        val product = result.itemTypes.find { it.code == "Product" }!!
        val codeAttr = product.attributes.find { it.qualifier == "code" }!!
        assertThat(codeAttr.persistenceType).isEqualTo("property")
        assertThat(codeAttr.databaseColumn).isEqualTo("p_code")
    }

    @Test
    fun `should parse attribute default value`() {
        val product = result.itemTypes.find { it.code == "Product" }!!
        val codeAttr = product.attributes.find { it.qualifier == "code" }!!
        assertThat(codeAttr.defaultValue).isEqualTo("\"default\"")
    }

    @Test
    fun `should detect localized attribute`() {
        val product = result.itemTypes.find { it.code == "Product" }!!
        val nameAttr = product.attributes.find { it.qualifier == "name" }!!
        assertThat(nameAttr.localized).isTrue()
        assertThat(nameAttr.attributeType).isEqualTo("localized:java.lang.String")
    }

    @Test
    fun `should parse attribute without description or default value`() {
        val product = result.itemTypes.find { it.code == "Product" }!!
        val eanAttr = product.attributes.find { it.qualifier == "ean" }!!
        assertThat(eanAttr.description).isNull()
        assertThat(eanAttr.defaultValue).isNull()
        assertThat(eanAttr.databaseColumn).isEqualTo("p_ean")
    }

    @Test
    fun `should set typeCode to item type code`() {
        val product = result.itemTypes.find { it.code == "Product" }!!
        product.attributes.forEach { attr ->
            assertThat(attr.typeCode).isEqualTo("Product")
        }
    }

    @Test
    fun `should set extensionName on all attributes`() {
        val product = result.itemTypes.find { it.code == "Product" }!!
        product.attributes.forEach { attr ->
            assertThat(attr.extensionName).isEqualTo("testextension")
        }
    }
}
