package com.hybristools.index.store

import com.hybristools.index.db.Database
import com.hybristools.index.model.Extension
import com.hybristools.index.model.SourceFileRecord
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class FileContentStoreTest {

    private lateinit var db: Database
    private lateinit var store: FileContentStore
    private lateinit var extensionStore: ExtensionStore

    @BeforeEach
    fun setUp() {
        db = Database.openInMemory()
        store = FileContentStore(db)
        extensionStore = ExtensionStore(db)

        extensionStore.insertAll(listOf(
            Extension(name = "myext", directory = "/ext/myext", loadOrder = 1),
            Extension(name = "otherext", directory = "/ext/otherext", loadOrder = 2)
        ))
    }

    @AfterEach
    fun tearDown() {
        db.close()
    }

    @Test
    fun `insertBatch and count`() {
        store.insertBatch(listOf(
            sourceFile("/ext/myext/src/Foo.java", "src/Foo.java", "myext", "java", "public class Foo {}"),
            sourceFile("/ext/myext/src/Bar.java", "src/Bar.java", "myext", "java", "public class Bar {}")
        ))
        assertThat(store.count()).isEqualTo(2)
    }

    @Test
    fun `deleteAll removes all records`() {
        store.insertBatch(listOf(
            sourceFile("/ext/myext/src/Foo.java", "src/Foo.java", "myext", "java", "public class Foo {}")
        ))
        assertThat(store.count()).isEqualTo(1)
        store.deleteAll()
        assertThat(store.count()).isEqualTo(0)
    }

    @Test
    fun `search finds files by content`() {
        store.insertBatch(listOf(
            sourceFile("/ext/myext/src/CartService.java", "src/CartService.java", "myext", "java",
                "package com.myext;\npublic class CartService {\n    // cart logic\n}"),
            sourceFile("/ext/myext/src/OrderService.java", "src/OrderService.java", "myext", "java",
                "package com.myext;\npublic class OrderService {\n    // order logic\n}")
        ))

        val results = store.search("CartService")
        assertThat(results).hasSize(1)
        assertThat(results[0].relativePath).isEqualTo("src/CartService.java")
        assertThat(results[0].extensionName).isEqualTo("myext")
        assertThat(results[0].fileType).isEqualTo("java")
    }

    @Test
    fun `search with file type filter`() {
        store.insertBatch(listOf(
            sourceFile("/ext/myext/src/Cart.java", "src/Cart.java", "myext", "java", "cart code here"),
            sourceFile("/ext/myext/resources/cart.xml", "resources/cart.xml", "myext", "xml", "cart config here")
        ))

        val javaResults = store.search("cart", fileType = "java")
        assertThat(javaResults).hasSize(1)
        assertThat(javaResults[0].fileType).isEqualTo("java")

        val xmlResults = store.search("cart", fileType = "xml")
        assertThat(xmlResults).hasSize(1)
        assertThat(xmlResults[0].fileType).isEqualTo("xml")
    }

    @Test
    fun `search with extension name filter`() {
        store.insertBatch(listOf(
            sourceFile("/ext/myext/src/Svc.java", "src/Svc.java", "myext", "java", "shared code logic"),
            sourceFile("/ext/otherext/src/Svc.java", "src/Svc.java", "otherext", "java", "shared code logic")
        ))

        val results = store.search("shared", extensionName = "myext")
        assertThat(results).hasSize(1)
        assertThat(results[0].extensionName).isEqualTo("myext")
    }

    @Test
    fun `search returns accurate line numbers`() {
        val content = """line one
line two with target
line three
line four with target again
line five"""
        store.insertBatch(listOf(
            sourceFile("/ext/myext/src/Test.java", "src/Test.java", "myext", "java", content)
        ))

        val results = store.search("target")
        assertThat(results).hasSize(1)
        assertThat(results[0].matches).hasSize(2)
        assertThat(results[0].matches[0].lineNumber).isEqualTo(2)
        assertThat(results[0].matches[0].lineContent).isEqualTo("line two with target")
        assertThat(results[0].matches[1].lineNumber).isEqualTo(4)
        assertThat(results[0].matches[1].lineContent).isEqualTo("line four with target again")
    }

    @Test
    fun `search with empty query returns empty`() {
        store.insertBatch(listOf(
            sourceFile("/ext/myext/src/Foo.java", "src/Foo.java", "myext", "java", "some content")
        ))
        assertThat(store.search("")).isEmpty()
        assertThat(store.search("   ")).isEmpty()
    }

    @Test
    fun `search respects limit`() {
        val files = (1..20).map { i ->
            sourceFile("/ext/myext/src/File$i.java", "src/File$i.java", "myext", "java", "common keyword in file $i")
        }
        store.insertBatch(files)

        val results = store.search("common", limit = 5)
        assertThat(results).hasSizeLessThanOrEqualTo(5)
    }

    @Test
    fun `getFileContent returns content for existing file`() {
        store.insertBatch(listOf(
            sourceFile("/ext/myext/src/Foo.java", "src/Foo.java", "myext", "java", "public class Foo {}")
        ))
        val content = store.getFileContent("/ext/myext/src/Foo.java")
        assertThat(content).isEqualTo("public class Foo {}")
    }

    @Test
    fun `getFileContent returns null for non-existing file`() {
        assertThat(store.getFileContent("/nonexistent")).isNull()
    }

    @Test
    fun `search is case insensitive for line matching`() {
        store.insertBatch(listOf(
            sourceFile("/ext/myext/src/Foo.java", "src/Foo.java", "myext", "java",
                "public class SureFitService {\n    // surefit logic\n}")
        ))

        val results = store.search("surefit")
        assertThat(results).hasSize(1)
        assertThat(results[0].matches).hasSize(2)
    }

    @Test
    fun `search with regex finds pattern matches`() {
        store.insertBatch(listOf(
            sourceFile("/ext/myext/src/CartService.java", "src/CartService.java", "myext", "java",
                "package com.myext;\npublic class CartService extends BaseService {\n    // cart logic\n}"),
            sourceFile("/ext/myext/src/OrderService.java", "src/OrderService.java", "myext", "java",
                "package com.myext;\npublic class OrderService extends BaseService {\n    // order logic\n}")
        ))

        val results = store.search("class.*Service", regex = true)
        assertThat(results).hasSize(2)
        assertThat(results[0].matches).isNotEmpty
        assertThat(results[0].matches[0].lineContent).containsPattern("class.*Service")
    }

    @Test
    fun `search with regex is case insensitive`() {
        store.insertBatch(listOf(
            sourceFile("/ext/myext/src/Foo.java", "src/Foo.java", "myext", "java",
                "public class CARTSERVICE {\n    // logic\n}")
        ))

        val results = store.search("cart.*service", regex = true)
        assertThat(results).hasSize(1)
        assertThat(results[0].matches).hasSize(1)
    }

    @Test
    fun `search with invalid regex returns empty`() {
        store.insertBatch(listOf(
            sourceFile("/ext/myext/src/Foo.java", "src/Foo.java", "myext", "java", "some content")
        ))

        val results = store.search("[invalid", regex = true)
        assertThat(results).isEmpty()
    }

    @Test
    fun `searchFiles finds files by name`() {
        store.insertBatch(listOf(
            sourceFile("/ext/myext/src/CartService.java", "src/CartService.java", "myext", "java", "cart code"),
            sourceFile("/ext/myext/src/OrderService.java", "src/OrderService.java", "myext", "java", "order code")
        ))

        val results = store.searchFiles("CartService")
        assertThat(results).hasSize(1)
        assertThat(results[0].relativePath).isEqualTo("src/CartService.java")
    }

    @Test
    fun `searchFiles with regex`() {
        store.insertBatch(listOf(
            sourceFile("/ext/myext/src/CartService.java", "src/CartService.java", "myext", "java", "cart code"),
            sourceFile("/ext/myext/src/CartDao.java", "src/CartDao.java", "myext", "java", "cart dao"),
            sourceFile("/ext/myext/src/OrderService.java", "src/OrderService.java", "myext", "java", "order code")
        ))

        val results = store.searchFiles("Cart.*\\.java", regex = true)
        assertThat(results).hasSize(2)
        assertThat(results.map { it.relativePath }).containsExactlyInAnyOrder(
            "src/CartService.java", "src/CartDao.java"
        )
    }

    @Test
    fun `searchFiles returns metadata without content`() {
        store.insertBatch(listOf(
            sourceFile("/ext/myext/src/CartService.java", "src/CartService.java", "myext", "java", "cart code here")
        ))

        val results = store.searchFiles("CartService")
        assertThat(results).hasSize(1)
        val file = results[0]
        assertThat(file.filePath).isEqualTo("/ext/myext/src/CartService.java")
        assertThat(file.relativePath).isEqualTo("src/CartService.java")
        assertThat(file.extensionName).isEqualTo("myext")
        assertThat(file.fileType).isEqualTo("java")
        assertThat(file.lineCount).isEqualTo(1)
        assertThat(file.sizeBytes).isGreaterThan(0)
    }

    @Test
    fun `searchFiles respects limit`() {
        val files = (1..20).map { i ->
            sourceFile("/ext/myext/src/Service$i.java", "src/Service$i.java", "myext", "java", "code $i")
        }
        store.insertBatch(files)

        val results = store.searchFiles("Service", limit = 5)
        assertThat(results).hasSize(5)
    }

    @Test
    fun `searchFiles with invalid regex returns empty`() {
        store.insertBatch(listOf(
            sourceFile("/ext/myext/src/Foo.java", "src/Foo.java", "myext", "java", "content")
        ))

        val results = store.searchFiles("[invalid", regex = true)
        assertThat(results).isEmpty()
    }

    private fun sourceFile(
        filePath: String,
        relativePath: String,
        extensionName: String,
        fileType: String,
        content: String
    ) = SourceFileRecord(
        filePath = filePath,
        relativePath = relativePath,
        extensionName = extensionName,
        fileType = fileType,
        content = content,
        lineCount = content.lines().size,
        sizeBytes = content.toByteArray().size.toLong()
    )
}
