package com.assistant.mcp.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Component
public class CommandTools {

    private final Path workspace;

    public CommandTools(
            @Value("${assistant.workspace}") String workspacePath
    ) {
        this.workspace = Paths
                .get(workspacePath)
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

        return projectPath;
    }


    @Tool(
            description = """
            Run Maven build commands for a project inside the configured workspace.

            Supported Maven goals include:
            clean
            compile
            test
            package
            install
            spring-boot:run

            Example project path:
            chat-project

            Example goals:
            clean package
            """
    )
    public String runMaven(

            @ToolParam(
                    description = "Relative path of the Maven project inside the workspace."
            )
            String projectPath,

            @ToolParam(
                    description = "Maven goals to execute. Example: clean package"
            )
            String goals

    ) throws IOException, InterruptedException {

        Path project = getSafeProjectPath(projectPath);

        if (!Files.exists(project)) {
            throw new IllegalArgumentException(
                    "Project directory does not exist: " + projectPath
            );
        }

        if (!Files.isDirectory(project)) {
            throw new IllegalArgumentException(
                    "Project path is not a directory."
            );
        }

        Path pomFile = project.resolve("pom.xml");

        if (!Files.exists(pomFile)) {
            throw new IllegalArgumentException(
                    "pom.xml was not found in: " + projectPath
            );
        }


        String[] allowedGoals = {
                "clean",
                "compile",
                "test",
                "package",
                "install",
                "spring-boot:run"
        };


        for (String goal : goals.split("\\s+")) {

            boolean allowed = false;

            for (String allowedGoal : allowedGoals) {

                if (allowedGoal.equals(goal)) {
                    allowed = true;
                    break;
                }
            }

            if (!allowed) {
                throw new SecurityException(
                        "Maven goal is not allowed: " + goal
                );
            }
        }


        ProcessBuilder processBuilder =
                new ProcessBuilder();

        StringBuilder commandOutput = new StringBuilder();

        // Windows
        if (System.getProperty("os.name")
                .toLowerCase()
                .contains("win")) {

            processBuilder.command(
                    buildWindowsCommand(project, goals)
            );

        } else {

            processBuilder.command(
                    buildLinuxCommand(project, goals)
            );
        }


        processBuilder.directory(project.toFile());

        processBuilder.redirectErrorStream(true);


        Process process = processBuilder.start();


        try (BufferedReader reader =
                     new BufferedReader(
                             new InputStreamReader(
                                     process.getInputStream()
                             )
                     )) {

            String line;

            while ((line = reader.readLine()) != null) {

                commandOutput
                        .append(line)
                        .append("\n");
            }
        }


        int exitCode = process.waitFor();


        String output = commandOutput.toString();


        // Limit huge output
        if (output.length() > 15000) {

            output =
                    output.substring(
                            output.length() - 15000
                    );
        }


        return """
                MAVEN COMMAND FINISHED

                Project: %s

                Goals: %s

                Exit Code: %d

                Output:

                %s
                """.formatted(
                projectPath,
                goals,
                exitCode,
                output
        );
    }


    private String[] buildWindowsCommand(
            Path project,
            String goals
    ) {

        Path mvnw = project.resolve("mvnw.cmd");

        if (Files.exists(mvnw)) {

            String[] goalArray =
                    goals.split("\\s+");

            String[] command =
                    new String[goalArray.length + 1];

            command[0] = "mvnw.cmd";

            System.arraycopy(
                    goalArray,
                    0,
                    command,
                    1,
                    goalArray.length
            );

            return command;
        }


        String[] goalArray =
                goals.split("\\s+");

        String[] command =
                new String[goalArray.length + 1];

        command[0] = "mvn";

        System.arraycopy(
                goalArray,
                0,
                command,
                1,
                goalArray.length
        );

        return command;
    }


    private String[] buildLinuxCommand(
            Path project,
            String goals
    ) {

        Path mvnw = project.resolve("mvnw");

        String[] goalArray =
                goals.split("\\s+");

        String[] command =
                new String[goalArray.length + 1];


        if (Files.exists(mvnw)) {

            command[0] = "./mvnw";

        } else {

            command[0] = "mvn";
        }


        System.arraycopy(
                goalArray,
                0,
                command,
                1,
                goalArray.length
        );

        return command;
    }
}
