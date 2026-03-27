package dev.kotlinagent.tool

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.file.FileSystems
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

class GlobTool(private val workingDirectory: File = File(".")) : Tool {
    override val name = "glob"
    override val description =
        "Find files matching a glob pattern. Returns paths sorted by modification time."

    override val parameters =
        ToolParameters(
            properties =
                mapOf(
                    "pattern" to ToolProperty(type = "string", description = "Glob pattern to match files (e.g., **/*.kt, src/**/*.md)"),
                ),
            required = listOf("pattern"),
        )

    override suspend fun execute(arguments: JsonObject): ToolResult {
        val pattern = arguments["pattern"]!!.jsonPrimitive.content
        val rootPath = workingDirectory.toPath()
        val matcher = FileSystems.getDefault().getPathMatcher("glob:$pattern")

        val matchingFiles = mutableListOf<Path>()

        Files.walkFileTree(
            rootPath,
            object : SimpleFileVisitor<Path>() {
                override fun visitFile(
                    file: Path,
                    attrs: BasicFileAttributes,
                ): FileVisitResult {
                    val relativePath = rootPath.relativize(file)
                    if (matcher.matches(relativePath)) {
                        matchingFiles.add(file)
                    }
                    return FileVisitResult.CONTINUE
                }

                override fun visitFileFailed(
                    file: Path,
                    exc: java.io.IOException,
                ): FileVisitResult = FileVisitResult.CONTINUE
            },
        )

        if (matchingFiles.isEmpty()) {
            return ToolResult(output = "No files matched pattern: $pattern")
        }

        // Sort by modification time, most recent first
        val sorted =
            matchingFiles.sortedByDescending { path ->
                Files.getLastModifiedTime(path).toMillis()
            }

        val output =
            sorted.joinToString("\n") { path ->
                rootPath.relativize(path).toString()
            }

        return ToolResult(output = output)
    }
}
