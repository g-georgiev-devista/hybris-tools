# Hybris Index Service

A Kotlin/JVM indexing service that parses SAP Commerce Cloud (Hybris) projects and serves the indexed data over a REST API. Indexes the type system, Spring beans, bean definitions, extensions, and all source file content with full-text search.

## Features

- **Type system indexing** - Item types, enums, relations, attributes, inheritance hierarchy from `items.xml`
- **Spring bean indexing** - Bean definitions, aliases, properties from Spring XML configs
- **Bean definition indexing** - DTOs and events from `beans.xml`
- **Extension discovery** - All extensions with dependencies from `localextensions.xml` and `extensioninfo.xml`
- **File content indexing** - Full-text search across Java, XML, properties, ImpEx, and Groovy files with exact line numbers
- **File name search** - Fast indexed file path lookup with regex support
- **Auto-detection** - Finds the Hybris project root from the current working directory
- **File watching** - Detects changes and rebuilds only affected index categories (metadata vs source content)

## Prerequisites

- JDK 21+

## Building

```bash
./gradlew build
```

This compiles, runs all 156 tests, and produces a fat JAR via the Shadow plugin:

```
build/libs/hybris-index-service-0.1.0.jar
```

To build only the fat JAR without running tests:

```bash
./gradlew shadowJar
```

## Usage

### CLI Commands

```bash
# Build the index (auto-detects project from CWD, takes ~2-5 seconds)
java -jar build/libs/hybris-index-service-0.1.0.jar build

# Build with explicit project path
java -jar build/libs/hybris-index-service-0.1.0.jar build --project /path/to/hybris

# Start the REST API server
java -jar build/libs/hybris-index-service-0.1.0.jar serve

# Start with file watching (auto-reindex on changes)
java -jar build/libs/hybris-index-service-0.1.0.jar serve --watch

# Start on a custom port
java -jar build/libs/hybris-index-service-0.1.0.jar serve --port 9090

# Query from the command line
java -jar build/libs/hybris-index-service-0.1.0.jar query "Product"

# Check index status
java -jar build/libs/hybris-index-service-0.1.0.jar status
```

### REST API

Default port: **8088**

#### Types
- `GET /api/types` - List all item types (`?page=1&size=50`)
- `GET /api/types/{code}` - Get type details
- `GET /api/types/{code}/attributes` - Own attributes
- `GET /api/types/{code}/all-attributes` - All attributes (own + inherited)
- `GET /api/types/{code}/hierarchy` - Inheritance chain
- `GET /api/types/{code}/subtypes` - Direct subtypes
- `GET /api/types/{code}/relations` - Relations involving this type

#### Enums
- `GET /api/enums` - List all enum types
- `GET /api/enums/{code}` - Get enum with values

#### Spring Beans
- `GET /api/beans` - List all beans (`?page=1&size=50`)
- `GET /api/beans/{id}` - Get bean by ID (resolves aliases)
- `GET /api/beans/{id}/properties` - Bean properties
- `GET /api/beans/{id}/alias-chain` - Trace alias resolution chain

#### Bean Definitions (DTOs/Events)
- `GET /api/bean-definitions` - List all (`?type=bean|event|enum`)
- `GET /api/bean-definitions/{className}` - Get by class name

#### Extensions
- `GET /api/extensions` - List all extensions
- `GET /api/extensions/{name}` - Extension details
- `GET /api/extensions/{name}/dependencies` - Direct dependencies
- `GET /api/extensions/{name}/dependents` - Reverse dependencies

#### Search
- `GET /api/search?q={term}&limit=50` - Full-text search across all entities

#### Find Anywhere (File Content Search)
- `GET /api/find?q={term}` - Search inside source files
  - `ext` - Filter by file type: java, xml, properties, impex, groovy
  - `extension` - Filter by Hybris extension name
  - `regex=true` - Enable regex pattern matching
  - `limit` - Max results (default 50)

#### File Name Search
- `GET /api/files?q={pattern}` - Search indexed file paths
  - `regex=true` - Enable regex matching
  - `limit` - Max results (default 50)

#### Status
- `GET /api/status` - Index statistics

### Examples

```bash
curl -s http://localhost:8088/api/types/Product | jq .
curl -s http://localhost:8088/api/types/Product/all-attributes | jq .
curl -s http://localhost:8088/api/beans/cartService/alias-chain | jq .
curl -s "http://localhost:8088/api/search?q=cart" | jq .
curl -s "http://localhost:8088/api/find?q=cartService&ext=java" | jq .
curl -s "http://localhost:8088/api/find?q=class.*Service&regex=true" | jq .
curl -s "http://localhost:8088/api/files?q=CartService" | jq .
```

## Design Decisions

**SQLite + FTS5** - Zero infrastructure. The index is a single file (`<project>/.hybris-index/index.db`) that travels with the project. FTS5 provides full-text search. Build time ~2 seconds for 7,500 files, search in <100ms.

**Kotlin/JVM monolith** - One language, one build, one fat JAR. Ktor starts in ~70ms. Shadow JAR makes distribution trivial.

**Partial rebuilds** - The file watcher categorizes changes (metadata vs source content vs extension list) and rebuilds only the affected index category.

## File Content Indexing Rules

| Rule | Detail |
|------|--------|
| File types | .java, .xml, .properties, .impex, .groovy |
| Custom extensions | Walk entire directory tree |
| Platform extensions | Walk only `src/` and `resources/` |
| Skip dirs | classes/, gensrc/, testclasses/, eclipsebin/, node_modules/, .git/, build/, target/ |
| Platform skip | testsrc/, testdata/, sampledata/ |
| Max file size | 2MB (except .impex - no limit) |
| Binary detection | Skip files with null bytes in first 8KB |
| Batch size | 500 files per INSERT batch |

## Source Structure

```
src/main/kotlin/com/hybristools/index/
├── Main.kt                   # Entry point
├── cli/                      # Picocli commands: build, serve, query, status
├── config/                   # HybrisProject, ProjectDetector
├── db/                       # Database (SQLite+WAL), Migrations
├── indexer/                  # ExtensionDiscovery, TypeSystem/BeanSystem/FileContent indexers, FileWatcher
├── model/                    # Extension, ItemType, SpringBean, FileContentMatch, etc.
├── parser/                   # XML parsers for items, beans, spring, extensions
├── store/                    # ExtensionStore, TypeStore, BeanStore, SearchStore, FileContentStore
└── api/
    ├── Server.kt             # Ktor + Netty
    └── routes/               # Type, Bean, Extension, Search, Find, File, Status routes

src/test/kotlin/              # 11 test files, 156 tests
```
