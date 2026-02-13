package com.hybristools.index.store

import com.hybristools.index.db.Database
import com.hybristools.index.model.*
import mu.KotlinLogging

private val logger = KotlinLogging.logger {}

class TypeStore(private val db: Database) {

    // ---- Item Types ----

    fun insertItemType(type: ItemType) {
        val sql = """
            INSERT OR REPLACE INTO item_types
            (code, extends_type, jalo_class, deployment_table, deployment_typecode, abstract, singleton, jalo_only, autocreate, generate, extension_name, description)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """
        db.connection.prepareStatement(sql).use { stmt ->
            bindItemType(stmt, type)
            stmt.executeUpdate()
        }
    }

    fun insertItemTypes(types: List<ItemType>) {
        db.transaction { conn ->
            val sql = """
                INSERT OR REPLACE INTO item_types
                (code, extends_type, jalo_class, deployment_table, deployment_typecode, abstract, singleton, jalo_only, autocreate, generate, extension_name, description)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """
            conn.prepareStatement(sql).use { stmt ->
                for (type in types) {
                    bindItemType(stmt, type)
                    stmt.addBatch()
                }
                stmt.executeBatch()
            }
        }
        logger.debug { "Inserted ${types.size} item types" }
    }

    fun findItemTypeByCode(code: String): ItemType? {
        val sql = "SELECT * FROM item_types WHERE code = ? LIMIT 1"
        db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, code)
            val rs = stmt.executeQuery()
            return if (rs.next()) mapItemType(rs) else null
        }
    }

    fun findItemTypesByCode(code: String): List<ItemType> {
        val sql = "SELECT * FROM item_types WHERE code = ?"
        db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, code)
            val rs = stmt.executeQuery()
            val results = mutableListOf<ItemType>()
            while (rs.next()) {
                results.add(mapItemType(rs))
            }
            return results
        }
    }

    fun findAllItemTypes(): List<ItemType> {
        val sql = "SELECT * FROM item_types ORDER BY code"
        db.connection.createStatement().use { stmt ->
            val rs = stmt.executeQuery(sql)
            val results = mutableListOf<ItemType>()
            while (rs.next()) {
                results.add(mapItemType(rs))
            }
            return results
        }
    }

    fun findSubtypes(typeCode: String): List<ItemType> {
        val sql = "SELECT * FROM item_types WHERE extends_type = ?"
        db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, typeCode)
            val rs = stmt.executeQuery()
            val results = mutableListOf<ItemType>()
            while (rs.next()) {
                results.add(mapItemType(rs))
            }
            return results
        }
    }

    fun findTypeHierarchy(typeCode: String): List<ItemType> {
        val hierarchy = mutableListOf<ItemType>()
        var currentCode: String? = typeCode

        while (currentCode != null) {
            val type = findItemTypeByCode(currentCode) ?: break
            hierarchy.add(type)
            currentCode = type.extendsType
        }

        return hierarchy.reversed()  // root to leaf
    }

    // ---- Attributes ----

    fun insertAttribute(attr: TypeAttribute) {
        val sql = """
            INSERT INTO type_attributes
            (type_code, qualifier, attribute_type, persistence_type, database_column, mandatory, unique_attr, initial, read_attr, write_attr, search_attr, removable, partof, localized, default_value, description, extension_name)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """
        db.connection.prepareStatement(sql).use { stmt ->
            bindAttribute(stmt, attr)
            stmt.executeUpdate()
        }
    }

    fun insertAttributes(attrs: List<TypeAttribute>) {
        db.transaction { conn ->
            val sql = """
                INSERT INTO type_attributes
                (type_code, qualifier, attribute_type, persistence_type, database_column, mandatory, unique_attr, initial, read_attr, write_attr, search_attr, removable, partof, localized, default_value, description, extension_name)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """
            conn.prepareStatement(sql).use { stmt ->
                for (attr in attrs) {
                    bindAttribute(stmt, attr)
                    stmt.addBatch()
                }
                stmt.executeBatch()
            }
        }
        logger.debug { "Inserted ${attrs.size} attributes" }
    }

    fun findAttributesByType(typeCode: String): List<TypeAttribute> {
        val sql = "SELECT * FROM type_attributes WHERE type_code = ?"
        db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, typeCode)
            val rs = stmt.executeQuery()
            val results = mutableListOf<TypeAttribute>()
            while (rs.next()) {
                results.add(mapAttribute(rs))
            }
            return results
        }
    }

    fun findInheritedAttributes(typeCode: String): List<TypeAttribute> {
        val hierarchy = findTypeHierarchy(typeCode)
        // Exclude the type itself (last element), collect attributes from ancestors
        val ancestors = if (hierarchy.size > 1) hierarchy.dropLast(1) else emptyList()
        val attrs = mutableListOf<TypeAttribute>()
        for (ancestor in ancestors) {
            attrs.addAll(findAttributesByType(ancestor.code))
        }
        return attrs
    }

    fun findAllAttributes(typeCode: String): List<TypeAttribute> {
        val inherited = findInheritedAttributes(typeCode)
        val own = findAttributesByType(typeCode)
        return inherited + own
    }

    // ---- Enum Types ----

    fun insertEnumType(enum: EnumType) {
        val sql = """
            INSERT OR REPLACE INTO enum_types
            (code, dynamic, autocreate, generate, jalo_class, extension_name, description)
            VALUES (?, ?, ?, ?, ?, ?, ?)
        """
        db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, enum.code)
            stmt.setInt(2, if (enum.dynamic) 1 else 0)
            stmt.setInt(3, if (enum.autocreate) 1 else 0)
            stmt.setInt(4, if (enum.generate) 1 else 0)
            stmt.setString(5, enum.jaloClass)
            stmt.setString(6, enum.extensionName)
            stmt.setString(7, enum.description)
            stmt.executeUpdate()
        }
    }

    fun insertEnumTypes(enums: List<EnumType>) {
        db.transaction { conn ->
            val sql = """
                INSERT OR REPLACE INTO enum_types
                (code, dynamic, autocreate, generate, jalo_class, extension_name, description)
                VALUES (?, ?, ?, ?, ?, ?, ?)
            """
            conn.prepareStatement(sql).use { stmt ->
                for (enum in enums) {
                    stmt.setString(1, enum.code)
                    stmt.setInt(2, if (enum.dynamic) 1 else 0)
                    stmt.setInt(3, if (enum.autocreate) 1 else 0)
                    stmt.setInt(4, if (enum.generate) 1 else 0)
                    stmt.setString(5, enum.jaloClass)
                    stmt.setString(6, enum.extensionName)
                    stmt.setString(7, enum.description)
                    stmt.addBatch()
                }
                stmt.executeBatch()
            }
        }
        logger.debug { "Inserted ${enums.size} enum types" }
    }

    fun findEnumByCode(code: String): EnumType? {
        val sql = "SELECT * FROM enum_types WHERE code = ? LIMIT 1"
        db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, code)
            val rs = stmt.executeQuery()
            return if (rs.next()) mapEnumType(rs) else null
        }
    }

    fun findAllEnumTypes(): List<EnumType> {
        val sql = "SELECT * FROM enum_types ORDER BY code"
        db.connection.createStatement().use { stmt ->
            val rs = stmt.executeQuery(sql)
            val results = mutableListOf<EnumType>()
            while (rs.next()) {
                results.add(mapEnumType(rs))
            }
            return results
        }
    }

    // ---- Enum Values ----

    fun insertEnumValues(values: List<EnumValue>) {
        db.transaction { conn ->
            val sql = "INSERT INTO enum_values (enum_code, code, extension_name) VALUES (?, ?, ?)"
            conn.prepareStatement(sql).use { stmt ->
                for (v in values) {
                    stmt.setString(1, v.enumCode)
                    stmt.setString(2, v.code)
                    stmt.setString(3, v.extensionName)
                    stmt.addBatch()
                }
                stmt.executeBatch()
            }
        }
        logger.debug { "Inserted ${values.size} enum values" }
    }

    fun findEnumValues(enumCode: String): List<EnumValue> {
        val sql = "SELECT * FROM enum_values WHERE enum_code = ?"
        db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, enumCode)
            val rs = stmt.executeQuery()
            val results = mutableListOf<EnumValue>()
            while (rs.next()) {
                results.add(EnumValue(
                    enumCode = rs.getString("enum_code"),
                    code = rs.getString("code"),
                    extensionName = rs.getString("extension_name")
                ))
            }
            return results
        }
    }

    // ---- Relations ----

    fun insertRelation(relation: Relation) {
        val sql = """
            INSERT OR REPLACE INTO relations
            (code, source_type, source_cardinality, source_qualifier, source_ordered, source_navigable, target_type, target_cardinality, target_qualifier, target_ordered, target_navigable, deployment_table, deployment_typecode, localized, autocreate, extension_name, description)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """
        db.connection.prepareStatement(sql).use { stmt ->
            bindRelation(stmt, relation)
            stmt.executeUpdate()
        }
    }

    fun insertRelations(relations: List<Relation>) {
        db.transaction { conn ->
            val sql = """
                INSERT OR REPLACE INTO relations
                (code, source_type, source_cardinality, source_qualifier, source_ordered, source_navigable, target_type, target_cardinality, target_qualifier, target_ordered, target_navigable, deployment_table, deployment_typecode, localized, autocreate, extension_name, description)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """
            conn.prepareStatement(sql).use { stmt ->
                for (rel in relations) {
                    bindRelation(stmt, rel)
                    stmt.addBatch()
                }
                stmt.executeBatch()
            }
        }
        logger.debug { "Inserted ${relations.size} relations" }
    }

    fun findRelationsByType(typeCode: String): List<Relation> {
        val sql = "SELECT * FROM relations WHERE source_type = ? OR target_type = ?"
        db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, typeCode)
            stmt.setString(2, typeCode)
            val rs = stmt.executeQuery()
            val results = mutableListOf<Relation>()
            while (rs.next()) {
                results.add(mapRelation(rs))
            }
            return results
        }
    }

    fun findAllRelations(): List<Relation> {
        val sql = "SELECT * FROM relations ORDER BY code"
        db.connection.createStatement().use { stmt ->
            val rs = stmt.executeQuery(sql)
            val results = mutableListOf<Relation>()
            while (rs.next()) {
                results.add(mapRelation(rs))
            }
            return results
        }
    }

    // ---- Collection Types ----

    fun insertCollectionTypes(types: List<CollectionType>) {
        db.transaction { conn ->
            val sql = """
                INSERT OR REPLACE INTO collection_types
                (code, element_type, autocreate, generate, type, extension_name)
                VALUES (?, ?, ?, ?, ?, ?)
            """
            conn.prepareStatement(sql).use { stmt ->
                for (ct in types) {
                    stmt.setString(1, ct.code)
                    stmt.setString(2, ct.elementType)
                    stmt.setInt(3, if (ct.autocreate) 1 else 0)
                    stmt.setInt(4, if (ct.generate) 1 else 0)
                    stmt.setString(5, ct.type)
                    stmt.setString(6, ct.extensionName)
                    stmt.addBatch()
                }
                stmt.executeBatch()
            }
        }
        logger.debug { "Inserted ${types.size} collection types" }
    }

    fun findAllCollectionTypes(): List<CollectionType> {
        val sql = "SELECT * FROM collection_types ORDER BY code"
        db.connection.createStatement().use { stmt ->
            val rs = stmt.executeQuery(sql)
            val results = mutableListOf<CollectionType>()
            while (rs.next()) {
                results.add(CollectionType(
                    code = rs.getString("code"),
                    elementType = rs.getString("element_type"),
                    autocreate = rs.getInt("autocreate") == 1,
                    generate = rs.getInt("generate") == 1,
                    type = rs.getString("type"),
                    extensionName = rs.getString("extension_name")
                ))
            }
            return results
        }
    }

    // ---- Map Types ----

    fun insertMapTypes(types: List<MapType>) {
        db.transaction { conn ->
            val sql = """
                INSERT OR REPLACE INTO map_types
                (code, argument_type, return_type, autocreate, generate, extension_name)
                VALUES (?, ?, ?, ?, ?, ?)
            """
            conn.prepareStatement(sql).use { stmt ->
                for (mt in types) {
                    stmt.setString(1, mt.code)
                    stmt.setString(2, mt.argumentType)
                    stmt.setString(3, mt.returnType)
                    stmt.setInt(4, if (mt.autocreate) 1 else 0)
                    stmt.setInt(5, if (mt.generate) 1 else 0)
                    stmt.setString(6, mt.extensionName)
                    stmt.addBatch()
                }
                stmt.executeBatch()
            }
        }
        logger.debug { "Inserted ${types.size} map types" }
    }

    fun findAllMapTypes(): List<MapType> {
        val sql = "SELECT * FROM map_types ORDER BY code"
        db.connection.createStatement().use { stmt ->
            val rs = stmt.executeQuery(sql)
            val results = mutableListOf<MapType>()
            while (rs.next()) {
                results.add(MapType(
                    code = rs.getString("code"),
                    argumentType = rs.getString("argument_type"),
                    returnType = rs.getString("return_type"),
                    autocreate = rs.getInt("autocreate") == 1,
                    generate = rs.getInt("generate") == 1,
                    extensionName = rs.getString("extension_name")
                ))
            }
            return results
        }
    }

    // ---- Atomic Types ----

    fun insertAtomicTypes(types: List<AtomicType>) {
        db.transaction { conn ->
            val sql = """
                INSERT OR REPLACE INTO atomic_types
                (code, java_class, extends_type, autocreate, generate, extension_name)
                VALUES (?, ?, ?, ?, ?, ?)
            """
            conn.prepareStatement(sql).use { stmt ->
                for (at in types) {
                    stmt.setString(1, at.code)
                    stmt.setString(2, at.javaClass)
                    stmt.setString(3, at.extendsType)
                    stmt.setInt(4, if (at.autocreate) 1 else 0)
                    stmt.setInt(5, if (at.generate) 1 else 0)
                    stmt.setString(6, at.extensionName)
                    stmt.addBatch()
                }
                stmt.executeBatch()
            }
        }
        logger.debug { "Inserted ${types.size} atomic types" }
    }

    fun findAllAtomicTypes(): List<AtomicType> {
        val sql = "SELECT * FROM atomic_types ORDER BY code"
        db.connection.createStatement().use { stmt ->
            val rs = stmt.executeQuery(sql)
            val results = mutableListOf<AtomicType>()
            while (rs.next()) {
                results.add(AtomicType(
                    code = rs.getString("code"),
                    javaClass = rs.getString("java_class"),
                    extendsType = rs.getString("extends_type"),
                    autocreate = rs.getInt("autocreate") == 1,
                    generate = rs.getInt("generate") == 1,
                    extensionName = rs.getString("extension_name")
                ))
            }
            return results
        }
    }

    // ---- Bulk delete ----

    fun deleteAll() {
        db.connection.createStatement().use { stmt ->
            stmt.execute("DELETE FROM type_attributes")
            stmt.execute("DELETE FROM enum_values")
            stmt.execute("DELETE FROM relations")
            stmt.execute("DELETE FROM collection_types")
            stmt.execute("DELETE FROM map_types")
            stmt.execute("DELETE FROM atomic_types")
            stmt.execute("DELETE FROM enum_types")
            stmt.execute("DELETE FROM item_types")
        }
        logger.debug { "Deleted all type data" }
    }

    fun countItemTypes(): Int {
        db.connection.createStatement().use { stmt ->
            val rs = stmt.executeQuery("SELECT COUNT(*) FROM item_types")
            rs.next()
            return rs.getInt(1)
        }
    }

    fun countEnumTypes(): Int {
        db.connection.createStatement().use { stmt ->
            val rs = stmt.executeQuery("SELECT COUNT(*) FROM enum_types")
            rs.next()
            return rs.getInt(1)
        }
    }

    // ---- Private helpers ----

    private fun bindItemType(stmt: java.sql.PreparedStatement, type: ItemType) {
        stmt.setString(1, type.code)
        stmt.setString(2, type.extendsType)
        stmt.setString(3, type.jaloClass)
        stmt.setString(4, type.deploymentTable)
        if (type.deploymentTypecode != null) stmt.setInt(5, type.deploymentTypecode) else stmt.setNull(5, java.sql.Types.INTEGER)
        stmt.setInt(6, if (type.abstract) 1 else 0)
        stmt.setInt(7, if (type.singleton) 1 else 0)
        stmt.setInt(8, if (type.jaloOnly) 1 else 0)
        stmt.setInt(9, if (type.autocreate) 1 else 0)
        stmt.setInt(10, if (type.generate) 1 else 0)
        stmt.setString(11, type.extensionName)
        stmt.setString(12, type.description)
    }

    private fun mapItemType(rs: java.sql.ResultSet): ItemType {
        return ItemType(
            code = rs.getString("code"),
            extendsType = rs.getString("extends_type"),
            jaloClass = rs.getString("jalo_class"),
            deploymentTable = rs.getString("deployment_table"),
            deploymentTypecode = rs.getInt("deployment_typecode").let { if (rs.wasNull()) null else it },
            abstract = rs.getInt("abstract") == 1,
            singleton = rs.getInt("singleton") == 1,
            jaloOnly = rs.getInt("jalo_only") == 1,
            autocreate = rs.getInt("autocreate") == 1,
            generate = rs.getInt("generate") == 1,
            extensionName = rs.getString("extension_name"),
            description = rs.getString("description")
        )
    }

    private fun bindAttribute(stmt: java.sql.PreparedStatement, attr: TypeAttribute) {
        stmt.setString(1, attr.typeCode)
        stmt.setString(2, attr.qualifier)
        stmt.setString(3, attr.attributeType)
        stmt.setString(4, attr.persistenceType)
        stmt.setString(5, attr.databaseColumn)
        stmt.setInt(6, if (attr.mandatory) 1 else 0)
        stmt.setInt(7, if (attr.unique) 1 else 0)
        stmt.setInt(8, if (attr.initial) 1 else 0)
        stmt.setInt(9, if (attr.read) 1 else 0)
        stmt.setInt(10, if (attr.write) 1 else 0)
        stmt.setInt(11, if (attr.search) 1 else 0)
        stmt.setInt(12, if (attr.removable) 1 else 0)
        stmt.setInt(13, if (attr.partof) 1 else 0)
        stmt.setInt(14, if (attr.localized) 1 else 0)
        stmt.setString(15, attr.defaultValue)
        stmt.setString(16, attr.description)
        stmt.setString(17, attr.extensionName)
    }

    private fun mapAttribute(rs: java.sql.ResultSet): TypeAttribute {
        return TypeAttribute(
            id = rs.getLong("id"),
            typeCode = rs.getString("type_code"),
            qualifier = rs.getString("qualifier"),
            attributeType = rs.getString("attribute_type"),
            persistenceType = rs.getString("persistence_type"),
            databaseColumn = rs.getString("database_column"),
            mandatory = rs.getInt("mandatory") == 1,
            unique = rs.getInt("unique_attr") == 1,
            initial = rs.getInt("initial") == 1,
            read = rs.getInt("read_attr") == 1,
            write = rs.getInt("write_attr") == 1,
            search = rs.getInt("search_attr") == 1,
            removable = rs.getInt("removable") == 1,
            partof = rs.getInt("partof") == 1,
            localized = rs.getInt("localized") == 1,
            defaultValue = rs.getString("default_value"),
            description = rs.getString("description"),
            extensionName = rs.getString("extension_name")
        )
    }

    private fun mapEnumType(rs: java.sql.ResultSet): EnumType {
        return EnumType(
            code = rs.getString("code"),
            dynamic = rs.getInt("dynamic") == 1,
            autocreate = rs.getInt("autocreate") == 1,
            generate = rs.getInt("generate") == 1,
            jaloClass = rs.getString("jalo_class"),
            extensionName = rs.getString("extension_name"),
            description = rs.getString("description")
        )
    }

    private fun bindRelation(stmt: java.sql.PreparedStatement, rel: Relation) {
        stmt.setString(1, rel.code)
        stmt.setString(2, rel.sourceType)
        stmt.setString(3, rel.sourceCardinality)
        stmt.setString(4, rel.sourceQualifier)
        stmt.setInt(5, if (rel.sourceOrdered) 1 else 0)
        stmt.setInt(6, if (rel.sourceNavigable) 1 else 0)
        stmt.setString(7, rel.targetType)
        stmt.setString(8, rel.targetCardinality)
        stmt.setString(9, rel.targetQualifier)
        stmt.setInt(10, if (rel.targetOrdered) 1 else 0)
        stmt.setInt(11, if (rel.targetNavigable) 1 else 0)
        stmt.setString(12, rel.deploymentTable)
        if (rel.deploymentTypecode != null) stmt.setInt(13, rel.deploymentTypecode) else stmt.setNull(13, java.sql.Types.INTEGER)
        stmt.setInt(14, if (rel.localized) 1 else 0)
        stmt.setInt(15, if (rel.autocreate) 1 else 0)
        stmt.setString(16, rel.extensionName)
        stmt.setString(17, rel.description)
    }

    private fun mapRelation(rs: java.sql.ResultSet): Relation {
        return Relation(
            code = rs.getString("code"),
            sourceType = rs.getString("source_type"),
            sourceCardinality = rs.getString("source_cardinality"),
            sourceQualifier = rs.getString("source_qualifier"),
            sourceOrdered = rs.getInt("source_ordered") == 1,
            sourceNavigable = rs.getInt("source_navigable") == 1,
            targetType = rs.getString("target_type"),
            targetCardinality = rs.getString("target_cardinality"),
            targetQualifier = rs.getString("target_qualifier"),
            targetOrdered = rs.getInt("target_ordered") == 1,
            targetNavigable = rs.getInt("target_navigable") == 1,
            deploymentTable = rs.getString("deployment_table"),
            deploymentTypecode = rs.getInt("deployment_typecode").let { if (rs.wasNull()) null else it },
            localized = rs.getInt("localized") == 1,
            autocreate = rs.getInt("autocreate") == 1,
            extensionName = rs.getString("extension_name"),
            description = rs.getString("description")
        )
    }
}
