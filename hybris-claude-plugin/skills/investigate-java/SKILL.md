---
description: Use this skill when investigating Java class behavior, tracing dependencies, or understanding how custom code interacts with OOTB Hybris platform classes. Triggers on requests like "investigate why X doesn't work", "trace dependencies of class Y", or "how does this custom class work"
allowed-tools:
  - Read
  - Grep
  - Glob
  - Bash
  - mcp__javaDecompiler__*
---

# Java Class Investigation

This skill enables recursive investigation of Java classes, automatically decompiling OOTB (Out-of-the-Box) Hybris platform classes when needed.

## Supporting Reference Files

Before investigating, familiarize yourself with:
- **`common-ootb-classes.md`** - Quick lookup for common platform classes and their locations
- **`hybris-patterns.md`** - Hybris enterprise patterns (DI, Facades, Populators, Strategies, Interceptors)

## When to Use

- Investigating why custom code behaves unexpectedly
- Understanding inheritance chains between custom and platform code
- Tracing method calls through custom and OOTB classes
- Debugging issues where custom classes extend platform classes
- Understanding Spring XML bean wiring and alias chains
- Tracing Facade -> Service -> DAO flows

## Investigation Process

### Step 1: Identify Entry Point

Search in `custom/` folder for the class or functionality mentioned:
```
Glob: custom/**/*ClassName*.java
Grep: "class.*extends|implements" in custom/
```

### Step 2: Read and Analyze Custom Code

For each custom class found:
1. Read the full Java file
2. Extract all imports
3. Categorize imports:
   - `com.*` = **Custom** (read directly)
   - `de.hybris.*` = **OOTB Platform** (needs decompilation)
   - `java.*`, `javax.*`, `org.*` = **Standard library** (skip unless relevant)

### Step 3: Recursive Dependency Resolution

For each dependency:

**Custom dependencies (`com.*`):**
- Use Glob to find: `custom/**/<ClassName>.java`
- Read directly with Read tool

**OOTB dependencies (`de.hybris.*`):**

#### Primary Method: Decompile from .class files

In Hybris projects, OOTB classes are typically compiled to `classes/` directories, NOT packaged in JARs. Use `decompile-from-path`:

1. **Find the .class file first:**
   ```bash
   find /path/to/project -name "ClassName.class" 2>/dev/null
   ```

2. **Decompile using the path:**
   ```
   mcp__javaDecompiler__decompile-from-path
   classFilePath: "/absolute/path/to/ClassName.class"
   ```

#### Fallback Method: Decompile from JAR (if classes are packaged)

Only use `decompile-from-jar` if classes are in JAR files:
```
mcp__javaDecompiler__decompile-from-jar
jarFilePath: "/path/to/the.jar"
className: "de.hybris.platform.order.impl.DefaultCartFactory"
```

### Step 4: Build Understanding

As you trace dependencies:
1. Note method signatures being overridden
2. Identify super() calls and their effects
3. Document the inheritance chain
4. Track which beans are injected and their sources

## Class File Locations

In standard Hybris installations, compiled OOTB classes are in `bin/` subdirectories:

| Package Pattern | Class File Location |
|-----------------|---------------------|
| `de.hybris.platform.order.*` | `bin/platform/ext/platformservices/classes/` |
| `de.hybris.platform.servicelayer.*` | `bin/platform/ext/core/classes/` |
| `de.hybris.platform.catalog.*` | `bin/platform/ext/catalog/classes/` |
| `de.hybris.platform.product.*` | `bin/platform/ext/platformservices/classes/` |
| `de.hybris.platform.commerceservices.*` | `bin/modules/commerce-services/commerceservices/classes/` |
| `de.hybris.platform.commercefacades.*` | `bin/modules/commerce-services/commercefacades/classes/` |
| `de.hybris.platform.b2b.*` | `bin/modules/b2b-commerce/b2bcommerce/classes/` |
| `de.hybris.platform.b2bacceleratorfacades.*` | `bin/modules/b2b-accelerator/b2bacceleratorfacades/classes/` |
| `de.hybris.platform.processengine.*` | `bin/platform/ext/processing/classes/` |

## Finding Class Files

If unsure where a class is located, use find:

```bash
# Find a specific class
find /path/to/project -name "DefaultCartFactory.class" 2>/dev/null

# Find all classes matching a pattern
find /path/to/project -name "*CartService*.class" 2>/dev/null
```

## Output Format

After investigation, provide:

1. **Dependency Tree** - Visual hierarchy of classes
2. **Key Findings** - What each class does in the chain
3. **Root Cause** (if investigating an issue) - Where the problem originates
4. **Relevant Code Snippets** - From both custom and decompiled OOTB code

## Example Investigation Flow

```
User: "Why is my custom CartService not calculating totals correctly?"

1. Search: Glob custom/**/*CartService*.java
2. Find: custom/myextension/src/.../DefaultMyCartService.java
3. Read the file, find: extends DefaultCartService
4. DefaultCartService is de.hybris.platform.order.impl.DefaultCartService
5. Find .class: find project -name "DefaultCartService.class"
6. Decompile using decompile-from-path with the found path
7. Trace calculateTotals() method chain
8. Report findings with code snippets
```

## Tips

- **Always find .class files first** - Don't assume JAR locations
- Start broad, then narrow down
- Always check Spring XML for bean overrides (`*-spring.xml`)
- Look for `@Override` annotations to understand customization points
- Check if multiple custom classes extend the same OOTB class
- Models are generated - check `*-items.xml` for type definitions

## Hybris-Specific Investigation Steps

In addition to code tracing, always consider:

### 1. Check Bean Wiring
```bash
# Find all Spring XML configs
Glob: custom/**/*-spring.xml

# Search for bean/alias definitions
Grep: "alias.*beanName" or "bean id=\"beanName\""
```

### 2. Trace the Layer Stack
For any feature, identify:
- **Controller** -> handles HTTP request
- **Facade** -> orchestrates, returns Data objects
- **Populator** -> transforms Model -> Data
- **Service** -> business logic with Models
- **DAO** -> data access

### 3. Check for Extension Points
Look for customizations via:
- **Interceptors** - `*Interceptor.java` + `InterceptorMapping` in spring.xml
- **Hooks** - `*Hook.java` implementations
- **Strategies** - `*Strategy.java` in strategy lists

### 4. Verify Extension Load Order
Check `localextensions.xml` - later extensions override earlier ones.

See `hybris-patterns.md` for detailed pattern documentation.
