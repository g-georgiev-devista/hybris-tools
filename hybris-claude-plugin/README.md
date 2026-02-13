# Hybris Dev - Claude Code Plugin

A Claude Code plugin for SAP Commerce Cloud (Hybris) development. Provides specialized skills for querying the type system index, automating HAC operations, investigating Java classes, creating patches, and managing the Hybris server.

## Prerequisites

- Claude Code CLI installed and configured
- JDK 21+ (for the index service — auto-built on first use)
- Node.js (for MCP servers via npx)
- A Hybris/Commerce Cloud project

## Installation

### Single-Session Usage

```bash
claude --plugin-dir /path/to/hybris-claude-plugin
```

### Persistent Installation

Set up a local marketplace:

```bash
mkdir -p hybris-marketplace/.claude-plugin

cat > hybris-marketplace/.claude-plugin/marketplace.json << 'EOF'
{
  "name": "hybris-local",
  "plugins": [
    {
      "name": "hybris-dev",
      "description": "SAP Hybris/Commerce Cloud development toolkit",
      "version": "1.0.0",
      "source": "./hybris-claude-plugin"
    }
  ]
}
EOF

cp -r /path/to/hybris-claude-plugin hybris-marketplace/
```

Then in Claude Code:

```
/plugin marketplace add /path/to/hybris-marketplace
/plugin install hybris-dev@hybris-local
```

## Skills

| Skill | Trigger | Description |
|-------|---------|-------------|
| `hybris-index` | Type/bean lookups, search, find anywhere | Query the index service REST API for types, beans, extensions, file content search, regex search, and file name search. Self-bootstrapping — automatically builds the JAR and starts the server on first use. |
| `hac-console` | HAC queries, FlexibleSearch, ImpEx | Automates HAC operations via Playwright browser automation |
| `investigate-java` | "investigate", "trace", "why doesn't work" | Recursive Java class investigation with automatic decompilation |
| `create-patch` | Creating patches, ImpEx imports | Guided patch creation workflow |
| `hybris-server` | Build, start, stop server | Hybris server management commands |

## Rules

| Rule | Description |
|------|-------------|
| `javascript-files.md` | Hybris Accelerator JS dual-location pattern (ybase + deployed) |

## MCP Servers

Configured in `.mcp.json`:

- **Playwright** - Browser automation for HAC console
- **Java Decompiler** - Decompile OOTB Hybris classes

The CLASSPATH in `.mcp.json` uses `${PROJECT_ROOT}` — adjust for your project structure if needed.

## Index Service Integration

This plugin consumes the [hybris-index-service](../hybris-index-service/) REST API. Two modes:

1. **VS Code running** - If the [hybris-vscode](../hybris-vscode/) extension is active, the index service is already running. Skills use it directly.
2. **Standalone** - The `hybris-index` skill auto-bootstraps: builds the JAR from the sibling `hybris-index-service/` directory if needed, builds the index, and starts the server.

To build the index service manually:

```bash
cd ../hybris-index-service
./gradlew shadowJar
```

## Usage Examples

```
# Type system queries
what attributes does the Product type have?

# File content search
find all files that reference "cartService" in Java files

# Java investigation
investigate why my custom CartService isn't calculating totals correctly

# HAC automation
run this FlexibleSearch query in HAC: select {pk}, {uid} from {BaseStore}

# Patch creation
create a patch for ticket PROJ-123 to update product prices

# Server management
build and start the Hybris server in debug mode
```

## Customization

For project-specific overrides, create a `.claude/` directory in your Hybris project:

- `CLAUDE.md` - Project-specific instructions
- `rules/*.md` - Additional rules
- `skills/` - Project-specific skills (e.g., custom patch templates with your ticket prefix)

The plugin's generic skills work alongside project-specific configurations.

## Reference Files

- `skills/investigate-java/common-ootb-classes.md` - Quick lookup for OOTB class locations
- `skills/investigate-java/hybris-patterns.md` - Hybris enterprise patterns reference
