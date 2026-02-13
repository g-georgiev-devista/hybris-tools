package com.hybristools.index.store

import com.hybristools.index.db.Database
import com.hybristools.index.model.*
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class BeanStoreTest {

    private lateinit var db: Database
    private lateinit var beanStore: BeanStore
    private lateinit var extensionStore: ExtensionStore

    @BeforeEach
    fun setUp() {
        db = Database.openInMemory()
        beanStore = BeanStore(db)
        extensionStore = ExtensionStore(db)
        extensionStore.insertAll(listOf(
            Extension(name = "core", directory = "/ext/core", loadOrder = 1),
            Extension(name = "commerceservices", directory = "/ext/commerce", loadOrder = 5),
            Extension(name = "acceleratorservices", directory = "/ext/accelerator", loadOrder = 10)
        ))
    }

    @AfterEach
    fun tearDown() {
        db.close()
    }

    // ---- Spring Beans ----

    @Test
    fun `insertBean and findBeanById returns bean from highest load_order extension`() {
        beanStore.insertBeans(listOf(
            SpringBean(id = "cartService", className = "com.core.CartService", extensionName = "core", sourceFile = "spring.xml"),
            SpringBean(id = "cartService", className = "com.commerce.CartService", extensionName = "commerceservices", sourceFile = "spring.xml")
        ))

        val found = beanStore.findBeanById("cartService")
        assertThat(found).isNotNull
        assertThat(found!!.className).isEqualTo("com.commerce.CartService")
        assertThat(found.extensionName).isEqualTo("commerceservices")
    }

    @Test
    fun `findBeanById returns null for missing bean`() {
        assertThat(beanStore.findBeanById("nonexistent")).isNull()
    }

    @Test
    fun `findBeansByClass returns all beans with given class`() {
        beanStore.insertBeans(listOf(
            SpringBean(id = "bean1", className = "com.MyService", extensionName = "core", sourceFile = "spring.xml"),
            SpringBean(id = "bean2", className = "com.MyService", extensionName = "commerceservices", sourceFile = "spring.xml"),
            SpringBean(id = "bean3", className = "com.OtherService", extensionName = "core", sourceFile = "spring.xml")
        ))

        val found = beanStore.findBeansByClass("com.MyService")
        assertThat(found).hasSize(2)
        assertThat(found.map { it.id }).containsExactlyInAnyOrder("bean1", "bean2")
    }

    @Test
    fun `findAllBeans returns all beans`() {
        beanStore.insertBeans(listOf(
            SpringBean(id = "bean1", extensionName = "core", sourceFile = "spring.xml"),
            SpringBean(id = "bean2", extensionName = "core", sourceFile = "spring.xml")
        ))

        assertThat(beanStore.findAllBeans()).hasSize(2)
    }

    // ---- Properties ----

    @Test
    fun `insertProperties and findPropertiesByBean`() {
        beanStore.insertBean(SpringBean(id = "cartService", extensionName = "core", sourceFile = "spring.xml"))
        beanStore.insertProperties(listOf(
            BeanProperty(beanId = "cartService", propertyName = "modelService", ref = "modelService", extensionName = "core", sourceFile = "spring.xml"),
            BeanProperty(beanId = "cartService", propertyName = "timeout", value = "3000", extensionName = "core", sourceFile = "spring.xml")
        ))

        val props = beanStore.findPropertiesByBean("cartService")
        assertThat(props).hasSize(2)
        assertThat(props.map { it.propertyName }).containsExactlyInAnyOrder("modelService", "timeout")

        val refProp = props.find { it.propertyName == "modelService" }!!
        assertThat(refProp.ref).isEqualTo("modelService")

        val valueProp = props.find { it.propertyName == "timeout" }!!
        assertThat(valueProp.value).isEqualTo("3000")
    }

    // ---- Aliases ----

    @Test
    fun `insertAliases and findAliasesByName`() {
        beanStore.insertAliases(listOf(
            BeanAlias(aliasName = "cartService", targetBean = "defaultCartService", extensionName = "core", sourceFile = "spring.xml", loadOrder = 1),
            BeanAlias(aliasName = "cartService", targetBean = "customCartService", extensionName = "commerceservices", sourceFile = "spring.xml", loadOrder = 5)
        ))

        val aliases = beanStore.findAliasesByName("cartService")
        assertThat(aliases).hasSize(2)
    }

    @Test
    fun `findAliasChain follows alias chain`() {
        // alias1 -> alias2 -> realBean
        beanStore.insertAliases(listOf(
            BeanAlias(aliasName = "cartFacade", targetBean = "defaultCartFacade", extensionName = "core", sourceFile = "spring.xml", loadOrder = 1),
            BeanAlias(aliasName = "defaultCartFacade", targetBean = "acceleratorCartFacade", extensionName = "commerceservices", sourceFile = "spring.xml", loadOrder = 5)
        ))

        val chain = beanStore.findAliasChain("cartFacade")
        assertThat(chain).hasSize(2)
        assertThat(chain[0].aliasName).isEqualTo("cartFacade")
        assertThat(chain[0].targetBean).isEqualTo("defaultCartFacade")
        assertThat(chain[1].aliasName).isEqualTo("defaultCartFacade")
        assertThat(chain[1].targetBean).isEqualTo("acceleratorCartFacade")
    }

    @Test
    fun `findAliasChain returns empty when not an alias`() {
        beanStore.insertBean(SpringBean(id = "realBean", extensionName = "core", sourceFile = "spring.xml"))
        val chain = beanStore.findAliasChain("realBean")
        assertThat(chain).isEmpty()
    }

    @Test
    fun `resolveBean follows alias chain to final bean`() {
        beanStore.insertBean(SpringBean(id = "acceleratorCartFacade", className = "com.AcceleratorCartFacade", extensionName = "acceleratorservices", sourceFile = "spring.xml"))
        beanStore.insertAliases(listOf(
            BeanAlias(aliasName = "cartFacade", targetBean = "defaultCartFacade", extensionName = "core", sourceFile = "spring.xml", loadOrder = 1),
            BeanAlias(aliasName = "defaultCartFacade", targetBean = "acceleratorCartFacade", extensionName = "commerceservices", sourceFile = "spring.xml", loadOrder = 5)
        ))

        val resolved = beanStore.resolveBean("cartFacade")
        assertThat(resolved).isNotNull
        assertThat(resolved!!.id).isEqualTo("acceleratorCartFacade")
        assertThat(resolved.className).isEqualTo("com.AcceleratorCartFacade")
    }

    @Test
    fun `resolveBean returns bean directly when not an alias`() {
        beanStore.insertBean(SpringBean(id = "myBean", className = "com.MyBean", extensionName = "core", sourceFile = "spring.xml"))

        val resolved = beanStore.resolveBean("myBean")
        assertThat(resolved).isNotNull
        assertThat(resolved!!.id).isEqualTo("myBean")
    }

    @Test
    fun `resolveBean returns null when alias chain leads to missing bean`() {
        beanStore.insertAliases(listOf(
            BeanAlias(aliasName = "myAlias", targetBean = "missingBean", extensionName = "core", sourceFile = "spring.xml", loadOrder = 1)
        ))

        val resolved = beanStore.resolveBean("myAlias")
        assertThat(resolved).isNull()
    }

    // ---- Bean Definitions ----

    @Test
    fun `insertBeanDefinition returns generated id`() {
        val id = beanStore.insertBeanDefinition(BeanDefinition(
            className = "com.hybris.CartData",
            type = "bean",
            extensionName = "commerceservices",
            description = "Cart DTO"
        ))
        assertThat(id).isGreaterThan(0)
    }

    @Test
    fun `findBeanDefinitionByClass`() {
        beanStore.insertBeanDefinition(BeanDefinition(className = "com.hybris.CartData", extensionName = "core"))

        val found = beanStore.findBeanDefinitionByClass("com.hybris.CartData")
        assertThat(found).isNotNull
        assertThat(found!!.className).isEqualTo("com.hybris.CartData")
    }

    @Test
    fun `findBeanDefinitionsByType`() {
        beanStore.insertBeanDefinitions(listOf(
            BeanDefinition(className = "com.CartData", type = "bean", extensionName = "core"),
            BeanDefinition(className = "com.OrderEvent", type = "event", extensionName = "core"),
            BeanDefinition(className = "com.StatusEnum", type = "enum", extensionName = "core"),
            BeanDefinition(className = "com.ProductData", type = "bean", extensionName = "commerceservices")
        ))

        val beans = beanStore.findBeanDefinitionsByType("bean")
        assertThat(beans).hasSize(2)

        val events = beanStore.findBeanDefinitionsByType("event")
        assertThat(events).hasSize(1)
    }

    @Test
    fun `findAllBeanDefinitions`() {
        beanStore.insertBeanDefinitions(listOf(
            BeanDefinition(className = "com.A", extensionName = "core"),
            BeanDefinition(className = "com.B", extensionName = "core")
        ))

        assertThat(beanStore.findAllBeanDefinitions()).hasSize(2)
    }

    // ---- Bean Definition Properties ----

    @Test
    fun `insertBeanDefinitionProperties and findBeanDefinitionProperties`() {
        val defId = beanStore.insertBeanDefinition(BeanDefinition(className = "com.CartData", extensionName = "core"))
        beanStore.insertBeanDefinitionProperties(listOf(
            BeanDefinitionProperty(beanDefinitionId = defId, name = "code", type = "java.lang.String", description = "Cart code"),
            BeanDefinitionProperty(beanDefinitionId = defId, name = "totalPrice", type = "java.math.BigDecimal", equals = true)
        ))

        val props = beanStore.findBeanDefinitionProperties(defId)
        assertThat(props).hasSize(2)
        assertThat(props.map { it.name }).containsExactlyInAnyOrder("code", "totalPrice")

        val equalsProp = props.find { it.name == "totalPrice" }!!
        assertThat(equalsProp.equals).isTrue()
    }

    // ---- Bulk operations ----

    @Test
    fun `deleteAll removes all bean data`() {
        beanStore.insertBean(SpringBean(id = "bean1", extensionName = "core", sourceFile = "spring.xml"))
        beanStore.insertAliases(listOf(BeanAlias(aliasName = "a", targetBean = "bean1", extensionName = "core", sourceFile = "spring.xml")))
        beanStore.insertBeanDefinition(BeanDefinition(className = "com.X", extensionName = "core"))

        beanStore.deleteAll()
        assertThat(beanStore.countBeans()).isEqualTo(0)
        assertThat(beanStore.countAliases()).isEqualTo(0)
        assertThat(beanStore.countBeanDefinitions()).isEqualTo(0)
    }

    @Test
    fun `count methods`() {
        assertThat(beanStore.countBeans()).isEqualTo(0)
        assertThat(beanStore.countAliases()).isEqualTo(0)
        assertThat(beanStore.countBeanDefinitions()).isEqualTo(0)

        beanStore.insertBeans(listOf(
            SpringBean(id = "b1", extensionName = "core", sourceFile = "s.xml"),
            SpringBean(id = "b2", extensionName = "core", sourceFile = "s.xml")
        ))
        beanStore.insertAliases(listOf(
            BeanAlias(aliasName = "a1", targetBean = "b1", extensionName = "core", sourceFile = "s.xml")
        ))
        beanStore.insertBeanDefinition(BeanDefinition(className = "com.X", extensionName = "core"))

        assertThat(beanStore.countBeans()).isEqualTo(2)
        assertThat(beanStore.countAliases()).isEqualTo(1)
        assertThat(beanStore.countBeanDefinitions()).isEqualTo(1)
    }
}
