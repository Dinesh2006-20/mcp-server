package com.assistant.mcp.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class UniversalBuildTools {

    private final Path workspace;

    public UniversalBuildTools(
            @Value("${assistant.workspace}") String workspacePath
    ) {
        this.workspace = Paths.get(workspacePath)
                .toAbsolutePath()
                .normalize();
    }

    // ============================================================
    // SECURITY: ONLY ALLOW PROJECTS INSIDE WORKSPACE
    // ============================================================

    private Path getSafeProjectPath(String relativePath) {

        Path project = workspace
                .resolve(relativePath)
                .normalize();

        if (!project.startsWith(workspace)) {
            throw new SecurityException(
                    "Access outside the configured workspace is not allowed."
            );
        }

        if (!Files.exists(project)) {
            throw new IllegalArgumentException(
                    "Project does not exist: " + relativePath
            );
        }

        if (!Files.isDirectory(project)) {
            throw new IllegalArgumentException(
                    "Project path must be a directory."
            );
        }

        return project;
    }

    // ============================================================
    // SAFE COMMAND EXECUTION
    // ============================================================

    private String executeCommand(
            List<String> command,
            Path project
    ) throws IOException, InterruptedException {

        ProcessBuilder builder = new ProcessBuilder(command);

        builder.directory(project.toFile());

        builder.redirectErrorStream(true);

        Process process = builder.start();

        StringBuilder output = new StringBuilder();

        try (
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(
                                process.getInputStream(),
                                StandardCharsets.UTF_8
                        )
                )
        ) {

            String line;

            while ((line = reader.readLine()) != null) {

                output.append(line)
                        .append(System.lineSeparator());

                // Prevent huge MCP responses
                if (output.length() > 30000) {
                    output.append(
                            "\n--- OUTPUT TRUNCATED AT 30000 CHARACTERS ---"
                    );
                    break;
                }
            }
        }

        boolean finished = process.waitFor(
                5,
                TimeUnit.MINUTES
        );

        if (!finished) {

            process.destroyForcibly();

            return """
                    COMMAND TIMEOUT

                    Command exceeded 5 minutes.

                    Output:

                    %s
                    """.formatted(output);
        }

        return """
                COMMAND FINISHED

                Exit Code: %d

                Command:

                %s

                Output:

                %s
                """.formatted(
                process.exitValue(),
                String.join(" ", command),
                output
        );
    }

    // ============================================================
    // MAVEN / JAVA
    // ============================================================

    @Tool(
            description = """
            Build or test a Maven Java project.

            Actions:
            build - run clean package
            test - run test
            """
    )
    public String runMavenBuild(

            @ToolParam(description = "Relative project path inside the workspace.")
            String projectPath,

            @ToolParam(description = "Action: build or test.")
            String action

    ) throws IOException, InterruptedException {

        Path project = getSafeProjectPath(projectPath);

        if (!Files.exists(project.resolve("pom.xml"))) {
            throw new IllegalArgumentException(
                    "pom.xml was not found."
            );
        }

        List<String> command = new ArrayList<>();

        // Prefer Maven Wrapper
        if (Files.exists(project.resolve("mvnw.cmd"))) {

            command.add("mvnw.cmd");

        } else {

            command.add("mvn");
        }

        switch (action.trim().toLowerCase()) {

            case "build" -> {
                command.add("clean");
                command.add("package");
            }

            case "test" -> {
                command.add("test");
            }

            default -> throw new IllegalArgumentException(
                    "Allowed actions: build, test"
            );
        }

        return executeCommand(command, project);
    }

    // ============================================================
    // NPM / NODE / REACT / VITE / NEXT
    // ============================================================

    @Tool(
            description = """
            Install, build or test a Node.js project.

            Supports Node.js, React, Vite, Next.js and similar npm projects.

            Actions:
            install
            build
            test
            """
    )
    public String runNodeBuild(

            @ToolParam(description = "Relative project path inside the workspace.")
            String projectPath,

            @ToolParam(description = "Action: install, build or test.")
            String action

    ) throws IOException, InterruptedException {

        Path project = getSafeProjectPath(projectPath);

        if (!Files.exists(project.resolve("package.json"))) {
            throw new IllegalArgumentException(
                    "package.json was not found."
            );
        }

        List<String> command = new ArrayList<>();

        command.add("npm");

        switch (action.trim().toLowerCase()) {

            case "install" -> command.add("install");

            case "build" -> {
                command.add("run");
                command.add("build");
            }

            case "test" -> {
                command.add("test");
            }

            default -> throw new IllegalArgumentException(
                    "Allowed actions: install, build, test"
            );
        }

        return executeCommand(command, project);
    }

    // ============================================================
    // PYTHON
    // ============================================================

    @Tool(
            description = """
            Install dependencies, compile or test a Python project.

            Actions:
            install
            compile
            test
            """
    )
    public String runPythonBuild(

            @ToolParam(description = "Relative project path inside the workspace.")
            String projectPath,

            @ToolParam(description = "Action: install, compile or test.")
            String action

    ) throws IOException, InterruptedException {

        Path project = getSafeProjectPath(projectPath);

        String python = isWindows()
                ? "python"
                : "python3";

        List<String> command = new ArrayList<>();

        switch (action.trim().toLowerCase()) {

            case "install" -> {

                if (!Files.exists(
                        project.resolve("requirements.txt")
                )) {
                    throw new IllegalArgumentException(
                            "requirements.txt was not found."
                    );
                }

                command.add(python);
                command.add("-m");
                command.add("pip");
                command.add("install");
                command.add("-r");
                command.add("requirements.txt");
            }

            case "compile" -> {

                command.add(python);
                command.add("-m");
                command.add("compileall");
                command.add(".");
            }

            case "test" -> {

                command.add(python);
                command.add("-m");
                command.add("pytest");
            }

            default -> throw new IllegalArgumentException(
                    "Allowed actions: install, compile, test"
            );
        }

        return executeCommand(command, project);
    }

    // ============================================================
    // GO
    // ============================================================

    @Tool(
            description = """
            Build, test or prepare a Go project.

            Actions:
            tidy
            build
            test
            """
    )
    public String runGoBuild(

            @ToolParam(description = "Relative project path inside the workspace.")
            String projectPath,

            @ToolParam(description = "Action: tidy, build or test.")
            String action

    ) throws IOException, InterruptedException {

        Path project = getSafeProjectPath(projectPath);

        if (!Files.exists(project.resolve("go.mod"))) {
            throw new IllegalArgumentException(
                    "go.mod was not found."
            );
        }

        List<String> command = new ArrayList<>();

        command.add("go");

        switch (action.trim().toLowerCase()) {

            case "tidy" -> {
                command.add("mod");
                command.add("tidy");
            }

            case "build" -> {
                command.add("build");
                command.add("./...");
            }

            case "test" -> {
                command.add("test");
                command.add("./...");
            }

            default -> throw new IllegalArgumentException(
                    "Allowed actions: tidy, build, test"
            );
        }

        return executeCommand(command, project);
    }

    // ============================================================
    // RUST / CARGO
    // ============================================================

    @Tool(
            description = """
            Build or test a Rust Cargo project.

            Actions:
            build
            test
            """
    )
    public String runRustBuild(

            @ToolParam(description = "Relative project path inside the workspace.")
            String projectPath,

            @ToolParam(description = "Action: build or test.")
            String action

    ) throws IOException, InterruptedException {

        Path project = getSafeProjectPath(projectPath);

        if (!Files.exists(project.resolve("Cargo.toml"))) {
            throw new IllegalArgumentException(
                    "Cargo.toml was not found."
            );
        }

        List<String> command = new ArrayList<>();

        command.add("cargo");

        switch (action.trim().toLowerCase()) {

            case "build" -> command.add("build");

            case "test" -> command.add("test");

            default -> throw new IllegalArgumentException(
                    "Allowed actions: build, test"
            );
        }

        return executeCommand(command, project);
    }

    // ============================================================
    // .NET
    // ============================================================

    @Tool(
            description = """
            Restore, build or test a .NET project.

            Actions:
            restore
            build
            test
            """
    )
    public String runDotnetBuild(

            @ToolParam(description = "Relative project path inside the workspace.")
            String projectPath,

            @ToolParam(description = "Action: restore, build or test.")
            String action

    ) throws IOException, InterruptedException {

        Path project = getSafeProjectPath(projectPath);

        boolean dotnetProject = Files.walk(project, 2)
                .anyMatch(path ->
                        path.toString().endsWith(".csproj")
                                || path.toString().endsWith(".sln")
                );

        if (!dotnetProject) {
            throw new IllegalArgumentException(
                    "No .NET project (.csproj or .sln) was found."
            );
        }

        List<String> command = new ArrayList<>();

        command.add("dotnet");

        switch (action.trim().toLowerCase()) {

            case "restore" -> command.add("restore");

            case "build" -> command.add("build");

            case "test" -> command.add("test");

            default -> throw new IllegalArgumentException(
                    "Allowed actions: restore, build, test"
            );
        }

        return executeCommand(command, project);
    }

    // ============================================================
    // FLUTTER
    // ============================================================

    @Tool(
            description = """
            Get dependencies, analyze or test a Flutter project.

            Actions:
            dependencies
            analyze
            test
            """
    )
    public String runFlutterBuild(

            @ToolParam(description = "Relative project path inside the workspace.")
            String projectPath,

            @ToolParam(description = "Action: dependencies, analyze or test.")
            String action

    ) throws IOException, InterruptedException {

        Path project = getSafeProjectPath(projectPath);

        if (!Files.exists(project.resolve("pubspec.yaml"))) {
            throw new IllegalArgumentException(
                    "pubspec.yaml was not found."
            );
        }

        List<String> command = new ArrayList<>();

        command.add("flutter");

        switch (action.trim().toLowerCase()) {

            case "dependencies" -> {
                command.add("pub");
                command.add("get");
            }

            case "analyze" -> command.add("analyze");

            case "test" -> command.add("test");

            default -> throw new IllegalArgumentException(
                    "Allowed actions: dependencies, analyze, test"
            );
        }

        return executeCommand(command, project);
    }

    // ============================================================
    // WINDOWS DETECTION
    // ============================================================

    private boolean isWindows() {

        return System.getProperty("os.name")
                .toLowerCase()
                .contains("win");
    }
}