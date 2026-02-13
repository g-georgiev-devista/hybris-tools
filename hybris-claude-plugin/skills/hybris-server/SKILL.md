---
description: Use this skill for managing the local Hybris server - building, starting, stopping, and monitoring logs
---

# Hybris Server Management

This skill provides commands for managing the local Hybris server - building, starting, stopping, and monitoring logs.

## Prerequisites

- Working directory must be in the project's `bin/` folder
- Java 17 (or appropriate version for your Hybris version) must be available
- Platform directory at `platform/`

## Key Paths

| Path | Purpose |
|------|---------|
| `platform/` | Hybris platform directory |
| `platform/setantenv.sh` | Ant environment setup |
| `platform/hybrisserver.sh` | Server startup script |
| `config/local.properties` | Local configuration |
| `config/localextensions.xml` | Enabled extensions |

## Server Ports (Default)

| Port | Protocol | Purpose |
|------|----------|---------|
| 9001 | HTTP | Storefront & HAC |
| 9002 | HTTPS | Secure access |
| 8009 | AJP | Apache connector |
| 8000 | Debug | Java debug port (when using `debug` mode) |

## Commands

### Build the Platform

```bash
cd /path/to/project/bin/platform && . ./setantenv.sh && ant all
```

**Build targets:**
- `ant all` - Full build (recommended after code changes)
- `ant clean all` - Clean build (use after items.xml changes)
- `ant build` - Incremental build (faster, for minor changes)

### Start Server (Normal Mode)

```bash
cd /path/to/project/bin/platform && . ./setantenv.sh && ./hybrisserver.sh
```

### Start Server (Debug Mode)

```bash
cd /path/to/project/bin/platform && . ./setantenv.sh && ./hybrisserver.sh debug
```

Debug mode enables remote debugging on port 8000.

### Start Server in Background (Recommended for Claude)

Run with `run_in_background: true` to allow log monitoring:

```bash
cd /path/to/project/bin/platform && . ./setantenv.sh && ./hybrisserver.sh debug
```

This returns a task ID (e.g., `b4df305`) and output file path.

### Stop Server

Option 1 - Graceful shutdown:
```bash
cd /path/to/project/bin/platform && ./hybrisserver.sh stop
```

Option 2 - Kill by process:
```bash
pkill -f "hybrisserver"
```

Option 3 - Kill background task:
Use the `KillShell` tool with the task ID.

### Check Server Status

```bash
curl -s -o /dev/null -w "%{http_code}" http://localhost:9001/
```

Returns `200` if server is running.

## Log Monitoring

### Real-time Log Tailing (Background Server)

If server was started with `run_in_background`, use the output file:

```bash
tail -f /private/tmp/claude/.../tasks/<task_id>.output
```

### Search Logs for Errors

```bash
grep -i "error\|exception" /private/tmp/claude/.../tasks/<task_id>.output | tail -50
```

### Search for Specific Class/Pattern

```bash
grep "YourClassName" /private/tmp/claude/.../tasks/<task_id>.output
```

### Standard Log Files

If server was started normally, logs are at:
```
platform/tomcat/logs/console.log
platform/log/hybris*.log
```

## Common Log Patterns to Watch

| Pattern | Meaning |
|---------|---------|
| `Server startup in [X] milliseconds` | Server fully started |
| `BUILD SUCCESSFUL` | Ant build completed |
| `BUILD FAILED` | Build error - check output |
| `Exception` / `ERROR` | Runtime errors |
| `WARN` | Warnings (may be OK) |
| `Starting ProtocolHandler` | Tomcat starting ports |

## Workflow: Rebuild and Restart

1. Stop running server (if any)
2. Run `ant all` or `ant clean all`
3. Check for BUILD SUCCESSFUL
4. Start server
5. Wait for "Server startup in [X] milliseconds"
6. Server is ready

## Typical Startup Time

- `ant all`: ~15-30 seconds (varies by project size)
- Server startup: ~120-180 seconds (varies by machine and extensions)

## Troubleshooting

### Build Fails
- Check for Java version issues (`java -version`)
- Look for compilation errors in output
- After items.xml changes, use `ant clean all`

### Server Won't Start
- Check if port is already in use: `lsof -i :9001`
- Check for database connection issues in logs
- Verify `local.properties` database settings

### OutOfMemoryError
- Increase heap in `setantenv.sh` or `local.properties`
- Property: `tomcat.javaoptions=-Xmx4G`

## Web Application URLs

Once server is running, these applications are typically available:

### HAC (Hybris Administration Console)

| URL | `https://localhost:9002/hac` |
|-----|------------------------------|
| Default Username | `admin` |
| Default Password | `nimda` |

Use the `hac-console` skill for HAC automation.

### Backoffice

| URL | `https://localhost:9002/backoffice/login.zul` |
|-----|----------------------------------------------|
| Default Username | `admin` |
| Default Password | `nimda` |

### Storefront

Storefront URL depends on your site configuration. Check:
- `hac -> Platform -> Configuration` for `website.*` properties
- `local.properties` for custom host mappings
