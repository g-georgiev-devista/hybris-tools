---
description: Query the Hybris type system index for fast lookups of types, beans, extensions, full-text search across metadata, and Find Anywhere file content search across all source files.
allowed-tools:
  - Bash
  - Read
---

# Hybris Index Query

You have access to a Hybris project index via a REST API at `http://localhost:8088`. This indexes the type system, Spring beans, bean definitions, and all source file content for instant lookups and Find Anywhere search.

## IMPORTANT: Before Any Query, Ensure the Service is Running

Before making any API call, you MUST check if the index service is available. Run this check once per session:

```bash
curl -s --max-time 2 http://localhost:8088/api/status
```

### If the service responds: proceed with your query.

### If the service does NOT respond (connection refused / timeout):

You need to start it. The index service JAR and project are auto-detected. Follow these steps:

**Step 1: Check if the fat JAR exists**
```bash
ls ${CLAUDE_PLUGIN_ROOT}/../hybris-index-service/build/libs/hybris-index-service-0.1.0.jar
```

If the JAR does NOT exist, build it first:
```bash
cd ${CLAUDE_PLUGIN_ROOT}/../hybris-index-service && ./gradlew shadowJar
```

**Step 2: Check if the index database exists**

The index DB is stored at `<hybris-project>/.hybris-index/index.db`. The project is auto-detected from the current working directory. Check if the DB exists:
```bash
find . -path "*/.hybris-index/index.db" -maxdepth 5 2>/dev/null
```

If the index DB does NOT exist, build the index (this takes ~2-5 seconds):
```bash
java -jar ${CLAUDE_PLUGIN_ROOT}/../hybris-index-service/build/libs/hybris-index-service-0.1.0.jar build
```

The `build` command auto-detects the Hybris project from the current working directory (looks for `bin/platform/` and `config/localextensions.xml`).

**Step 3: Start the server in the background**
```bash
java -jar ${CLAUDE_PLUGIN_ROOT}/../hybris-index-service/build/libs/hybris-index-service-0.1.0.jar serve &
```

Wait a moment, then verify:
```bash
sleep 1 && curl -s --max-time 2 http://localhost:8088/api/status
```

Once you see a response with status "ok", proceed with your query.

## Available Endpoints

### Types
- `GET /api/types` - List all item types (?page=1&size=50)
- `GET /api/types/{code}` - Get type details (e.g., Product, Order, Cart)
- `GET /api/types/{code}/attributes` - Get type's own attributes
- `GET /api/types/{code}/all-attributes` - Get all attributes (own + inherited)
- `GET /api/types/{code}/hierarchy` - Get type hierarchy chain
- `GET /api/types/{code}/subtypes` - Get direct subtypes
- `GET /api/types/{code}/relations` - Get relations involving this type

### Enums
- `GET /api/enums` - List all enum types
- `GET /api/enums/{code}` - Get enum with values

### Spring Beans
- `GET /api/beans` - List all beans (?page=1&size=50)
- `GET /api/beans/{id}` - Get bean by ID (resolves aliases)
- `GET /api/beans/{id}/properties` - Get bean's properties
- `GET /api/beans/{id}/alias-chain` - Trace alias resolution chain

### Bean Definitions (DTOs/Events)
- `GET /api/bean-definitions` - List all (?type=bean|event|enum)
- `GET /api/bean-definitions/{className}` - Get by class name

### Extensions
- `GET /api/extensions` - List all extensions
- `GET /api/extensions/{name}` - Get extension details
- `GET /api/extensions/{name}/dependencies` - Direct dependencies
- `GET /api/extensions/{name}/dependents` - Reverse dependencies

### Search
- `GET /api/search?q={term}&limit=50` - Full-text search across all entities (types, beans, enums)

### Find Anywhere (File Content Search)
- `GET /api/find?q={term}` - Search inside actual source files (like Ctrl+Shift+F)
  - `q` (required) - Search term (or regex pattern when regex=true)
  - `ext` (optional) - Filter by file type: java, xml, properties, impex, groovy
  - `extension` (optional) - Filter by extension name
  - `regex` (optional, default false) - Enable regex pattern matching. FTS still narrows candidate files, then regex filters exact line matches.
  - `limit` (optional, default 50) - Max results
  - Returns matched files with exact line numbers and line content

### File Name Search
- `GET /api/files?q={pattern}` - Search indexed file paths by name
  - `q` (required) - File name pattern (or regex when regex=true)
  - `regex` (optional, default false) - Enable regex matching on file paths
  - `limit` (optional, default 50) - Max results
  - Returns file metadata (path, extension name, file type, line count, size) without content

### Status
- `GET /api/status` - Index statistics

## Usage

Use curl via the Bash tool to query the API:

```bash
# Look up a type
curl -s http://localhost:8088/api/types/Product | jq .

# Get all attributes including inherited
curl -s http://localhost:8088/api/types/Product/all-attributes | jq .

# Find a bean and trace its alias chain
curl -s http://localhost:8088/api/beans/cartService/alias-chain | jq .

# Search across everything
curl -s "http://localhost:8088/api/search?q=cart" | jq .

# Find Anywhere - search inside file content
curl -s "http://localhost:8088/api/find?q=surefit" | jq .

# Find Anywhere - filter by file type and extension
curl -s "http://localhost:8088/api/find?q=cartService&ext=java&extension=acushnetcore" | jq .

# Find Anywhere - regex search
curl -s "http://localhost:8088/api/find?q=class.*Service&regex=true" | jq .

# File name search
curl -s "http://localhost:8088/api/files?q=CartService" | jq .

# File name search with regex
curl -s "http://localhost:8088/api/files?q=Cart.*\\.java&regex=true" | jq .
```

## When to Use

- **Investigating type system**: Use /api/types endpoints to understand type hierarchy, attributes, and relations
- **Finding bean implementations**: Use /api/beans with alias-chain to find the actual implementation class behind a bean ID
- **Understanding data model**: Combine type lookups with relation queries
- **Quick search**: Use /api/search for fast fuzzy matching across all indexed entities
- **Find Anywhere**: Use /api/find to search inside actual source files - find any string across Java, XML, properties, impex, groovy files with exact line numbers. Use this when you need to find where something is used, referenced, or configured across the project. Add `regex=true` for pattern matching.
- **Finding files by name**: Use /api/files to quickly locate files by path name without searching content. Supports regex for complex patterns.
- **For source code**: After finding a class name via /api/find or /api/search, use the `javaDecompiler` MCP tool to get the decompiled source for OOTB classes
