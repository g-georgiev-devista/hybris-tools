# Hybris Tools

Development tools for SAP Commerce Cloud (Hybris) projects. A monorepo containing an indexing service, a VS Code extension, and a Claude Code plugin.

## Components

| Component | Description |
|-----------|-------------|
| [hybris-index-service](hybris-index-service/) | Kotlin/JVM indexer with REST API for types, beans, extensions, and full-text file content search |
| [hybris-vscode](hybris-vscode/) | VS Code extension with Search Anywhere, File Search, Go-to-Definition, Hover, ImpEx grammar |
| [hybris-claude-plugin](hybris-claude-plugin/) | Claude Code plugin with skills for HAC automation, Java investigation, patch creation, server management |

## Architecture

The **index service** is the core engine. It parses a Hybris project's type system (`items.xml`), Spring beans, bean definitions (`beans.xml`), and all source file content into a SQLite + FTS5 database, then serves it over a REST API.

The **VS Code extension** and **Claude Code plugin** are two independent frontends that consume this API.

```
                ┌─────────────────────┐
                │ hybris-index-service │
                │   REST API :8088     │
                └──────┬──────┬───────┘
                       │      │
            ┌──────────┘      └──────────┐
            │                            │
   ┌────────┴────────┐       ┌──────────┴──────────┐
   │  hybris-vscode   │       │ hybris-claude-plugin │
   │  VS Code ext     │       │ CC skills + rules    │
   └──────────────────┘       └─────────────────────┘
```

The VS Code extension bundles the index service JAR and manages its lifecycle automatically. The Claude Code plugin can either piggyback on a running instance (started by VS Code) or bootstrap its own.

## Quick Start

### Prerequisites

- JDK 21+
- Node.js 18+

### Build Everything

```bash
# 1. Build the index service
cd hybris-index-service
./gradlew build

# 2. Build the VS Code extension
cd ../hybris-vscode
npm install
node esbuild.js

# 3. Package the VSIX (includes the index service JAR)
npm run package
```

The VSIX is self-contained — install it and open a Hybris project. The extension auto-detects the project, starts the indexer, and watches for file changes.

### Install the VS Code Extension

```bash
# From the repo root:
code --install-extension hybris-vscode/hybris-vscode-0.1.0.vsix
```

Or in VS Code: Extensions panel > `...` menu > **Install from VSIX**.

### Install the Claude Code Plugin

```bash
claude --plugin-dir hybris-claude-plugin
```

See each component's README for detailed usage and configuration.

## Comparison with EPAM SAP Commerce IntelliJ Plugin

This project was inspired by the [EPAM SAP Commerce IntelliJ plugin](https://github.com/epam/sap-commerce-intellij-idea-plugin) but written from scratch with a different architecture. All code is original.

| EPAM (IntelliJ) | This Project |
|-----------------|--------------|
| MetaCollector/Processor/Merger pipeline | Single-pass indexers that parse and store directly |
| IntelliJ PSI tree for code analysis | SQLite + FTS5 virtual tables with sync triggers |
| Tightly coupled to IntelliJ platform | Standalone REST API consumable by any client |
| In-memory model rebuilt on IDE start | Persistent SQLite DB, instant startup |

## License

MIT
