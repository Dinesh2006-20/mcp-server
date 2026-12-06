package com.assistant.mcp.tools;


import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Component
public class WorkspaceTools {

    private final Path workspace;

    public WorkspaceTools(
            @Value("${assistant.workspace}") String workspacePath
    ) {
        this.workspace = Paths.get(workspacePath)
                .toAbsolutePath()
                .normalize();
    }

    private Path getSafePath(String relativePath) {

        Path resolvedPath = workspace
                .resolve(relativePath)
                .normalize();

        if (!resolvedPath.startsWith(workspace)) {
            throw new SecurityException(
                    "Access outside the workspace is not allowed."
            );
        }

        return resolvedPath;
    }


    @Tool(
            name = "list_files",
            description = "List files and directories inside the configured workspace. Use '.' for the workspace root."
    )
    public List<String> listFiles(

            @ToolParam(
                    description = "Relative directory path. Use '.' for the workspace root.",
                    required = true
            )
            String path

    ) throws IOException {

        Path directory = getSafePath(path);

        if (!Files.exists(directory)) {
            throw new IllegalArgumentException(
                    "Directory does not exist: " + path
            );
        }

        if (!Files.isDirectory(directory)) {
            throw new IllegalArgumentException(
                    "Path is not a directory: " + path
            );
        }

        try (Stream<Path> stream = Files.list(directory)) {

            return stream
                    .map(file -> {

                        String relative =
                                workspace.relativize(file).toString();

                        if (Files.isDirectory(file)) {
                            return "[DIR] " + relative;
                        }

                        return "[FILE] " + relative;
                    })
                    .sorted()
                    .collect(Collectors.toList());
        }
    }


    @Tool(
            name = "read_file",
            description = "Read the contents of a text file inside the workspace. Use this for Java files, JavaScript files, configuration files, logs, and source code."
    )
    public String readFile(

            @ToolParam(
                    description = "Relative file path inside the workspace.",
                    required = true
            )
            String path

    ) throws IOException {

        Path file = getSafePath(path);

        if (!Files.exists(file)) {
            throw new IllegalArgumentException(
                    "File does not exist: " + path
            );
        }

        if (!Files.isRegularFile(file)) {
            throw new IllegalArgumentException(
                    "Path is not a regular file."
            );
        }

        return Files.readString(
                file,
                StandardCharsets.UTF_8
        );
    }


    @Tool(
            name = "write_file",
            description = "Create or overwrite a text file inside the workspace. Use this to create source code or fix existing code."
    )
    public String writeFile(

            @ToolParam(
                    description = "Relative file path inside the workspace.",
                    required = true
            )
            String path,

            @ToolParam(
                    description = "Complete content to write into the file.",
                    required = true
            )
            String content

    ) throws IOException {

        Path file = getSafePath(path);

        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }

        Files.writeString(
                file,
                content,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING
        );

        return "Successfully wrote file: "
                + workspace.relativize(file);
    }


    @Tool(
            name = "search_files",
            description = "Search for text inside source files in the workspace. Useful for finding classes, methods, errors, configuration, and specific code."
    )
    public List<String> searchFiles(

            @ToolParam(
                    description = "Text to search for.",
                    required = true
            )
            String searchText

    ) throws IOException {

        try (Stream<Path> stream = Files.walk(workspace)) {

            return stream

                    .filter(Files::isRegularFile)

                    .filter(file ->
                            !file.toString().contains(".git")
                    )

                    .filter(file ->
                            !file.toString().contains("node_modules")
                    )

                    .filter(file ->
                            !file.toString().contains("target")
                    )

                    .filter(file -> {

                        try {

                            String content = Files.readString(
                                    file,
                                    StandardCharsets.UTF_8
                            );

                            return content.contains(searchText);

                        } catch (Exception exception) {
                            return false;
                        }
                    })

                    .map(file ->
                            workspace.relativize(file).toString()
                    )

                    .limit(100)

                    .collect(Collectors.toList());
        }
    }


    @Tool(
            name = "get_workspace",
            description = "Get the absolute path of the configured workspace."
    )
    public String getWorkspace() {
        return workspace.toString();
    }
}