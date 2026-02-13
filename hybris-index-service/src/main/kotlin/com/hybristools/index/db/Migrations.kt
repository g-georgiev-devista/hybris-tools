package com.hybristools.index.db

import mu.KotlinLogging

private val logger = KotlinLogging.logger {}

object Migrations {

    private const val CURRENT_VERSION = 2

    fun run(db: Database) {
        ensureMetaTable(db)
        val currentVersion = getVersion(db)
        if (currentVersion < CURRENT_VERSION) {
            logger.info { "Running migrations from version $currentVersion to $CURRENT_VERSION" }
            if (currentVersion < 1) migrateV1(db)
            if (currentVersion < 2) migrateV2(db)
            setVersion(db, CURRENT_VERSION)
        }
    }

    private fun ensureMetaTable(db: Database) {
        db.connection.createStatement().use {
            it.execute("""
                CREATE TABLE IF NOT EXISTS schema_meta (
                    key TEXT PRIMARY KEY,
                    value TEXT NOT NULL
                )
            """)
        }
    }

    private fun getVersion(db: Database): Int {
        return try {
            db.connection.prepareStatement("SELECT value FROM schema_meta WHERE key = 'version'").use { stmt ->
                val rs = stmt.executeQuery()
                if (rs.next()) rs.getString("value").toInt() else 0
            }
        } catch (e: Exception) {
            0
        }
    }

    private fun setVersion(db: Database, version: Int) {
        db.connection.prepareStatement(
            "INSERT OR REPLACE INTO schema_meta (key, value) VALUES ('version', ?)"
        ).use { stmt ->
            stmt.setString(1, version.toString())
            stmt.executeUpdate()
        }
    }

    private fun migrateV1(db: Database) {
        val statements = splitStatements(V1_SCHEMA)
        db.connection.createStatement().use { stmt ->
            for (sql in statements) {
                stmt.execute(sql)
            }
        }
        logger.info { "Migration V1 complete: ${statements.size} statements executed" }
    }

    /**
     * Split SQL text into individual statements, correctly handling
     * CREATE TRIGGER blocks that contain semicolons inside BEGIN...END.
     */
    private fun splitStatements(sql: String): List<String> {
        val results = mutableListOf<String>()
        val current = StringBuilder()
        var inTrigger = false

        for (line in sql.lines()) {
            val trimmed = line.trim()
            // Skip empty lines and comments
            if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                current.append(line).append("\n")
                continue
            }

            if (trimmed.uppercase().let { it.startsWith("CREATE TRIGGER") }) {
                inTrigger = true
            }

            current.append(line).append("\n")

            if (inTrigger) {
                if (trimmed.uppercase() == "END;") {
                    results.add(current.toString().trim().removeSuffix(";"))
                    current.clear()
                    inTrigger = false
                }
            } else if (trimmed.endsWith(";")) {
                val stmt = current.toString().trim().removeSuffix(";").trim()
                if (stmt.isNotEmpty()) {
                    results.add(stmt)
                }
                current.clear()
            }
        }

        // Handle any remaining content
        val remaining = current.toString().trim().removeSuffix(";").trim()
        if (remaining.isNotEmpty()) {
            results.add(remaining)
        }

        return results
    }

    private fun migrateV2(db: Database) {
        val statements = splitStatements(V2_SCHEMA)
        db.connection.createStatement().use { stmt ->
            for (sql in statements) {
                stmt.execute(sql)
            }
        }
        logger.info { "Migration V2 complete: ${statements.size} statements executed" }
    }

    private val V2_SCHEMA = """
        -- Source files content for Find Anywhere
        CREATE TABLE IF NOT EXISTS source_files (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            file_path TEXT NOT NULL,
            relative_path TEXT NOT NULL,
            extension_name TEXT,
            file_type TEXT NOT NULL,
            content TEXT NOT NULL,
            line_count INTEGER NOT NULL DEFAULT 0,
            size_bytes INTEGER NOT NULL DEFAULT 0
        );
        CREATE INDEX IF NOT EXISTS idx_source_files_path ON source_files(file_path);
        CREATE INDEX IF NOT EXISTS idx_source_files_ext ON source_files(extension_name);
        CREATE INDEX IF NOT EXISTS idx_source_files_type ON source_files(file_type);

        -- FTS5 for file content search (Find Anywhere)
        CREATE VIRTUAL TABLE IF NOT EXISTS fts_source_files USING fts5(
            relative_path, content, extension_name, file_type,
            content='source_files', content_rowid='id',
            tokenize='unicode61'
        );

        -- Sync triggers for source_files -> fts_source_files
        CREATE TRIGGER IF NOT EXISTS source_files_ai AFTER INSERT ON source_files BEGIN
            INSERT INTO fts_source_files(rowid, relative_path, content, extension_name, file_type)
            VALUES (new.id, new.relative_path, new.content, new.extension_name, new.file_type);
        END;
        CREATE TRIGGER IF NOT EXISTS source_files_ad AFTER DELETE ON source_files BEGIN
            INSERT INTO fts_source_files(fts_source_files, rowid, relative_path, content, extension_name, file_type)
            VALUES ('delete', old.id, old.relative_path, old.content, old.extension_name, old.file_type);
        END;
        CREATE TRIGGER IF NOT EXISTS source_files_au AFTER UPDATE ON source_files BEGIN
            INSERT INTO fts_source_files(fts_source_files, rowid, relative_path, content, extension_name, file_type)
            VALUES ('delete', old.id, old.relative_path, old.content, old.extension_name, old.file_type);
            INSERT INTO fts_source_files(rowid, relative_path, content, extension_name, file_type)
            VALUES (new.id, new.relative_path, new.content, new.extension_name, new.file_type);
        END;
    """.trimIndent()

    private val V1_SCHEMA = """
        -- Extensions
        CREATE TABLE IF NOT EXISTS extensions (
            name TEXT PRIMARY KEY,
            directory TEXT NOT NULL,
            core_module INTEGER NOT NULL DEFAULT 0,
            web_module INTEGER NOT NULL DEFAULT 0,
            requires_extension TEXT,  -- comma-separated dependency names
            load_order INTEGER NOT NULL DEFAULT 0,
            version TEXT,
            classprefix TEXT,
            is_platform INTEGER NOT NULL DEFAULT 0
        );
        CREATE INDEX IF NOT EXISTS idx_extensions_load_order ON extensions(load_order);

        -- Item Types
        CREATE TABLE IF NOT EXISTS item_types (
            code TEXT NOT NULL,
            extends_type TEXT,
            jalo_class TEXT,
            deployment_table TEXT,
            deployment_typecode INTEGER,
            abstract INTEGER NOT NULL DEFAULT 0,
            singleton INTEGER NOT NULL DEFAULT 0,
            jalo_only INTEGER NOT NULL DEFAULT 0,
            autocreate INTEGER NOT NULL DEFAULT 1,
            generate INTEGER NOT NULL DEFAULT 1,
            extension_name TEXT NOT NULL,
            description TEXT,
            PRIMARY KEY (code, extension_name),
            FOREIGN KEY (extension_name) REFERENCES extensions(name)
        );
        CREATE INDEX IF NOT EXISTS idx_item_types_code ON item_types(code);
        CREATE INDEX IF NOT EXISTS idx_item_types_extends ON item_types(extends_type);

        -- Type Attributes
        CREATE TABLE IF NOT EXISTS type_attributes (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            type_code TEXT NOT NULL,
            qualifier TEXT NOT NULL,
            attribute_type TEXT NOT NULL,
            persistence_type TEXT,
            database_column TEXT,
            mandatory INTEGER NOT NULL DEFAULT 0,
            unique_attr INTEGER NOT NULL DEFAULT 0,
            initial INTEGER NOT NULL DEFAULT 0,
            read_attr INTEGER NOT NULL DEFAULT 1,
            write_attr INTEGER NOT NULL DEFAULT 1,
            search_attr INTEGER NOT NULL DEFAULT 0,
            removable INTEGER NOT NULL DEFAULT 1,
            partof INTEGER NOT NULL DEFAULT 0,
            localized INTEGER NOT NULL DEFAULT 0,
            default_value TEXT,
            description TEXT,
            extension_name TEXT NOT NULL,
            FOREIGN KEY (extension_name) REFERENCES extensions(name)
        );
        CREATE INDEX IF NOT EXISTS idx_type_attributes_type ON type_attributes(type_code);
        CREATE INDEX IF NOT EXISTS idx_type_attributes_qualifier ON type_attributes(qualifier);

        -- Enum Types
        CREATE TABLE IF NOT EXISTS enum_types (
            code TEXT NOT NULL,
            dynamic INTEGER NOT NULL DEFAULT 0,
            autocreate INTEGER NOT NULL DEFAULT 1,
            generate INTEGER NOT NULL DEFAULT 1,
            jalo_class TEXT,
            extension_name TEXT NOT NULL,
            description TEXT,
            PRIMARY KEY (code, extension_name),
            FOREIGN KEY (extension_name) REFERENCES extensions(name)
        );
        CREATE INDEX IF NOT EXISTS idx_enum_types_code ON enum_types(code);

        -- Enum Values
        CREATE TABLE IF NOT EXISTS enum_values (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            enum_code TEXT NOT NULL,
            code TEXT NOT NULL,
            extension_name TEXT NOT NULL,
            FOREIGN KEY (extension_name) REFERENCES extensions(name)
        );
        CREATE INDEX IF NOT EXISTS idx_enum_values_enum ON enum_values(enum_code);

        -- Relations
        CREATE TABLE IF NOT EXISTS relations (
            code TEXT NOT NULL,
            source_type TEXT NOT NULL,
            source_cardinality TEXT NOT NULL,
            source_qualifier TEXT,
            source_ordered INTEGER NOT NULL DEFAULT 0,
            source_navigable INTEGER NOT NULL DEFAULT 1,
            target_type TEXT NOT NULL,
            target_cardinality TEXT NOT NULL,
            target_qualifier TEXT,
            target_ordered INTEGER NOT NULL DEFAULT 0,
            target_navigable INTEGER NOT NULL DEFAULT 1,
            deployment_table TEXT,
            deployment_typecode INTEGER,
            localized INTEGER NOT NULL DEFAULT 0,
            autocreate INTEGER NOT NULL DEFAULT 1,
            extension_name TEXT NOT NULL,
            description TEXT,
            PRIMARY KEY (code, extension_name),
            FOREIGN KEY (extension_name) REFERENCES extensions(name)
        );
        CREATE INDEX IF NOT EXISTS idx_relations_source ON relations(source_type);
        CREATE INDEX IF NOT EXISTS idx_relations_target ON relations(target_type);

        -- Collection Types
        CREATE TABLE IF NOT EXISTS collection_types (
            code TEXT NOT NULL,
            element_type TEXT NOT NULL,
            autocreate INTEGER NOT NULL DEFAULT 1,
            generate INTEGER NOT NULL DEFAULT 0,
            type TEXT NOT NULL DEFAULT 'collection',
            extension_name TEXT NOT NULL,
            PRIMARY KEY (code, extension_name),
            FOREIGN KEY (extension_name) REFERENCES extensions(name)
        );

        -- Map Types
        CREATE TABLE IF NOT EXISTS map_types (
            code TEXT NOT NULL,
            argument_type TEXT NOT NULL,
            return_type TEXT NOT NULL,
            autocreate INTEGER NOT NULL DEFAULT 1,
            generate INTEGER NOT NULL DEFAULT 0,
            extension_name TEXT NOT NULL,
            PRIMARY KEY (code, extension_name),
            FOREIGN KEY (extension_name) REFERENCES extensions(name)
        );

        -- Atomic Types
        CREATE TABLE IF NOT EXISTS atomic_types (
            code TEXT NOT NULL,
            java_class TEXT NOT NULL,
            extends_type TEXT,
            autocreate INTEGER NOT NULL DEFAULT 1,
            generate INTEGER NOT NULL DEFAULT 0,
            extension_name TEXT NOT NULL,
            PRIMARY KEY (code, extension_name),
            FOREIGN KEY (extension_name) REFERENCES extensions(name)
        );

        -- Spring Beans
        CREATE TABLE IF NOT EXISTS spring_beans (
            id TEXT NOT NULL,
            class_name TEXT,
            parent_bean TEXT,
            scope TEXT,
            abstract INTEGER NOT NULL DEFAULT 0,
            lazy_init INTEGER NOT NULL DEFAULT 0,
            factory_bean TEXT,
            factory_method TEXT,
            init_method TEXT,
            destroy_method TEXT,
            extension_name TEXT NOT NULL,
            source_file TEXT NOT NULL,
            PRIMARY KEY (id, extension_name, source_file),
            FOREIGN KEY (extension_name) REFERENCES extensions(name)
        );
        CREATE INDEX IF NOT EXISTS idx_spring_beans_id ON spring_beans(id);
        CREATE INDEX IF NOT EXISTS idx_spring_beans_class ON spring_beans(class_name);

        -- Spring Bean Aliases
        CREATE TABLE IF NOT EXISTS spring_bean_aliases (
            alias_name TEXT NOT NULL,
            target_bean TEXT NOT NULL,
            extension_name TEXT NOT NULL,
            source_file TEXT NOT NULL,
            resolved_class TEXT,
            load_order INTEGER NOT NULL DEFAULT 0,
            PRIMARY KEY (alias_name, extension_name, source_file),
            FOREIGN KEY (extension_name) REFERENCES extensions(name)
        );
        CREATE INDEX IF NOT EXISTS idx_spring_bean_aliases_name ON spring_bean_aliases(alias_name);
        CREATE INDEX IF NOT EXISTS idx_spring_bean_aliases_target ON spring_bean_aliases(target_bean);

        -- Spring Bean Properties
        CREATE TABLE IF NOT EXISTS spring_bean_properties (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            bean_id TEXT NOT NULL,
            property_name TEXT NOT NULL,
            value TEXT,
            ref TEXT,
            extension_name TEXT NOT NULL,
            source_file TEXT NOT NULL,
            FOREIGN KEY (extension_name) REFERENCES extensions(name)
        );
        CREATE INDEX IF NOT EXISTS idx_spring_bean_props_bean ON spring_bean_properties(bean_id);

        -- Bean Definitions (from beans.xml - DTOs, events, enums)
        CREATE TABLE IF NOT EXISTS bean_definitions (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            class_name TEXT NOT NULL,
            type TEXT NOT NULL DEFAULT 'bean',
            extends_type TEXT,
            template TEXT,
            description TEXT,
            deprecated_since TEXT,
            extension_name TEXT NOT NULL,
            FOREIGN KEY (extension_name) REFERENCES extensions(name)
        );
        CREATE INDEX IF NOT EXISTS idx_bean_defs_class ON bean_definitions(class_name);
        CREATE INDEX IF NOT EXISTS idx_bean_defs_type ON bean_definitions(type);

        -- Bean Definition Properties
        CREATE TABLE IF NOT EXISTS bean_definition_properties (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            bean_definition_id INTEGER NOT NULL,
            name TEXT NOT NULL,
            type TEXT NOT NULL,
            description TEXT,
            equals_attr INTEGER NOT NULL DEFAULT 0,
            deprecated_since TEXT,
            FOREIGN KEY (bean_definition_id) REFERENCES bean_definitions(id)
        );
        CREATE INDEX IF NOT EXISTS idx_bean_def_props_bean ON bean_definition_properties(bean_definition_id);

        -- FTS5 Virtual Tables
        CREATE VIRTUAL TABLE IF NOT EXISTS fts_types USING fts5(
            code, extends_type, description, extension_name, deployment_table,
            content='item_types', content_rowid='rowid'
        );

        CREATE VIRTUAL TABLE IF NOT EXISTS fts_beans USING fts5(
            id, class_name, parent_bean, extension_name,
            content='spring_beans', content_rowid='rowid'
        );

        CREATE VIRTUAL TABLE IF NOT EXISTS fts_enums USING fts5(
            code, description, extension_name,
            content='enum_types', content_rowid='rowid'
        );

        CREATE VIRTUAL TABLE IF NOT EXISTS fts_bean_definitions USING fts5(
            class_name, type, extends_type, description, extension_name,
            content='bean_definitions', content_rowid='rowid'
        );

        -- Sync Triggers for item_types -> fts_types
        CREATE TRIGGER IF NOT EXISTS item_types_ai AFTER INSERT ON item_types BEGIN
            INSERT INTO fts_types(rowid, code, extends_type, description, extension_name, deployment_table)
            VALUES (new.rowid, new.code, new.extends_type, new.description, new.extension_name, new.deployment_table);
        END;
        CREATE TRIGGER IF NOT EXISTS item_types_ad AFTER DELETE ON item_types BEGIN
            INSERT INTO fts_types(fts_types, rowid, code, extends_type, description, extension_name, deployment_table)
            VALUES ('delete', old.rowid, old.code, old.extends_type, old.description, old.extension_name, old.deployment_table);
        END;
        CREATE TRIGGER IF NOT EXISTS item_types_au AFTER UPDATE ON item_types BEGIN
            INSERT INTO fts_types(fts_types, rowid, code, extends_type, description, extension_name, deployment_table)
            VALUES ('delete', old.rowid, old.code, old.extends_type, old.description, old.extension_name, old.deployment_table);
            INSERT INTO fts_types(rowid, code, extends_type, description, extension_name, deployment_table)
            VALUES (new.rowid, new.code, new.extends_type, new.description, new.extension_name, new.deployment_table);
        END;

        -- Sync Triggers for spring_beans -> fts_beans
        CREATE TRIGGER IF NOT EXISTS spring_beans_ai AFTER INSERT ON spring_beans BEGIN
            INSERT INTO fts_beans(rowid, id, class_name, parent_bean, extension_name)
            VALUES (new.rowid, new.id, new.class_name, new.parent_bean, new.extension_name);
        END;
        CREATE TRIGGER IF NOT EXISTS spring_beans_ad AFTER DELETE ON spring_beans BEGIN
            INSERT INTO fts_beans(fts_beans, rowid, id, class_name, parent_bean, extension_name)
            VALUES ('delete', old.rowid, old.id, old.class_name, old.parent_bean, old.extension_name);
        END;
        CREATE TRIGGER IF NOT EXISTS spring_beans_au AFTER UPDATE ON spring_beans BEGIN
            INSERT INTO fts_beans(fts_beans, rowid, id, class_name, parent_bean, extension_name)
            VALUES ('delete', old.rowid, old.id, old.class_name, old.parent_bean, old.extension_name);
            INSERT INTO fts_beans(rowid, id, class_name, parent_bean, extension_name)
            VALUES (new.rowid, new.id, new.class_name, new.parent_bean, new.extension_name);
        END;

        -- Sync Triggers for enum_types -> fts_enums
        CREATE TRIGGER IF NOT EXISTS enum_types_ai AFTER INSERT ON enum_types BEGIN
            INSERT INTO fts_enums(rowid, code, description, extension_name)
            VALUES (new.rowid, new.code, new.description, new.extension_name);
        END;
        CREATE TRIGGER IF NOT EXISTS enum_types_ad AFTER DELETE ON enum_types BEGIN
            INSERT INTO fts_enums(fts_enums, rowid, code, description, extension_name)
            VALUES ('delete', old.rowid, old.code, old.description, old.extension_name);
        END;
        CREATE TRIGGER IF NOT EXISTS enum_types_au AFTER UPDATE ON enum_types BEGIN
            INSERT INTO fts_enums(fts_enums, rowid, code, description, extension_name)
            VALUES ('delete', old.rowid, old.code, old.description, old.extension_name);
            INSERT INTO fts_enums(rowid, code, description, extension_name)
            VALUES (new.rowid, new.code, new.description, new.extension_name);
        END;

        -- Sync Triggers for bean_definitions -> fts_bean_definitions
        CREATE TRIGGER IF NOT EXISTS bean_defs_ai AFTER INSERT ON bean_definitions BEGIN
            INSERT INTO fts_bean_definitions(rowid, class_name, type, extends_type, description, extension_name)
            VALUES (new.rowid, new.class_name, new.type, new.extends_type, new.description, new.extension_name);
        END;
        CREATE TRIGGER IF NOT EXISTS bean_defs_ad AFTER DELETE ON bean_definitions BEGIN
            INSERT INTO fts_bean_definitions(fts_bean_definitions, rowid, class_name, type, extends_type, description, extension_name)
            VALUES ('delete', old.rowid, old.class_name, old.type, old.extends_type, old.description, old.extension_name);
        END;
        CREATE TRIGGER IF NOT EXISTS bean_defs_au AFTER UPDATE ON bean_definitions BEGIN
            INSERT INTO fts_bean_definitions(fts_bean_definitions, rowid, class_name, type, extends_type, description, extension_name)
            VALUES ('delete', old.rowid, old.class_name, old.type, old.extends_type, old.description, old.extension_name);
            INSERT INTO fts_bean_definitions(rowid, class_name, type, extends_type, description, extension_name)
            VALUES (new.rowid, new.class_name, new.type, new.extends_type, new.description, new.extension_name);
        END;

        -- Index build metadata
        CREATE TABLE IF NOT EXISTS index_meta (
            key TEXT PRIMARY KEY,
            value TEXT NOT NULL
        )
    """.trimIndent()
}
