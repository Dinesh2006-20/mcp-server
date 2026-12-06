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
public class UniversalDeveloperTools {

    private final Path workspace;

    public UniversalDeveloperTools(
            @Value("${assistant.workspace}") String workspacePath
    ) {
        this.workspace = Paths.get(workspacePath)
                .toAbsolutePath()
                .normalize();
    }


    private Path getSafePath(String relativePath) {

        Path path = workspace
                .resolve(relativePath)
                .normalize();

        if (!path.startsWith(workspace)) {

            throw new SecurityException(
                    "Access outside workspace is not allowed."
            );
        }

        return path;
    }


    private String execute(
            List<String> command,
            Path directory
    ) throws IOException, InterruptedException {

        ProcessBuilder builder =
                new ProcessBuilder(command);

        builder.directory(directory.toFile());

        builder.redirectErrorStream(true);

        Process process = builder.start();

        StringBuilder output = new StringBuilder();

        try (
                BufferedReader reader =
                        new BufferedReader(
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

                if (output.length() > 30000) {

                    output.append(
                            "\n--- OUTPUT TRUNCATED ---"
                    );

                    break;
                }
            }
        }


        boolean finished =
                process.waitFor(
                        180,
                        TimeUnit.SECONDS
                );

        if (!finished) {

            process.destroyForcibly();

            return """
                    COMMAND TIMEOUT

                    Command exceeded 180 seconds.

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


    // =====================================================
    // CHECK DEVELOPMENT TOOLS
    // =====================================================

    @Tool(
            description = """
            Check whether a development command is installed.

            Examples:
            java
            mvn
            npm
            node
            python
            pip
            git
            docker
            go
            flutter
            rustc
            cargo
            """
    )
    public String checkDevelopmentTool(

            @ToolParam(
                    description =
                            "Development command to check."
            )
            String tool

    ) throws IOException, InterruptedException {

        List<String> allowedTools = List.of(

                "java",
                "javac",
                "mvn",
                "npm",
                "node",
                "python",
                "pip",
                "git",
                "docker",
                "go",
                "flutter",
                "rustc",
                "cargo"

        );


        if (!allowedTools.contains(tool)) {

            throw new SecurityException(
                    "Tool checking is not allowed for: "
                            + tool
            );
        }


        List<String> command;

        if (System.getProperty("os.name")
                .toLowerCase()
                .contains("win")) {

            command = List.of(
                    "cmd",
                    "/c",
                    tool,
                    "--version"
            );

        } else {

            command = List.of(
                    tool,
                    "--version"
            );
        }


        return execute(
                command,
                workspace
        );
    }


    // =====================================================
    // CREATE PROJECT DIRECTORY
    // =====================================================

    @Tool(
            description = """
            Create a new project directory inside
            the configured workspace.

            This only creates the directory.
            """
    )
    public String createProjectDirectory(

            @ToolParam(
                    description =
                            "New project folder name or relative path."
            )
            String projectPath

    ) throws IOException {

        Path project =
                getSafePath(projectPath);

        Files.createDirectories(project);

        return """
                PROJECT DIRECTORY CREATED

                %s
                """.formatted(project);
    }


    // =====================================================
    // CREATE DIRECTORIES
    // =====================================================

    @Tool(
            description = """
            Create one or more directories inside
            the configured workspace.

            Useful for creating project structures.
            """
    )
    public String createDirectories(

            @ToolParam(
                    description =
                            "List of relative directory paths."
            )
            List<String> directories

    ) throws IOException {

        List<String> created =
                new ArrayList<>();

        for (String directory : directories) {

            Path path =
                    getSafePath(directory);

            Files.createDirectories(path);

            created.add(
                    workspace
                            .relativize(path)
                            .toString()
            );
        }


        return """
                DIRECTORIES CREATED

                %s
                """.formatted(
                String.join(
                        System.lineSeparator(),
                        created
                )
        );
    }
}