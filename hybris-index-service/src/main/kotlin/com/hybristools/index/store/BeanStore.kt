package com.hybristools.index.store

import com.hybristools.index.db.Database
import com.hybristools.index.model.*
import mu.KotlinLogging

private val logger = KotlinLogging.logger {}

class BeanStore(private val db: Database) {

    // ---- Spring Beans ----

    fun insertBean(bean: SpringBean) {
        val sql = """
            INSERT OR REPLACE INTO spring_beans
            (id, class_name, parent_bean, scope, abstract, lazy_init, factory_bean, factory_method, init_method, destroy_method, extension_name, source_file)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
        """
        db.connection.prepareStatement(sql).use { stmt ->
            bindBean(stmt, bean)
            stmt.executeUpdate()
        }
    }

    fun insertBeans(beans: List<SpringBean>) {
        db.transaction { conn ->
            val sql = """
                INSERT OR REPLACE INTO spring_beans
                (id, class_name, parent_bean, scope, abstract, lazy_init, factory_bean, factory_method, init_method, destroy_method, extension_name, source_file)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """
            conn.prepareStatement(sql).use { stmt ->
                for (bean in beans) {
                    bindBean(stmt, bean)
                    stmt.addBatch()
                }
                stmt.executeBatch()
            }
        }
        logger.debug { "Inserted ${beans.size} spring beans" }
    }

    fun findBeanById(id: String): SpringBean? {
        // Highest load_order extension wins - join with extensions table
        val sql = """
            SELECT b.* FROM spring_beans b
            JOIN extensions e ON b.extension_name = e.name
            WHERE b.id = ?
            ORDER BY e.load_order DESC
            LIMIT 1
        """
        db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, id)
            val rs = stmt.executeQuery()
            return if (rs.next()) mapBean(rs) else null
        }
    }

    fun findBeansByClass(className: String): List<SpringBean> {
        val sql = "SELECT * FROM spring_beans WHERE class_name = ?"
        db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, className)
            val rs = stmt.executeQuery()
            val results = mutableListOf<SpringBean>()
            while (rs.next()) {
                results.add(mapBean(rs))
            }
            return results
        }
    }

    fun findAllBeans(): List<SpringBean> {
        val sql = "SELECT * FROM spring_beans ORDER BY id"
        db.connection.createStatement().use { stmt ->
            val rs = stmt.executeQuery(sql)
            val results = mutableListOf<SpringBean>()
            while (rs.next()) {
                results.add(mapBean(rs))
            }
            return results
        }
    }

    // ---- Properties ----

    fun insertProperties(properties: List<BeanProperty>) {
        db.transaction { conn ->
            val sql = """
                INSERT INTO spring_bean_properties
                (bean_id, property_name, value, ref, extension_name, source_file)
                VALUES (?, ?, ?, ?, ?, ?)
            """
            conn.prepareStatement(sql).use { stmt ->
                for (prop in properties) {
                    stmt.setString(1, prop.beanId)
                    stmt.setString(2, prop.propertyName)
                    stmt.setString(3, prop.value)
                    stmt.setString(4, prop.ref)
                    stmt.setString(5, prop.extensionName)
                    stmt.setString(6, prop.sourceFile)
                    stmt.addBatch()
                }
                stmt.executeBatch()
            }
        }
        logger.debug { "Inserted ${properties.size} bean properties" }
    }

    fun findPropertiesByBean(beanId: String): List<BeanProperty> {
        val sql = "SELECT * FROM spring_bean_properties WHERE bean_id = ?"
        db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, beanId)
            val rs = stmt.executeQuery()
            val results = mutableListOf<BeanProperty>()
            while (rs.next()) {
                results.add(BeanProperty(
                    beanId = rs.getString("bean_id"),
                    propertyName = rs.getString("property_name"),
                    value = rs.getString("value"),
                    ref = rs.getString("ref"),
                    extensionName = rs.getString("extension_name"),
                    sourceFile = rs.getString("source_file")
                ))
            }
            return results
        }
    }

    // ---- Aliases ----

    fun insertAliases(aliases: List<BeanAlias>) {
        db.transaction { conn ->
            val sql = """
                INSERT OR REPLACE INTO spring_bean_aliases
                (alias_name, target_bean, extension_name, source_file, resolved_class, load_order)
                VALUES (?, ?, ?, ?, ?, ?)
            """
            conn.prepareStatement(sql).use { stmt ->
                for (alias in aliases) {
                    stmt.setString(1, alias.aliasName)
                    stmt.setString(2, alias.targetBean)
                    stmt.setString(3, alias.extensionName)
                    stmt.setString(4, alias.sourceFile)
                    stmt.setString(5, alias.resolvedClass)
                    stmt.setInt(6, alias.loadOrder)
                    stmt.addBatch()
                }
                stmt.executeBatch()
            }
        }
        logger.debug { "Inserted ${aliases.size} bean aliases" }
    }

    fun findAliasesByName(aliasName: String): List<BeanAlias> {
        val sql = "SELECT * FROM spring_bean_aliases WHERE alias_name = ?"
        db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, aliasName)
            val rs = stmt.executeQuery()
            val results = mutableListOf<BeanAlias>()
            while (rs.next()) {
                results.add(mapAlias(rs))
            }
            return results
        }
    }

    fun findAliasChain(beanId: String): List<BeanAlias> {
        val chain = mutableListOf<BeanAlias>()
        val visited = mutableSetOf<String>()
        var current = beanId

        while (!visited.contains(current)) {
            visited.add(current)
            // Find alias where alias_name matches current, pick highest load_order
            val sql = "SELECT * FROM spring_bean_aliases WHERE alias_name = ? ORDER BY load_order DESC LIMIT 1"
            val alias = db.connection.prepareStatement(sql).use { stmt ->
                stmt.setString(1, current)
                val rs = stmt.executeQuery()
                if (rs.next()) mapAlias(rs) else null
            }
            if (alias != null) {
                chain.add(alias)
                current = alias.targetBean
            } else {
                break
            }
        }
        return chain
    }

    fun resolveBean(beanIdOrAlias: String): SpringBean? {
        val chain = findAliasChain(beanIdOrAlias)
        val finalId = if (chain.isNotEmpty()) chain.last().targetBean else beanIdOrAlias
        return findBeanById(finalId)
    }

    // ---- Bean Definitions ----

    fun insertBeanDefinition(def: BeanDefinition): Long {
        val sql = """
            INSERT INTO bean_definitions
            (class_name, type, extends_type, template, description, deprecated_since, extension_name)
            VALUES (?, ?, ?, ?, ?, ?, ?)
        """
        db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, def.className)
            stmt.setString(2, def.type)
            stmt.setString(3, def.extendsType)
            stmt.setString(4, def.template)
            stmt.setString(5, def.description)
            stmt.setString(6, def.deprecatedSince)
            stmt.setString(7, def.extensionName)
            stmt.executeUpdate()
        }
        db.connection.createStatement().use { stmt ->
            val rs = stmt.executeQuery("SELECT last_insert_rowid()")
            rs.next()
            return rs.getLong(1)
        }
    }

    fun insertBeanDefinitions(defs: List<BeanDefinition>) {
        db.transaction { conn ->
            val sql = """
                INSERT INTO bean_definitions
                (class_name, type, extends_type, template, description, deprecated_since, extension_name)
                VALUES (?, ?, ?, ?, ?, ?, ?)
            """
            conn.prepareStatement(sql).use { stmt ->
                for (def in defs) {
                    stmt.setString(1, def.className)
                    stmt.setString(2, def.type)
                    stmt.setString(3, def.extendsType)
                    stmt.setString(4, def.template)
                    stmt.setString(5, def.description)
                    stmt.setString(6, def.deprecatedSince)
                    stmt.setString(7, def.extensionName)
                    stmt.executeUpdate()
                }
            }
        }
        logger.debug { "Inserted ${defs.size} bean definitions" }
    }

    fun findBeanDefinitionByClass(className: String): BeanDefinition? {
        val sql = "SELECT * FROM bean_definitions WHERE class_name = ? LIMIT 1"
        db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, className)
            val rs = stmt.executeQuery()
            return if (rs.next()) mapBeanDefinition(rs) else null
        }
    }

    fun findBeanDefinitionsByType(type: String): List<BeanDefinition> {
        val sql = "SELECT * FROM bean_definitions WHERE type = ?"
        db.connection.prepareStatement(sql).use { stmt ->
            stmt.setString(1, type)
            val rs = stmt.executeQuery()
            val results = mutableListOf<BeanDefinition>()
            while (rs.next()) {
                results.add(mapBeanDefinition(rs))
            }
            return results
        }
    }

    fun findAllBeanDefinitions(): List<BeanDefinition> {
        val sql = "SELECT * FROM bean_definitions ORDER BY class_name"
        db.connection.createStatement().use { stmt ->
            val rs = stmt.executeQuery(sql)
            val results = mutableListOf<BeanDefinition>()
            while (rs.next()) {
                results.add(mapBeanDefinition(rs))
            }
            return results
        }
    }

    // ---- Bean Definition Properties ----

    fun insertBeanDefinitionProperties(props: List<BeanDefinitionProperty>) {
        db.transaction { conn ->
            val sql = """
                INSERT INTO bean_definition_properties
                (bean_definition_id, name, type, description, equals_attr, deprecated_since)
                VALUES (?, ?, ?, ?, ?, ?)
            """
            conn.prepareStatement(sql).use { stmt ->
                for (prop in props) {
                    if (prop.beanDefinitionId != null) stmt.setLong(1, prop.beanDefinitionId) else stmt.setNull(1, java.sql.Types.INTEGER)
                    stmt.setString(2, prop.name)
                    stmt.setString(3, prop.type)
                    stmt.setString(4, prop.description)
                    stmt.setInt(5, if (prop.equals) 1 else 0)
                    stmt.setString(6, prop.deprecatedSince)
                    stmt.addBatch()
                }
                stmt.executeBatch()
            }
        }
        logger.debug { "Inserted ${props.size} bean definition properties" }
    }

    fun findBeanDefinitionProperties(beanDefId: Long): List<BeanDefinitionProperty> {
        val sql = "SELECT * FROM bean_definition_properties WHERE bean_definition_id = ?"
        db.connection.prepareStatement(sql).use { stmt ->
            stmt.setLong(1, beanDefId)
            val rs = stmt.executeQuery()
            val results = mutableListOf<BeanDefinitionProperty>()
            while (rs.next()) {
                results.add(BeanDefinitionProperty(
                    id = rs.getLong("id"),
                    beanDefinitionId = rs.getLong("bean_definition_id"),
                    name = rs.getString("name"),
                    type = rs.getString("type"),
                    description = rs.getString("description"),
                    equals = rs.getInt("equals_attr") == 1,
                    deprecatedSince = rs.getString("deprecated_since")
                ))
            }
            return results
        }
    }

    // ---- Bulk delete ----

    fun deleteAll() {
        db.connection.createStatement().use { stmt ->
            stmt.execute("DELETE FROM spring_bean_properties")
            stmt.execute("DELETE FROM spring_bean_aliases")
            stmt.execute("DELETE FROM bean_definition_properties")
            stmt.execute("DELETE FROM bean_definitions")
            stmt.execute("DELETE FROM spring_beans")
        }
        logger.debug { "Deleted all bean data" }
    }

    fun countBeans(): Int {
        db.connection.createStatement().use { stmt ->
            val rs = stmt.executeQuery("SELECT COUNT(*) FROM spring_beans")
            rs.next()
            return rs.getInt(1)
        }
    }

    fun countAliases(): Int {
        db.connection.createStatement().use { stmt ->
            val rs = stmt.executeQuery("SELECT COUNT(*) FROM spring_bean_aliases")
            rs.next()
            return rs.getInt(1)
        }
    }

    fun countBeanDefinitions(): Int {
        db.connection.createStatement().use { stmt ->
            val rs = stmt.executeQuery("SELECT COUNT(*) FROM bean_definitions")
            rs.next()
            return rs.getInt(1)
        }
    }

    // ---- Private helpers ----

    private fun bindBean(stmt: java.sql.PreparedStatement, bean: SpringBean) {
        stmt.setString(1, bean.id)
        stmt.setString(2, bean.className)
        stmt.setString(3, bean.parentBean)
        stmt.setString(4, bean.scope)
        stmt.setInt(5, if (bean.abstract) 1 else 0)
        stmt.setInt(6, if (bean.lazyInit) 1 else 0)
        stmt.setString(7, bean.factoryBean)
        stmt.setString(8, bean.factoryMethod)
        stmt.setString(9, bean.initMethod)
        stmt.setString(10, bean.destroyMethod)
        stmt.setString(11, bean.extensionName)
        stmt.setString(12, bean.sourceFile)
    }

    private fun mapBean(rs: java.sql.ResultSet): SpringBean {
        return SpringBean(
            id = rs.getString("id"),
            className = rs.getString("class_name"),
            parentBean = rs.getString("parent_bean"),
            scope = rs.getString("scope"),
            abstract = rs.getInt("abstract") == 1,
            lazyInit = rs.getInt("lazy_init") == 1,
            factoryBean = rs.getString("factory_bean"),
            factoryMethod = rs.getString("factory_method"),
            initMethod = rs.getString("init_method"),
            destroyMethod = rs.getString("destroy_method"),
            extensionName = rs.getString("extension_name"),
            sourceFile = rs.getString("source_file")
        )
    }

    private fun mapAlias(rs: java.sql.ResultSet): BeanAlias {
        return BeanAlias(
            aliasName = rs.getString("alias_name"),
            targetBean = rs.getString("target_bean"),
            extensionName = rs.getString("extension_name"),
            sourceFile = rs.getString("source_file"),
            resolvedClass = rs.getString("resolved_class"),
            loadOrder = rs.getInt("load_order")
        )
    }

    private fun mapBeanDefinition(rs: java.sql.ResultSet): BeanDefinition {
        return BeanDefinition(
            id = rs.getLong("id"),
            className = rs.getString("class_name"),
            type = rs.getString("type"),
            extendsType = rs.getString("extends_type"),
            template = rs.getString("template"),
            description = rs.getString("description"),
            deprecatedSince = rs.getString("deprecated_since"),
            extensionName = rs.getString("extension_name")
        )
    }
}
