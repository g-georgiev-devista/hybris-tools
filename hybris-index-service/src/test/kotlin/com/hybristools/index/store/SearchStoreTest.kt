package com.hybristools.index.store

import com.hybristools.index.db.Database
import com.hybristools.index.model.*
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class SearchStoreTest {

    private lateinit var db: Database
    private lateinit var searchStore: SearchStore
    private lateinit var extensionStore: ExtensionStore
    private lateinit var typeStore: TypeStore
    private lateinit var beanStore: BeanStore

    @BeforeEach
    fun setUp() {
        db = Database.openInMemory()
        searchStore = SearchStore(db)
        extensionStore = ExtensionStore(db)
        typeStore = TypeStore(db)
        beanStore = BeanStore(db)

        extensionStore.insertAll(listOf(
            Extension(name = "core", directory = "/ext/core", loadOrder = 1),
            Extension(name = "catalog", directory = "/ext/catalog", loadOrder = 2)
        ))
    }

    @AfterEach
    fun tearDown() {
        db.close()
    }

    @Test
    fun `searchTypes finds item types by code`() {
        typeStore.insertItemTypes(listOf(
            ItemType(code = "Product", extendsType = "GenericItem", extensionName = "core", description = "A product item"),
            ItemType(code = "Category", extendsType = "GenericItem", extensionName = "catalog", description = "A category")
        ))

        val results = searchStore.searchTypes("Product")
        assertThat(results).isNotEmpty
        assertThat(results[0].type).isEqualTo("item_type")
        assertThat(results[0].name).isEqualTo("Product")
    }

    @Test
    fun `searchBeans finds spring beans`() {
        beanStore.insertBeans(listOf(
            SpringBean(id = "cartService", className = "com.hybris.CartService", extensionName = "core", sourceFile = "spring.xml"),
            SpringBean(id = "productService", className = "com.hybris.ProductService", extensionName = "core", sourceFile = "spring.xml")
        ))

        val results = searchStore.searchBeans("cart")
        assertThat(results).isNotEmpty
        assertThat(results[0].type).isEqualTo("spring_bean")
        assertThat(results[0].name).isEqualTo("cartService")
    }

    @Test
    fun `searchEnums finds enum types`() {
        typeStore.insertEnumTypes(listOf(
            EnumType(code = "OrderStatus", extensionName = "core", description = "Status of orders"),
            EnumType(code = "ProductStatus", extensionName = "catalog", description = "Status of products")
        ))

        val results = searchStore.searchEnums("OrderStatus")
        assertThat(results).isNotEmpty
        assertThat(results[0].type).isEqualTo("enum_type")
        assertThat(results[0].name).isEqualTo("OrderStatus")
    }

    @Test
    fun `searchBeanDefinitions finds bean definitions`() {
        beanStore.insertBeanDefinitions(listOf(
            BeanDefinition(className = "com.hybris.CartData", type = "bean", extensionName = "core", description = "Cart DTO"),
            BeanDefinition(className = "com.hybris.OrderData", type = "bean", extensionName = "core", description = "Order DTO")
        ))

        val results = searchStore.searchBeanDefinitions("CartData")
        assertThat(results).isNotEmpty
        assertThat(results[0].type).isEqualTo("bean_definition")
        assertThat(results[0].name).isEqualTo("com.hybris.CartData")
    }

    @Test
    fun `search returns results across all entity types`() {
        typeStore.insertItemType(ItemType(code = "Cart", extensionName = "core", description = "Shopping cart"))
        beanStore.insertBean(SpringBean(id = "cartService", className = "com.CartService", extensionName = "core", sourceFile = "spring.xml"))
        typeStore.insertEnumType(EnumType(code = "CartStatus", extensionName = "core", description = "Cart status enum"))
        beanStore.insertBeanDefinition(BeanDefinition(className = "com.CartData", extensionName = "core", description = "Cart data"))

        val results = searchStore.search("cart")
        assertThat(results).isNotEmpty
        val types = results.map { it.type }.toSet()
        assertThat(types).containsAnyOf("item_type", "spring_bean", "enum_type", "bean_definition")
    }

    @Test
    fun `search with empty query returns empty`() {
        assertThat(searchStore.search("")).isEmpty()
        assertThat(searchStore.search("   ")).isEmpty()
    }

    @Test
    fun `search respects limit`() {
        // Insert many types
        val types = (1..30).map { i ->
            ItemType(code = "ProductType$i", extendsType = "GenericItem", extensionName = "core", description = "Product variant $i")
        }
        typeStore.insertItemTypes(types)

        val results = searchStore.searchTypes("Product", limit = 5)
        assertThat(results).hasSizeLessThanOrEqualTo(5)
    }

    @Test
    fun `sanitizeFtsQuery handles special characters`() {
        val sanitized = SearchStore.sanitizeFtsQuery("cart service")
        assertThat(sanitized).isEqualTo("\"cart\"* \"service\"*")
    }

    @Test
    fun `sanitizeFtsQuery handles quotes in input`() {
        val sanitized = SearchStore.sanitizeFtsQuery("\"test\"")
        assertThat(sanitized).isEqualTo("\"test\"*")
    }

    @Test
    fun `sanitizeFtsQuery handles empty input`() {
        assertThat(SearchStore.sanitizeFtsQuery("")).isEqualTo("")
        assertThat(SearchStore.sanitizeFtsQuery("   ")).isEqualTo("")
    }

    @Test
    fun `search results contain rank values`() {
        typeStore.insertItemType(ItemType(code = "Product", extensionName = "core", description = "A product item type"))

        val results = searchStore.searchTypes("Product")
        assertThat(results).isNotEmpty
        // bm25 returns negative values (closer to 0 is better match)
        assertThat(results[0].rank).isNotEqualTo(0.0)
    }

    @Test
    fun `search results contain details map`() {
        typeStore.insertItemType(ItemType(code = "Product", extendsType = "GenericItem", extensionName = "core", deploymentTable = "products"))

        val results = searchStore.searchTypes("Product")
        assertThat(results).isNotEmpty
        assertThat(results[0].details).containsKey("extends_type")
        assertThat(results[0].details["extends_type"]).isEqualTo("GenericItem")
        assertThat(results[0].details["deployment_table"]).isEqualTo("products")
    }
}
