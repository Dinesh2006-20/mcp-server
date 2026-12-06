# Local MCP Personal Assistant

A local Model Context Protocol (MCP) server built with **Java 17, Spring Boot 3.4.x, and Spring AI MCP**. It exposes workspace-aware file operations and controlled developer build/test tools to an MCP-compatible desktop client such as Claude Desktop.

> **Status:** This README documents the implementation discussed in this repository. The available tools depend on which tool classes are actually registered in `McpToolConfig` and which methods compile with your selected Spring AI version. Gmail and WhatsApp methods shown as draft/preparation tools do not send messages unless a real provider integration is implemented.

## Contents

- [What is MCP?](#what-is-mcp)
- [Features](#features)
- [Architecture](#architecture)
- [Requirements](#requirements)
- [Project structure](#project-structure)
- [Configure the workspace](#configure-the-workspace)
- [Build and run](#build-and-run)
- [Connect to Claude Desktop on Windows](#connect-to-claude-desktop-on-windows)
- [Available tools](#available-tools)
- [Universal Build & Test Runner](#universal-build--test-runner)
- [Example prompts](#example-prompts)
- [Security considerations](#security-considerations)
- [Troubleshooting](#troubleshooting)
- [Development and contribution](#development-and-contribution)
- [License](#license)

## What is MCP?

The **Model Context Protocol (MCP)** is an open protocol that lets AI applications discover and invoke tools exposed by external servers. In this project:

- **Claude Desktop** is the MCP client.
- **This Spring Boot application** is the local MCP server.
- **MCP tools** are Java methods exposed to Claude (for example, list/read/write files or run a project build).
- **STDIO transport** carries MCP messages between Claude Desktop and the server process. It is not a public HTTP endpoint.

MCP does not make Claude unrestrictedly control your computer. Claude can only use capabilities exposed by the server and permitted by the client.

## Features

- Local MCP server using STDIO transport.
- Configurable workspace root.
- Workspace file listing, reading, writing, and text search.
- Build/test integrations for common ecosystems, subject to installed toolchains:
  - Maven / Java
  - npm / Node.js
  - Python
  - Go
  - Rust / Cargo
  - .NET
  - Flutter
- Email draft and WhatsApp message preparation tools (provider integration required for actual sending).
- Path checks intended to restrict file access to the configured workspace.

## Architecture

```text
┌──────────────────────────────┐
│         Claude Desktop      │
│          MCP Client         │
└──────────────┬───────────────┘
               │ MCP over STDIO
               │ (stdin / stdout)
┌──────────────▼───────────────┐
│  Spring Boot MCP Server      │
│  Spring AI MCP integration   │
├──────────────────────────────┤
│ Workspace tools              │
│ Build/test runner tools      │
│ Email draft tool             │
│ WhatsApp preparation tool    │
└──────────────┬───────────────┘
               │
               ▼
      Local configured workspace
      and installed toolchains
```

## Requirements

Install the tools required for the language stacks you intend to build:

- Windows 10/11 (instructions below are Windows-focused)
- JDK 17
- Maven 3.9+ or Maven Wrapper (`mvnw.cmd`)
- Claude Desktop
- Node.js and npm (for JavaScript projects)
- Python (for Python projects)
- Go (for Go projects)
- Rust and Cargo (for Rust projects)
- .NET SDK (for .NET projects)
- Flutter SDK (for Flutter projects)

You do **not** need every language SDK. Install only the toolchains you use. Verify a tool from PowerShell:

```powershell
java -version
mvn -version
node --version
npm --version
python --version
go version
cargo --version
dotnet --version
flutter --version
```

A missing command means that tool is not installed or not available on the PATH inherited by Claude Desktop.

## Project structure

The core structure used in this project is:

```text
mcp-assistant-server/
├── pom.xml
├── README.md
└── src/
    └── main/
        ├── java/
        │   └── com/assistant/mcp/
        │       ├── McpServerApplication.java
        │       ├── config/
        │       │   └── McpToolConfig.java
        │       └── tools/
        │           ├── WorkspaceTools.java
        │           ├── GmailTools.java
        │           ├── WhatsappTools.java
        │           ├── DeveloperTools.java
        │           └── UniversalBuildTools.java
        └── resources/
            └── application.properties
```

Your exact class names can differ. Make sure every class containing `@Tool` methods is registered in the `ToolCallbackProvider`/tool callback configuration, as appropriate for your Spring AI version.

## Configure the workspace

Edit `src/main/resources/application.properties` (or your existing `application.yml`). Example properties:

```properties
spring.application.name=mcp-assistant-server

spring.ai.mcp.server.name=personal-assistant
spring.ai.mcp.server.version=1.0.0

# STDIO transport for Claude Desktop
spring.ai.mcp.server.stdio=true

# Absolute workspace path (change to a folder that exists on your machine)
assistant.workspace=C:/Users/YOUR_WINDOWS_USER/Desktop/projects
```

Use forward slashes in Windows paths to avoid escaping issues. Create the directory if it does not exist.

**Important:** The workspace is the root boundary intended for file tools and project runners. Pass project paths relative to this root, for example `chat-project` or `python/task-management-api`, not arbitrary absolute paths.

## Build and run

Open PowerShell in the repository root:

```powershell
cd "$HOME\Desktop\mcp-assistant-server"
mvn clean package
```

Expected output includes:

```text
BUILD SUCCESS
```

The executable Spring Boot JAR is:

```text
target\mcp-assistant-server.jar
```

To start it manually:

```powershell
java -jar .\target\mcp-assistant-server.jar
```

For an MCP STDIO server, it may remain running while waiting for the MCP client. **Do not add ordinary log messages or banners to stdout**; stdout is the protocol channel. Configure application logs to stderr or use the framework's supported STDIO logging configuration. A manual launch is primarily useful for diagnostics; Claude Desktop normally launches the process from its configuration.

If Maven reports that it cannot delete the JAR, fully exit Claude Desktop and any Java process using the server, then retry:

```powershell
Get-Process java -ErrorAction SilentlyContinue
```

Stop only the process you have identified as this server, then:

```powershell
mvn clean package
```

## Connect to Claude Desktop on Windows

### 1. Find Claude Desktop's configuration file

The conventional config location for a standard desktop installation is:

```text
%APPDATA%\Claude\claude_desktop_config.json
```

Some Microsoft Store installations use a packaged roaming location. In this setup, the configuration path reported on the machine was:

```text
C:\Users\YOUR_WINDOWS_USER\AppData\Local\Packages\Claude_pzs8sxrjxfjjc\LocalCache\Roaming\Claude\claude_desktop_config.json
```

Use the actual path on your PC. Do not assume the package identifier is identical on every installation.

To open the folder from PowerShell:

```powershell
explorer "$env:LOCALAPPDATA\Packages"
```

Or open the exact config file in Notepad:

```powershell
notepad "$env:LOCALAPPDATA\Packages\Claude_pzs8sxrjxfjjc\LocalCache\Roaming\Claude\claude_desktop_config.json"
```

If that path is not present, search for the file:

```powershell
Get-ChildItem "$env:LOCALAPPDATA\Packages" -Filter claude_desktop_config.json -Recurse -ErrorAction SilentlyContinue
```

### 2. Add the MCP server entry

Back up the existing JSON before editing. Preserve other settings and other MCP servers. Add or merge the `mcpServers` property at the top level:

```json
{
  "mcpServers": {
    "personal-assistant": {
      "command": "java",
      "args": [
        "-jar",
        "C:\\Users\\YOUR_WINDOWS_USER\\Desktop\\mcp-assistant-server\\target\\mcp-assistant-server.jar"
      ]
    }
  }
}
```

Replace `YOUR_WINDOWS_USER` and the JAR path with the actual values. JSON requires backslashes in Windows paths to be escaped (`\\`).

If `mcpServers` already exists, **merge** this entry into it rather than replacing the whole configuration. Do not paste this example over your existing preferences JSON.

If `java` is not found when Claude starts, use the absolute path to `java.exe`, for example:

```json
{
  "mcpServers": {
    "personal-assistant": {
      "command": "C:\\Program Files\\Eclipse Adoptium\\jdk-17.0.17.8-hotspot\\bin\\java.exe",
      "args": [
        "-jar",
        "C:\\Users\\YOUR_WINDOWS_USER\\Desktop\\mcp-assistant-server\\target\\mcp-assistant-server.jar"
      ]
    }
  }
}
```

Check your actual JDK location; do not assume the example directory exists.

### 3. Validate the JSON

PowerShell:

```powershell
$configPath = "$env:LOCALAPPDATA\Packages\Claude_pzs8sxrjxfjjc\LocalCache\Roaming\Claude\claude_desktop_config.json"
Get-Content $configPath -Raw | ConvertFrom-Json
```

For the standard config path, use:

```powershell
$configPath = "$env:APPDATA\Claude\claude_desktop_config.json"
Get-Content $configPath -Raw | ConvertFrom-Json
```

If parsing returns an error, correct the JSON syntax (commas, braces, quotes, and escaped backslashes).

### 4. Restart Claude Desktop completely

1. Save the config.
2. Exit Claude Desktop using its menu or system-tray option.
3. Confirm it is no longer running; if necessary, use Task Manager to close Claude Desktop.
4. Launch Claude Desktop again.
5. Open the MCP/integrations area and inspect the `personal-assistant` server status and its discovered tools. UI labels can vary between Claude Desktop releases.

If the server fails to connect, inspect Claude Desktop's MCP logs and the server launch error. A process that works in a terminal may fail in Claude if the Java executable, working directory, environment, or JAR path differs.

### 5. Verify tool discovery

Ask Claude:

> List the tools exposed by my personal-assistant MCP server and briefly explain what each one does.

Then test harmless operations first:

> Call get_workspace.

> List files at the workspace root.

> Read README.md from the project named demo-project.

Do not test write or command tools against important production data initially.

## Available tools

The MCP tool names are determined by the registered Java methods and their annotations. Depending on which classes are included and registered, the server can expose capabilities like these:

| Tool | Purpose |
|---|---|
| `get_workspace` | Return the configured workspace root. |
| `list_files` | List files and directories at a relative workspace path. |
| `read_file` | Read a UTF-8 text file within the workspace. |
| `write_file` | Create or overwrite a text file within the workspace. |
| `search_files` | Search text across workspace files, excluding configured/generated directories. |
| `prepare_whatsapp_message` | Prepare a WhatsApp message; does not send it by itself. |
| `create_email_draft` | Create/format an email draft; actual Gmail draft creation requires Gmail API OAuth integration. |
| `runMaven` / `runMavenBuild` | Invoke selected Maven build/test actions. |
| `runNpm` / `runNodeBuild` | Invoke selected npm install/build/test actions. |
| `runPythonBuild` | Install requirements, compile Python files, or run pytest. |
| `runGoBuild` | Run Go module tidy, build, or tests. |
| `runRustBuild` | Run Cargo build or tests. |
| `runDotnetBuild` | Run .NET restore/build/test. |
| `runFlutterBuild` | Run Flutter dependency, analyze, or test actions. |

This table is descriptive, not a promise that every method is currently registered. Confirm actual tools from Claude's MCP tool discovery.

## Universal Build & Test Runner

The universal runner is implemented as a set of **allowlisted, stack-specific actions**. It is not an arbitrary shell. The runner should:

1. Resolve a project directory relative to the configured workspace.
2. Verify the expected manifest (`pom.xml`, `package.json`, `requirements.txt`, `go.mod`, `Cargo.toml`, `.csproj`/`.sln`, or `pubspec.yaml`).
3. Accept only a known action for that ecosystem.
4. Launch the corresponding executable with a list of arguments (not shell-concatenated input).
5. Return the process exit code and bounded output.
6. Enforce a timeout and terminate timed-out processes.

### Supported actions in the example implementation

| Stack | Actions |
|---|---|
| Maven | `build` (`clean package`), `test` |
| npm | `install`, `build`, `test` |
| Python | `install` (pip requirements), `compile` (`compileall`), `test` (`pytest`) |
| Go | `tidy`, `build`, `test` |
| Rust | `build`, `test` |
| .NET | `restore`, `build`, `test` |
| Flutter | `dependencies`, `analyze`, `test` |

### Example Claude requests

```text
Inspect the project named task-management-api. Identify its stack from its
manifest, run the appropriate safe build and test actions, report failures,
and suggest a patch. Do not overwrite files unless I approve the change.
```

```text
Run Python compile and pytest for task-management-api. If a test fails,
explain the failure and propose the smallest correction before editing.
```

```text
Run cargo test for rust-service and summarize the failing tests.
```

**Implementation caveat:** a basic `ProcessBuilder` implementation can still have shortcomings such as output buffering, child-process handling, environment inheritance, symlink traversal, and timeout behavior. Review and harden it before using it on untrusted repositories or exposing it to other users.

## Example prompts

### Workspace inspection

```text
Use get_workspace and list_files to inspect my project. Summarize its
structure and identify the main entry point. Do not modify files.
```

### Create a project

```text
Create a minimal FastAPI application in a new folder named sample-api
inside my configured workspace. Add a README, requirements file, health
endpoint, and tests. Then run the allowed Python validation actions.
```

### Fix a build

```text
Inspect the Maven project api-service. Run its test action, analyze the
failure, show me the proposed fix, and apply it only after I approve.
Then rerun the tests.
```

### Prepare communications

```text
Prepare a WhatsApp message to my specified recipient. Do not send it.
```

```text
Draft an email with the subject and content I provide. Do not send it
without explicit approval and a configured Gmail integration.
```

## Security considerations

This server can read or modify local files and start development tools. Treat it as privileged software.

- **Keep the workspace narrow.** Set `assistant.workspace` to a dedicated projects directory, not your entire user profile or drive.
- **Validate paths.** Normalize resolved paths and reject any path that escapes the workspace. For stronger protection, account for symlinks and junctions; lexical `normalize()`/`startsWith()` checks alone do not stop every filesystem escape.
- **Use allowlists.** Do not expose a generic `cmd.exe /c`, PowerShell, or arbitrary shell command tool to an AI client without strong safeguards.
- **Use argument arrays.** Pass executable and arguments separately through `ProcessBuilder`; do not concatenate user-provided strings into shell commands.
- **Review writes.** File creation, overwrite, deletion, dependency installation, and build scripts can have consequences. Prefer explicit approval and backups for destructive actions.
- **Beware dependency scripts.** `npm install`, pip installs, Maven plugins, Cargo build scripts, and similar operations can execute third-party code. Only run them in projects you trust.
- **Restrict output.** Avoid returning secrets, environment variables, credential files, or huge logs to the model. Apply output caps and redaction.
- **Use timeouts and resource limits.** Builds may spawn subprocesses; ensure timeout cleanup terminates descendants as well.
- **Keep credentials out of source.** Use environment variables or a secure secret store. Never commit OAuth tokens, client secrets, `.env` files, or private keys.
- **STDIO discipline.** Protocol output belongs on stdout; diagnostic logs should go to stderr.
- **WhatsApp/Gmail.** Draft/preparation tools are not live integrations. Sending messages requires real provider APIs, authentication, and explicit user authorization.

## Troubleshooting

### Claude does not show the server

- Confirm the JAR exists at the exact configured path.
- Confirm the config JSON parses.
- Confirm the entry is under top-level `mcpServers`.
- Restart Claude Desktop fully.
- Check Claude Desktop MCP logs.
- Try an absolute path to `java.exe`.
- Run `java -jar "path\to\mcp-assistant-server.jar"` in a terminal to inspect startup errors.

### `java` is not recognized

Use the full path to `java.exe` in the MCP configuration or ensure the JDK `bin` directory is on the PATH available to Claude Desktop.

### Maven cannot delete `target\*.jar`

Claude or a Java process may still hold the JAR open. Exit Claude Desktop, identify the process, stop the appropriate server process, and rerun `mvn clean package`.

### Tool is not discovered

- Confirm its class is a Spring component or otherwise registered.
- Confirm the tool method has the correct `@Tool` annotation for the Spring AI version in `pom.xml`.
- Confirm the callback provider includes that tool object.
- Rebuild the JAR and restart Claude Desktop.
- Inspect startup logs for annotation/API mismatches.

### `python`, `npm`, `go`, `cargo`, or `dotnet` is not found

Install the corresponding SDK and ensure it is on PATH. Claude Desktop may inherit a different environment than an already-open terminal; restart it after PATH changes or use carefully configured executable paths.

### STDIO protocol errors / unexpected output

Ensure no `System.out.println`, startup banner, or custom console output is emitted by application code. STDIO MCP servers must reserve stdout for protocol traffic.

## Development and contribution

1. Fork the repository.
2. Create a feature branch.
3. Keep new tool methods narrowly scoped and allowlisted.
4. Add tests for path traversal, invalid actions, timeout handling, and command exit codes.
5. Run `mvn clean verify`.
6. Submit a pull request with the change and security implications.

Suggested future improvements:

- Automated manifest-based stack detection.
- Per-tool approval controls.
- Safer process output streaming and descendant process termination.
- Symlink-aware workspace confinement.
- Unit and integration tests for each runner.
- Real Gmail OAuth integration with draft creation.
- WhatsApp Business Cloud API integration with explicit send confirmation.
- Structured build results (exit code, duration, stdout/stderr, timeout state).
- Optional Docker/containerized build execution for isolation.


