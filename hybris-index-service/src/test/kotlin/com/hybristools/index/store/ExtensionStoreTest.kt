package com.hybristools.index.store

import com.hybristools.index.db.Database
import com.hybristools.index.model.Extension
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class ExtensionStoreTest {

    private lateinit var db: Database
    private lateinit var store: ExtensionStore

    @BeforeEach
    fun setUp() {
        db = Database.openInMemory()
        store = ExtensionStore(db)
    }

    @AfterEach
    fun tearDown() {
        db.close()
    }

    @Test
    fun `insert and findByName returns extension`() {
        val ext = Extension(
            name = "core",
            directory = "/hybris/bin/platform/ext/core",
            coreModule = true,
            loadOrder = 1,
            isPlatform = true
        )
        store.insert(ext)

        val found = store.findByName("core")
        assertThat(found).isNotNull
        assertThat(found!!.name).isEqualTo("core")
        assertThat(found.directory).isEqualTo("/hybris/bin/platform/ext/core")
        assertThat(found.coreModule).isTrue()
        assertThat(found.isPlatform).isTrue()
        assertThat(found.loadOrder).isEqualTo(1)
    }

    @Test
    fun `findByName returns null for missing extension`() {
        assertThat(store.findByName("nonexistent")).isNull()
    }

    @Test
    fun `insertAll and findAll returns all extensions ordered by load_order`() {
        val extensions = listOf(
            Extension(name = "catalog", directory = "/ext/catalog", loadOrder = 3),
            Extension(name = "core", directory = "/ext/core", loadOrder = 1, isPlatform = true),
            Extension(name = "commerceservices", directory = "/ext/commerce", loadOrder = 5, requiresExtension = listOf("core", "catalog"))
        )
        store.insertAll(extensions)

        val all = store.findAll()
        assertThat(all).hasSize(3)
        assertThat(all[0].name).isEqualTo("core")
        assertThat(all[1].name).isEqualTo("catalog")
        assertThat(all[2].name).isEqualTo("commerceservices")
    }

    @Test
    fun `findDependencies returns direct dependencies`() {
        val extensions = listOf(
            Extension(name = "core", directory = "/ext/core", loadOrder = 1),
            Extension(name = "catalog", directory = "/ext/catalog", loadOrder = 2),
            Extension(name = "commerceservices", directory = "/ext/commerce", loadOrder = 3, requiresExtension = listOf("core", "catalog"))
        )
        store.insertAll(extensions)

        val deps = store.findDependencies("commerceservices")
        assertThat(deps).hasSize(2)
        assertThat(deps.map { it.name }).containsExactlyInAnyOrder("core", "catalog")
    }

    @Test
    fun `findDependencies returns empty for extension with no deps`() {
        store.insert(Extension(name = "core", directory = "/ext/core"))
        val deps = store.findDependencies("core")
        assertThat(deps).isEmpty()
    }

    @Test
    fun `findDependencies returns empty for missing extension`() {
        assertThat(store.findDependencies("nonexistent")).isEmpty()
    }

    @Test
    fun `findDependents returns extensions that depend on given extension`() {
        val extensions = listOf(
            Extension(name = "core", directory = "/ext/core", loadOrder = 1),
            Extension(name = "catalog", directory = "/ext/catalog", loadOrder = 2, requiresExtension = listOf("core")),
            Extension(name = "commerceservices", directory = "/ext/commerce", loadOrder = 3, requiresExtension = listOf("core", "catalog")),
            Extension(name = "standalone", directory = "/ext/standalone", loadOrder = 4)
        )
        store.insertAll(extensions)

        val dependents = store.findDependents("core")
        assertThat(dependents).hasSize(2)
        assertThat(dependents.map { it.name }).containsExactlyInAnyOrder("catalog", "commerceservices")
    }

    @Test
    fun `findDependents returns empty when no extension depends on given`() {
        store.insert(Extension(name = "core", directory = "/ext/core"))
        assertThat(store.findDependents("core")).isEmpty()
    }

    @Test
    fun `deleteAll removes all extensions`() {
        store.insertAll(listOf(
            Extension(name = "core", directory = "/ext/core"),
            Extension(name = "catalog", directory = "/ext/catalog")
        ))
        assertThat(store.count()).isEqualTo(2)

        store.deleteAll()
        assertThat(store.count()).isEqualTo(0)
        assertThat(store.findAll()).isEmpty()
    }

    @Test
    fun `count returns correct number`() {
        assertThat(store.count()).isEqualTo(0)
        store.insert(Extension(name = "core", directory = "/ext/core"))
        assertThat(store.count()).isEqualTo(1)
        store.insert(Extension(name = "catalog", directory = "/ext/catalog"))
        assertThat(store.count()).isEqualTo(2)
    }

    @Test
    fun `insert replaces existing extension with same name`() {
        store.insert(Extension(name = "core", directory = "/old/path", loadOrder = 1))
        store.insert(Extension(name = "core", directory = "/new/path", loadOrder = 2))

        assertThat(store.count()).isEqualTo(1)
        val found = store.findByName("core")
        assertThat(found!!.directory).isEqualTo("/new/path")
        assertThat(found.loadOrder).isEqualTo(2)
    }

    @Test
    fun `extension with all fields populated`() {
        val ext = Extension(
            name = "myextension",
            directory = "/custom/ext",
            coreModule = true,
            webModule = true,
            requiresExtension = listOf("core", "catalog"),
            loadOrder = 10,
            version = "2.0",
            classprefix = "My",
            isPlatform = false
        )
        store.insert(ext)

        val found = store.findByName("myextension")!!
        assertThat(found.coreModule).isTrue()
        assertThat(found.webModule).isTrue()
        assertThat(found.requiresExtension).containsExactly("core", "catalog")
        assertThat(found.version).isEqualTo("2.0")
        assertThat(found.classprefix).isEqualTo("My")
    }
}
