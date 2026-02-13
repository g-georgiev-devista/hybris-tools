---
description: Use this skill when you need to interact with HAC (Hybris Administration Console) for running FlexibleSearch queries, executing Groovy scripts, importing ImpEx, analyzing PKs, or checking configuration properties
allowed-tools:
  - mcp__playwright__*
---

# HAC Console Automation

This skill provides automation for the Hybris Administration Console (HAC) using Playwright MCP.

## Prerequisites

- HAC must be running (default: `https://localhost:9002/hac`)
- Default credentials: `admin` / `nimda` (or as configured)
- Playwright MCP must be connected

## HAC URLs Reference

| Function | URL |
|----------|-----|
| Login | `https://localhost:9002/hac/login.jsp` |
| Home | `https://localhost:9002/hac/` |
| FlexibleSearch | `https://localhost:9002/hac/console/flexsearch` |
| Groovy Console | `https://localhost:9002/hac/console/scripting` |
| ImpEx Import | `https://localhost:9002/hac/console/impex/import` |
| ImpEx Export | `https://localhost:9002/hac/console/impex/export` |
| PK Analyzer | `https://localhost:9002/hac/platform/pkanalyzer` |
| Configuration | `https://localhost:9002/hac/platform/config` |
| Cron Jobs | `https://localhost:9002/hac/monitoring/cronjobs` |

## Login Flow

1. Navigate to `https://localhost:9002/hac/login.jsp`
2. Fill Username textbox with `admin`
3. Fill Password textbox with `nimda`
4. Click the "login" button
5. Verify redirect to HAC home page

## FlexibleSearch Console

**URL**: `https://localhost:9002/hac/console/flexsearch`

### Query Syntax
- Use lowercase: `select`, `from`, `where`
- Field names in curly braces: `{pk}`, `{uid}`, `{code}`
- Type names in curly braces: `{Product}`, `{BaseStore}`, `{Order}`
- Example: `select {pk}, {uid} from {BaseStore}`
- Use `select * from {TypeName}` to get all fields

### Tabs
- **Flexible Query** - Enter FlexibleSearch queries
- **SQL Query** - Enter direct SQL queries
- **Search result** - View query results in a data table
- **Execution statistics** - Query timing and catalog versions used
- **History** - Previous queries with timestamps

### Settings
- **Max. count**: Limit results (default: 200)
- **User**: Execute as user (default: admin)
- **Locale ISO code**: Language for localized fields
- **Data Source**: master (default)
- **COMMIT/ROLLBACK toggle**: Controls transaction mode

### Execution Flow
1. Navigate to FlexibleSearch URL
2. Enter query in the textbox within "FlexibleSearch query" group
3. Click "Execute" button
4. Results appear in "Search result" tab automatically
5. **Note**: Complex queries may take time - UI shows previous results while loading

## Groovy Scripting Console

**URL**: `https://localhost:9002/hac/console/scripting`

### Script Types
- groovy (default)
- beanshell
- javascript

### Implicit Variables
- `spring` - Spring ApplicationContext
- `out` - Standard Output Stream (PrintStream)

### Tabs
- **Edit Statement** - Write/edit script
- **Browse** - Browse/upload/delete stored scripts
- **Result** - Script return value (use `return` keyword)
- **Output** - Console output from `out.println()` or `println`
- **Stack trace** - Error details if script fails
- **History** - Previous scripts with timestamps

### Execution Flow
1. Navigate to Groovy Console URL
2. Select script type from dropdown
3. Enter script in the code textbox (located in `#textarea-container`)
4. Toggle COMMIT/ROLLBACK mode as needed
5. Click "Execute" button
6. Check Result/Output/Stack trace tabs for results

### Common Groovy Patterns

```groovy
// Query using FlexibleSearchService
import de.hybris.platform.core.Registry
def fss = Registry.getApplicationContext().getBean("flexibleSearchService")
def result = fss.search("select {pk} from {Product}")
return result.result.size()

// Get a service from Spring context
def modelService = spring.getBean("modelService")

// Print output
println "Hello from Groovy"
out.println("Also works")

// Return a result
return "Script completed successfully"
```

## ImpEx Import Console

**URL**: `https://localhost:9002/hac/console/impex/import`

### Tabs
- **Import content** - Paste ImpEx script directly
- **Import script** - Upload .impex file

### Settings (available in both tabs)
| Setting | Options | Description |
|---------|---------|-------------|
| Import validation mode | import_strict, import_relaxed | Validation strictness |
| Max. threads | Number (default: 32) | Parallel import threads |
| Script encoding | UTF-8 (default) | Character encoding |
| Legacy mode | Checkbox | Use Jalo Layer instead of Service Layer |
| Enable code execution | Checkbox | Allow BeanShell in ImpEx |
| Distributed mode | Checkbox | Distributed import |
| Direct persistence | Checkbox (default: on) | Direct DB writes |
| Syntax Highlighting | Checkbox (default: on) | Editor highlighting |

### Import Content Flow
1. Navigate to ImpEx Import URL
2. Enter ImpEx in the textbox
3. Optionally click "Validate content" first
4. Click "Import content" to execute
5. Check for success/error messages

### Import File Flow
1. Click "Import script" tab
2. Click "Choose File" button
3. Select .impex file
4. Adjust settings as needed
5. Click "Import file" button

## PK Analyzer

**URL**: `https://localhost:9002/hac/platform/pkanalyzer`

### Purpose
Decode Primary Keys to understand what type they represent.

### Usage
1. Navigate to PK Analyzer URL
2. Enter PK number in "PK string as long" spinbutton
3. Click "Execute" button
4. View results showing:
   - PK value
   - PK type (Counter based, UUID based)
   - **Typecode** - The item type (e.g., BaseStore, Product, Order)
   - Binary breakdown of PK bits

### Example
Input: `8796093056989`
Output: Typecode = **BaseStore** (2013)

## Configuration Properties

**URL**: `https://localhost:9002/hac/platform/config`

### Features
- View all hybris properties (3000+)
- Search/filter properties
- Edit values in-memory
- Add new properties
- Remove properties

### Important Notes
- Changes are **in-memory only**
- Properties reset on server restart
- For persistent changes, edit `local.properties` directly

### Usage
1. Navigate to Configuration URL
2. Use Search box to filter by property name
3. Edit value in the textbox next to property
4. Click apply icon to save change
5. Use "apply all" to batch save changes

## Navigation Menu Structure

### Platform Menu
- tenants, configuration, system, logging, extensions
- initialization, update, SQL scripts, license
- support, **PK analyzer**, classpath analyzer

### Console Menu
- scripting languages, **flexibleSearch**
- **ImpEx import**, ImpEx export, LDAP

### Monitoring Menu
- cache, cluster, database, **cron jobs**
- JMX MBeans, memory, thread dump
- performance, suspend

### Maintenance Menu
- cleanup, encryption keys, deployment

## Tips for Automation

1. **Always check login state first** - Look for "You're Administrator" text in header
2. **Wait for results** - Complex queries may show old results while loading
3. **Use page navigation** - Direct URLs are faster than clicking through menus
4. **Check for errors** - Look for "Exception message" or error headings
5. **Verify after actions** - FlexibleSearch to confirm ImpEx imports worked
