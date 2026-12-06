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
public class DeveloperTools {

    private final Path workspace;

    public DeveloperTools(
            @Value("${assistant.workspace}") String workspacePath
    ) {
        this.workspace = Paths.get(workspacePath)
                .toAbsolutePath()
                .normalize();
    }

    private Path getSafeProjectPath(String relativePath) {

        Path projectPath = workspace
                .resolve(relativePath)
                .normalize();

        if (!projectPath.startsWith(workspace)) {
            throw new SecurityException(
                    "Access outside the workspace is not allowed."
            );
        }

        if (!Files.exists(projectPath)) {
            throw new IllegalArgumentException(
                    "Project does not exist: " + relativePath
            );
        }

        if (!Files.isDirectory(projectPath)) {
            throw new IllegalArgumentException(
                    "Project path must be a directory."
            );
        }

        return projectPath;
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

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(
                        process.getInputStream(),
                        StandardCharsets.UTF_8
                )
        )) {

            String line;

            while ((line = reader.readLine()) != null) {

                output.append(line)
                        .append(System.lineSeparator());

                // Prevent enormous responses
                if (output.length() > 20000) {

                    output.append(
                            "\n--- OUTPUT TRUNCATED ---"
                    );

                    break;
                }
            }
        }

        boolean finished = process.waitFor(
                120,
                TimeUnit.SECONDS
        );

        if (!finished) {

            process.destroyForcibly();

            return """
                    COMMAND TIMEOUT

                    Command exceeded 120 seconds.

                    Output:

                    %s
                    """.formatted(output);
        }

        return """
                COMMAND FINISHED

                Exit Code: %d

                Output:

                %s
                """.formatted(
                process.exitValue(),
                output
        );
    }


    // ============================================================
    // NPM
    // ============================================================

    @Tool(
            description = """
            Run safe npm commands inside a Node.js, React or Vite project.

            Allowed commands:
            install
            run build
            run test

            Use run build to build React or Vite projects.
            """
    )
    public String runNpm(

            @ToolParam(
                    description = "Relative project path inside the workspace."
            )
            String projectPath,

            @ToolParam(
                    description = "npm command: install, run build, or run test."
            )
            String npmCommand

    ) throws IOException, InterruptedException {

        Path project = getSafeProjectPath(projectPath);

        if (!Files.exists(project.resolve("package.json"))) {

            throw new IllegalArgumentException(
                    "package.json not found in this project."
            );
        }

        List<String> command = new ArrayList<>();

        command.add("npm");

        switch (npmCommand.trim()) {

            case "install" -> command.add("install");

            case "run build" -> {
                command.add("run");
                command.add("build");
            }

            case "run test" -> {
                command.add("run");
                command.add("test");
            }

            default -> throw new SecurityException(
                    "npm command not allowed. Allowed: install, run build, run test"
            );
        }

        return executeCommand(command, project);
    }


    // ============================================================
    // GIT STATUS
    // ============================================================

    @Tool(
            description = """
            Show the current Git status of a project.
            Displays modified, staged and untracked files.
            """
    )
    public String gitStatus(

            @ToolParam(
                    description = "Relative project path inside the workspace."
            )
            String projectPath

    ) throws IOException, InterruptedException {

        Path project = getSafeProjectPath(projectPath);

        return executeCommand(
                List.of("git", "status"),
                project
        );
    }


    // ============================================================
    // GIT DIFF
    // ============================================================

    @Tool(
            description = """
            Show uncommitted Git changes in a project.
            Use this to inspect code changes.
            """
    )
    public String gitDiff(

            @ToolParam(
                    description = "Relative project path inside the workspace."
            )
            String projectPath

    ) throws IOException, InterruptedException {

        Path project = getSafeProjectPath(projectPath);

        return executeCommand(
                List.of("git", "diff"),
                project
        );
    }


    // ============================================================
    // GIT LOG
    // ============================================================

    @Tool(
            description = """
            Show the latest Git commits in a project.
            """
    )
    public String gitLog(

            @ToolParam(
                    description = "Relative project path inside the workspace."
            )
            String projectPath

    ) throws IOException, InterruptedException {

        Path project = getSafeProjectPath(projectPath);

        return executeCommand(
                List.of(
                        "git",
                        "log",
                        "--oneline",
                        "-10"
                ),
                project
        );
    }


    // ============================================================
    // DETECT PROJECT TYPE
    // ============================================================

    @Tool(
            description = """
            Detect the technology and project type.

            Detects Spring Boot, Maven, Gradle, React,
            Vite, Node.js and other common project structures.
            """
    )
    public String detectProjectType(

            @ToolParam(
                    description = "Relative project path inside the workspace."
            )
            String projectPath

    ) throws IOException {

        Path project = getSafeProjectPath(projectPath);

        List<String> detected = new ArrayList<>();

        if (Files.exists(project.resolve("pom.xml"))) {

            detected.add("Maven project");

            String pom = Files.readString(
                    project.resolve("pom.xml")
            );

            if (pom.contains("spring-boot")) {

                detected.add("Spring Boot project");
            }
        }

        if (Files.exists(project.resolve("build.gradle"))
                || Files.exists(project.resolve("build.gradle.kts"))) {

            detected.add("Gradle project");
        }

        if (Files.exists(project.resolve("package.json"))) {

            detected.add("Node.js project");

            String packageJson = Files.readString(
                    project.resolve("package.json")
            );

            if (packageJson.contains("\"react\"")) {

                detected.add("React project");
            }

            if (packageJson.contains("\"vite\"")) {

                detected.add("Vite project");
            }

            if (packageJson.contains("\"next\"")) {

                detected.add("Next.js project");
            }

            if (packageJson.contains("\"angular\"")) {

                detected.add("Angular project");
            }
        }

        if (Files.exists(project.resolve(".git"))) {

            detected.add("Git repository");
        }

        if (detected.isEmpty()) {

            detected.add("Unknown project type");
        }

        return """
                PROJECT INFORMATION

                Path: %s

                Detected:

                %s
                """.formatted(
                project,
                String.join(
                        System.lineSeparator(),
                        detected
                )
        );
    }
}
