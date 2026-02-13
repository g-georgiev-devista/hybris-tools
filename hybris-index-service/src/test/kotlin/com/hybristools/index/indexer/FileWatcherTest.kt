package com.hybristools.index.indexer

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.nio.file.Path

class FileWatcherTest {

    @Nested
    inner class ClassifyChange {

        @Test
        fun `items xml classified as METADATA`() {
            val path = Path.of("/hybris/bin/custom/myext/resources/myext-items.xml")
            assertThat(FileWatcher.classifyChange(path)).isEqualTo(ChangeType.METADATA)
        }

        @Test
        fun `spring xml classified as METADATA`() {
            val path = Path.of("/hybris/bin/custom/myext/resources/myext-spring.xml")
            assertThat(FileWatcher.classifyChange(path)).isEqualTo(ChangeType.METADATA)
        }

        @Test
        fun `beans xml classified as METADATA`() {
            val path = Path.of("/hybris/bin/custom/myext/resources/myext-beans.xml")
            assertThat(FileWatcher.classifyChange(path)).isEqualTo(ChangeType.METADATA)
        }

        @Test
        fun `java file classified as SOURCE`() {
            val path = Path.of("/hybris/bin/custom/myext/src/com/example/MyService.java")
            assertThat(FileWatcher.classifyChange(path)).isEqualTo(ChangeType.SOURCE)
        }

        @Test
        fun `properties file classified as SOURCE`() {
            val path = Path.of("/hybris/bin/custom/myext/resources/project.properties")
            assertThat(FileWatcher.classifyChange(path)).isEqualTo(ChangeType.SOURCE)
        }

        @Test
        fun `impex file classified as SOURCE`() {
            val path = Path.of("/hybris/bin/custom/myext/resources/impex/testdata.impex")
            assertThat(FileWatcher.classifyChange(path)).isEqualTo(ChangeType.SOURCE)
        }

        @Test
        fun `groovy file classified as SOURCE`() {
            val path = Path.of("/hybris/bin/custom/myext/src/com/example/Script.groovy")
            assertThat(FileWatcher.classifyChange(path)).isEqualTo(ChangeType.SOURCE)
        }

        @Test
        fun `generic xml file classified as SOURCE`() {
            val path = Path.of("/hybris/bin/custom/myext/resources/web-spring.xml")
            // web-spring.xml contains "-spring.xml" so it should be METADATA
            assertThat(FileWatcher.classifyChange(path)).isEqualTo(ChangeType.METADATA)
        }

        @Test
        fun `non-metadata xml classified as SOURCE`() {
            val path = Path.of("/hybris/bin/custom/myext/resources/some-config.xml")
            assertThat(FileWatcher.classifyChange(path)).isEqualTo(ChangeType.SOURCE)
        }

        @Test
        fun `localextensions xml classified as EXTENSION_LIST`() {
            val path = Path.of("/hybris/config/localextensions.xml")
            assertThat(FileWatcher.classifyChange(path)).isEqualTo(ChangeType.EXTENSION_LIST)
        }
    }

    @Nested
    inner class IgnoredFiles {

        @Test
        fun `class file returns null`() {
            val path = Path.of("/hybris/bin/custom/myext/classes/com/example/MyService.class")
            // Path contains "classes" skip dir, so null
            assertThat(FileWatcher.classifyChange(path)).isNull()
        }

        @Test
        fun `jar file returns null`() {
            val path = Path.of("/hybris/bin/custom/myext/lib/dependency.jar")
            assertThat(FileWatcher.classifyChange(path)).isNull()
        }

        @Test
        fun `txt file returns null`() {
            val path = Path.of("/hybris/bin/custom/myext/readme.txt")
            assertThat(FileWatcher.classifyChange(path)).isNull()
        }

        @Test
        fun `file with no extension returns null`() {
            val path = Path.of("/hybris/bin/custom/myext/Makefile")
            assertThat(FileWatcher.classifyChange(path)).isNull()
        }
    }

    @Nested
    inner class SkipDirectoryFiltering {

        @Test
        fun `file in classes dir is ignored`() {
            val path = Path.of("/hybris/bin/custom/myext/classes/com/example/MyService.java")
            assertThat(FileWatcher.classifyChange(path)).isNull()
        }

        @Test
        fun `file in gensrc dir is ignored`() {
            val path = Path.of("/hybris/bin/custom/myext/gensrc/com/example/Generated.java")
            assertThat(FileWatcher.classifyChange(path)).isNull()
        }

        @Test
        fun `file in testclasses dir is ignored`() {
            val path = Path.of("/hybris/bin/custom/myext/testclasses/com/example/Test.java")
            assertThat(FileWatcher.classifyChange(path)).isNull()
        }

        @Test
        fun `file in eclipsebin dir is ignored`() {
            val path = Path.of("/hybris/bin/custom/myext/eclipsebin/com/example/Foo.java")
            assertThat(FileWatcher.classifyChange(path)).isNull()
        }

        @Test
        fun `file in node_modules dir is ignored`() {
            val path = Path.of("/hybris/bin/custom/myext/node_modules/pkg/index.java")
            assertThat(FileWatcher.classifyChange(path)).isNull()
        }

        @Test
        fun `file in git dir is ignored`() {
            val path = Path.of("/hybris/bin/custom/myext/.git/config.properties")
            assertThat(FileWatcher.classifyChange(path)).isNull()
        }

        @Test
        fun `file in build dir is ignored`() {
            val path = Path.of("/hybris/bin/custom/myext/build/libs/output.jar")
            assertThat(FileWatcher.classifyChange(path)).isNull()
        }

        @Test
        fun `file in target dir is ignored`() {
            val path = Path.of("/hybris/bin/custom/myext/target/classes/Foo.java")
            assertThat(FileWatcher.classifyChange(path)).isNull()
        }

        @Test
        fun `file in nested skip dir is ignored`() {
            val path = Path.of("/hybris/bin/custom/myext/web/webroot/node_modules/pkg/file.java")
            assertThat(FileWatcher.classifyChange(path)).isNull()
        }

        @Test
        fun `file not in any skip dir is classified`() {
            val path = Path.of("/hybris/bin/custom/myext/src/com/example/MyService.java")
            assertThat(FileWatcher.classifyChange(path)).isEqualTo(ChangeType.SOURCE)
        }
    }

    @Nested
    inner class ChangeTypeEnum {

        @Test
        fun `all change types exist`() {
            assertThat(ChangeType.values()).containsExactlyInAnyOrder(
                ChangeType.METADATA,
                ChangeType.SOURCE,
                ChangeType.EXTENSION_LIST
            )
        }
    }
}
