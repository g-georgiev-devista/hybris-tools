package com.hybristools.index.store

import com.hybristools.index.db.Database
import com.hybristools.index.model.*
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class TypeStoreTest {

    private lateinit var db: Database
    private lateinit var typeStore: TypeStore
    private lateinit var extensionStore: ExtensionStore

    @BeforeEach
    fun setUp() {
        db = Database.openInMemory()
        typeStore = TypeStore(db)
        extensionStore = ExtensionStore(db)
        // Insert required extensions for FK constraints
        extensionStore.insertAll(listOf(
            Extension(name = "core", directory = "/ext/core", loadOrder = 1),
            Extension(name = "catalog", directory = "/ext/catalog", loadOrder = 2),
            Extension(name = "commerceservices", directory = "/ext/commerce", loadOrder = 3)
        ))
    }

    @AfterEach
    fun tearDown() {
        db.close()
    }

    // ---- Item Types ----

    @Test
    fun `insertItemType and findItemTypeByCode`() {
        val type = ItemType(code = "Product", extendsType = "GenericItem", extensionName = "core", deploymentTable = "products")
        typeStore.insertItemType(type)

        val found = typeStore.findItemTypeByCode("Product")
        assertThat(found).isNotNull
        assertThat(found!!.code).isEqualTo("Product")
        assertThat(found.extendsType).isEqualTo("GenericItem")
        assertThat(found.deploymentTable).isEqualTo("products")
    }

    @Test
    fun `findItemTypeByCode returns null for missing type`() {
        assertThat(typeStore.findItemTypeByCode("NonExistent")).isNull()
    }

    @Test
    fun `findItemTypesByCode returns all extensions for same code`() {
        typeStore.insertItemType(ItemType(code = "Product", extendsType = "GenericItem", extensionName = "core"))
        typeStore.insertItemType(ItemType(code = "Product", extendsType = "GenericItem", extensionName = "catalog", description = "Extended"))

        val all = typeStore.findItemTypesByCode("Product")
        assertThat(all).hasSize(2)
        assertThat(all.map { it.extensionName }).containsExactlyInAnyOrder("core", "catalog")
    }

    @Test
    fun `insertItemTypes batch and findAllItemTypes`() {
        val types = listOf(
            ItemType(code = "GenericItem", extensionName = "core"),
            ItemType(code = "Product", extendsType = "GenericItem", extensionName = "core"),
            ItemType(code = "Category", extendsType = "GenericItem", extensionName = "catalog")
        )
        typeStore.insertItemTypes(types)

        val all = typeStore.findAllItemTypes()
        assertThat(all).hasSize(3)
    }

    @Test
    fun `findSubtypes returns direct children`() {
        typeStore.insertItemTypes(listOf(
            ItemType(code = "GenericItem", extensionName = "core"),
            ItemType(code = "Product", extendsType = "GenericItem", extensionName = "core"),
            ItemType(code = "Category", extendsType = "GenericItem", extensionName = "core"),
            ItemType(code = "VariantProduct", extendsType = "Product", extensionName = "core")
        ))

        val subtypes = typeStore.findSubtypes("GenericItem")
        assertThat(subtypes).hasSize(2)
        assertThat(subtypes.map { it.code }).containsExactlyInAnyOrder("Product", "Category")
    }

    @Test
    fun `findTypeHierarchy returns chain from root to leaf`() {
        typeStore.insertItemTypes(listOf(
            ItemType(code = "GenericItem", extensionName = "core"),
            ItemType(code = "Product", extendsType = "GenericItem", extensionName = "core"),
            ItemType(code = "VariantProduct", extendsType = "Product", extensionName = "core")
        ))

        val hierarchy = typeStore.findTypeHierarchy("VariantProduct")
        assertThat(hierarchy).hasSize(3)
        assertThat(hierarchy.map { it.code }).containsExactly("GenericItem", "Product", "VariantProduct")
    }

    @Test
    fun `findTypeHierarchy for root type returns single element`() {
        typeStore.insertItemType(ItemType(code = "GenericItem", extensionName = "core"))

        val hierarchy = typeStore.findTypeHierarchy("GenericItem")
        assertThat(hierarchy).hasSize(1)
        assertThat(hierarchy[0].code).isEqualTo("GenericItem")
    }

    // ---- Attributes ----

    @Test
    fun `insertAttribute and findAttributesByType`() {
        typeStore.insertItemType(ItemType(code = "Product", extensionName = "core"))
        val attr = TypeAttribute(
            typeCode = "Product",
            qualifier = "code",
            attributeType = "java.lang.String",
            mandatory = true,
            unique = true,
            extensionName = "core"
        )
        typeStore.insertAttribute(attr)

        val found = typeStore.findAttributesByType("Product")
        assertThat(found).hasSize(1)
        assertThat(found[0].qualifier).isEqualTo("code")
        assertThat(found[0].mandatory).isTrue()
        assertThat(found[0].unique).isTrue()
    }

    @Test
    fun `insertAttributes batch`() {
        typeStore.insertItemType(ItemType(code = "Product", extensionName = "core"))
        val attrs = listOf(
            TypeAttribute(typeCode = "Product", qualifier = "code", attributeType = "java.lang.String", extensionName = "core"),
            TypeAttribute(typeCode = "Product", qualifier = "name", attributeType = "localized:java.lang.String", localized = true, extensionName = "core")
        )
        typeStore.insertAttributes(attrs)

        val found = typeStore.findAttributesByType("Product")
        assertThat(found).hasSize(2)
    }

    @Test
    fun `findInheritedAttributes walks hierarchy`() {
        typeStore.insertItemTypes(listOf(
            ItemType(code = "GenericItem", extensionName = "core"),
            ItemType(code = "Product", extendsType = "GenericItem", extensionName = "core"),
            ItemType(code = "VariantProduct", extendsType = "Product", extensionName = "core")
        ))
        typeStore.insertAttributes(listOf(
            TypeAttribute(typeCode = "GenericItem", qualifier = "pk", attributeType = "PK", extensionName = "core"),
            TypeAttribute(typeCode = "GenericItem", qualifier = "creationtime", attributeType = "java.util.Date", extensionName = "core"),
            TypeAttribute(typeCode = "Product", qualifier = "code", attributeType = "java.lang.String", extensionName = "core"),
            TypeAttribute(typeCode = "VariantProduct", qualifier = "baseProduct", attributeType = "Product", extensionName = "core")
        ))

        val inherited = typeStore.findInheritedAttributes("VariantProduct")
        assertThat(inherited).hasSize(3)
        assertThat(inherited.map { it.qualifier }).containsExactly("pk", "creationtime", "code")
    }

    @Test
    fun `findAllAttributes returns inherited plus own`() {
        typeStore.insertItemTypes(listOf(
            ItemType(code = "GenericItem", extensionName = "core"),
            ItemType(code = "Product", extendsType = "GenericItem", extensionName = "core")
        ))
        typeStore.insertAttributes(listOf(
            TypeAttribute(typeCode = "GenericItem", qualifier = "pk", attributeType = "PK", extensionName = "core"),
            TypeAttribute(typeCode = "Product", qualifier = "code", attributeType = "java.lang.String", extensionName = "core")
        ))

        val all = typeStore.findAllAttributes("Product")
        assertThat(all).hasSize(2)
        assertThat(all.map { it.qualifier }).containsExactly("pk", "code")
    }

    @Test
    fun `findInheritedAttributes for root type returns empty`() {
        typeStore.insertItemType(ItemType(code = "GenericItem", extensionName = "core"))
        typeStore.insertAttribute(TypeAttribute(typeCode = "GenericItem", qualifier = "pk", attributeType = "PK", extensionName = "core"))

        val inherited = typeStore.findInheritedAttributes("GenericItem")
        assertThat(inherited).isEmpty()
    }

    // ---- Enum Types ----

    @Test
    fun `insertEnumType and findEnumByCode`() {
        val enum = EnumType(code = "OrderStatus", dynamic = true, extensionName = "core", description = "Status of an order")
        typeStore.insertEnumType(enum)

        val found = typeStore.findEnumByCode("OrderStatus")
        assertThat(found).isNotNull
        assertThat(found!!.code).isEqualTo("OrderStatus")
        assertThat(found.dynamic).isTrue()
        assertThat(found.description).isEqualTo("Status of an order")
    }

    @Test
    fun `insertEnumTypes batch and findAllEnumTypes`() {
        typeStore.insertEnumTypes(listOf(
            EnumType(code = "OrderStatus", extensionName = "core"),
            EnumType(code = "ProductStatus", extensionName = "catalog")
        ))

        val all = typeStore.findAllEnumTypes()
        assertThat(all).hasSize(2)
    }

    // ---- Enum Values ----

    @Test
    fun `insertEnumValues and findEnumValues`() {
        typeStore.insertEnumType(EnumType(code = "OrderStatus", extensionName = "core"))
        typeStore.insertEnumValues(listOf(
            EnumValue(enumCode = "OrderStatus", code = "CREATED", extensionName = "core"),
            EnumValue(enumCode = "OrderStatus", code = "COMPLETED", extensionName = "core"),
            EnumValue(enumCode = "OrderStatus", code = "CANCELLED", extensionName = "core")
        ))

        val values = typeStore.findEnumValues("OrderStatus")
        assertThat(values).hasSize(3)
        assertThat(values.map { it.code }).containsExactlyInAnyOrder("CREATED", "COMPLETED", "CANCELLED")
    }

    // ---- Relations ----

    @Test
    fun `insertRelation and findRelationsByType`() {
        typeStore.insertItemTypes(listOf(
            ItemType(code = "Product", extensionName = "core"),
            ItemType(code = "Category", extensionName = "core")
        ))
        val relation = Relation(
            code = "CategoryProductRelation",
            sourceType = "Category",
            sourceCardinality = "many",
            sourceQualifier = "categories",
            targetType = "Product",
            targetCardinality = "many",
            targetQualifier = "products",
            extensionName = "catalog"
        )
        typeStore.insertRelation(relation)

        val bySource = typeStore.findRelationsByType("Category")
        assertThat(bySource).hasSize(1)
        assertThat(bySource[0].code).isEqualTo("CategoryProductRelation")

        val byTarget = typeStore.findRelationsByType("Product")
        assertThat(byTarget).hasSize(1)
        assertThat(byTarget[0].code).isEqualTo("CategoryProductRelation")
    }

    @Test
    fun `insertRelations batch and findAllRelations`() {
        typeStore.insertRelations(listOf(
            Relation(code = "Rel1", sourceType = "A", sourceCardinality = "one", targetType = "B", targetCardinality = "many", extensionName = "core"),
            Relation(code = "Rel2", sourceType = "C", sourceCardinality = "many", targetType = "D", targetCardinality = "many", extensionName = "core")
        ))

        val all = typeStore.findAllRelations()
        assertThat(all).hasSize(2)
    }

    // ---- Collection Types ----

    @Test
    fun `insertCollectionTypes and findAllCollectionTypes`() {
        typeStore.insertCollectionTypes(listOf(
            CollectionType(code = "StringCollection", elementType = "java.lang.String", extensionName = "core"),
            CollectionType(code = "ProductList", elementType = "Product", type = "list", extensionName = "catalog")
        ))

        val all = typeStore.findAllCollectionTypes()
        assertThat(all).hasSize(2)
        assertThat(all.map { it.code }).contains("ProductList", "StringCollection")
    }

    // ---- Map Types ----

    @Test
    fun `insertMapTypes and findAllMapTypes`() {
        typeStore.insertMapTypes(listOf(
            MapType(code = "StringToStringMap", argumentType = "java.lang.String", returnType = "java.lang.String", extensionName = "core")
        ))

        val all = typeStore.findAllMapTypes()
        assertThat(all).hasSize(1)
        assertThat(all[0].code).isEqualTo("StringToStringMap")
    }

    // ---- Atomic Types ----

    @Test
    fun `insertAtomicTypes and findAllAtomicTypes`() {
        typeStore.insertAtomicTypes(listOf(
            AtomicType(code = "java.lang.String", javaClass = "java.lang.String", extensionName = "core"),
            AtomicType(code = "java.lang.Integer", javaClass = "java.lang.Integer", extensionName = "core")
        ))

        val all = typeStore.findAllAtomicTypes()
        assertThat(all).hasSize(2)
    }

    // ---- Bulk operations ----

    @Test
    fun `deleteAll removes all type data`() {
        typeStore.insertItemType(ItemType(code = "Product", extensionName = "core"))
        typeStore.insertEnumType(EnumType(code = "OrderStatus", extensionName = "core"))
        typeStore.insertAttribute(TypeAttribute(typeCode = "Product", qualifier = "code", attributeType = "String", extensionName = "core"))

        typeStore.deleteAll()
        assertThat(typeStore.countItemTypes()).isEqualTo(0)
        assertThat(typeStore.countEnumTypes()).isEqualTo(0)
        assertThat(typeStore.findAllRelations()).isEmpty()
        assertThat(typeStore.findAllCollectionTypes()).isEmpty()
    }

    @Test
    fun `countItemTypes and countEnumTypes`() {
        assertThat(typeStore.countItemTypes()).isEqualTo(0)
        assertThat(typeStore.countEnumTypes()).isEqualTo(0)

        typeStore.insertItemTypes(listOf(
            ItemType(code = "Product", extensionName = "core"),
            ItemType(code = "Category", extensionName = "core")
        ))
        typeStore.insertEnumType(EnumType(code = "OrderStatus", extensionName = "core"))

        assertThat(typeStore.countItemTypes()).isEqualTo(2)
        assertThat(typeStore.countEnumTypes()).isEqualTo(1)
    }
}
