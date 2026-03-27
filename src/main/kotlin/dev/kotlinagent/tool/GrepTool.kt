package dev.kotlinagent.tool

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.file.FileSystems
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

class GrepTool(private val workingDirectory: File = File(".")) : Tool {
    override val name = "grep"
    override val description =
        "Search file contents using a regex pattern. Returns matching file paths or matching lines with line numbers."

    override val parameters =
        ToolParameters(
            properties =
                mapOf(
                    "pattern" to ToolProperty(type = "string", description = "Regex pattern to search for"),
                    "glob" to ToolProperty(type = "string", description = "Glob pattern to filter files (e.g., *.kt, *.md)"),
                    "output_mode" to
                        ToolProperty(
                            type = "string",
                            description = "Output mode: files_with_matches (default) or content",
                            enum = listOf("files_with_matches", "content"),
                        ),
                    "context_lines" to
                        ToolProperty(
                            type = "integer",
                            description = "Number of context lines to show before and after each match (only for content mode)",
                        ),
                ),
            required = listOf("pattern"),
        )

    override suspend fun execute(arguments: JsonObject): ToolResult {
        val pattern = arguments["pattern"]!!.jsonPrimitive.content
        val globPattern = arguments["glob"]?.jsonPrimitive?.content
        val outputMode = arguments["output_mode"]?.jsonPrimitive?.content ?: "files_with_matches"
        val contextLines = arguments["context_lines"]?.jsonPrimitive?.int ?: 0

        val regex =
            try {
                Regex(pattern)
            } catch (e: Exception) {
                return ToolResult(output = "Error: Invalid regex pattern: ${e.message}", isError = true)
            }

        val rootPath = workingDirectory.toPath()
        val globMatcher =
            globPattern?.let {
                FileSystems.getDefault().getPathMatcher("glob:$it")
            }

        val filesToSearch = collectFiles(rootPath, globMatcher)

        return when (outputMode) {
            "content" -> searchContent(filesToSearch, regex, rootPath, contextLines)
            else -> searchFilesOnly(filesToSearch, regex, rootPath)
        }
    }

    private fun collectFiles(
        rootPath: Path,
        globMatcher: java.nio.file.PathMatcher?,
    ): List<Path> {
        val files = mutableListOf<Path>()

        Files.walkFileTree(
            rootPath,
            object : SimpleFileVisitor<Path>() {
                override fun visitFile(
                    file: Path,
                    attrs: BasicFileAttributes,
                ): FileVisitResult {
                    if (globMatcher != null) {
                        val fileName = file.fileName
                        if (fileName != null && globMatcher.matches(fileName)) {
                            files.add(file)
                        }
                    } else {
                        files.add(file)
                    }
                    return FileVisitResult.CONTINUE
                }

                override fun visitFileFailed(
                    file: Path,
                    exc: java.io.IOException,
                ): FileVisitResult = FileVisitResult.CONTINUE
            },
        )

        return files
    }

    private fun searchFilesOnly(
        files: List<Path>,
        regex: Regex,
        rootPath: Path,
    ): ToolResult {
        val matchingFiles = mutableListOf<String>()

        for (file in files) {
            try {
                val content = Files.readString(file)
                if (regex.containsMatchIn(content)) {
                    matchingFiles.add(rootPath.relativize(file).toString())
                }
            } catch (_: Exception) {
                // Skip binary or unreadable files
            }
        }

        if (matchingFiles.isEmpty()) {
            return ToolResult(output = "No matches found for pattern: ${regex.pattern}")
        }

        return ToolResult(output = matchingFiles.joinToString("\n"))
    }

    private fun searchContent(
        files: List<Path>,
        regex: Regex,
        rootPath: Path,
        contextLines: Int,
    ): ToolResult {
        val results = StringBuilder()

        for (file in files) {
            try {
                val lines = Files.readAllLines(file)
                val matchingLineIndices = mutableSetOf<Int>()

                for ((index, line) in lines.withIndex()) {
                    if (regex.containsMatchIn(line)) {
                        matchingLineIndices.add(index)
                    }
                }

                if (matchingLineIndices.isEmpty()) continue

                val relativePath = rootPath.relativize(file).toString()
                results.appendLine(relativePath)

                // Collect all line indices to display (matches + context)
                val linesToShow = mutableSetOf<Int>()
                for (matchIndex in matchingLineIndices) {
                    val start = (matchIndex - contextLines).coerceAtLeast(0)
                    val end = (matchIndex + contextLines).coerceAtMost(lines.size - 1)
                    for (i in start..end) {
                        linesToShow.add(i)
                    }
                }

                for (lineIndex in linesToShow.sorted()) {
                    val lineNum = lineIndex + 1
                    results.appendLine("$lineNum:${lines[lineIndex]}")
                }

                results.appendLine()
            } catch (_: Exception) {
                // Skip binary or unreadable files
            }
        }

        val output = results.toString().trimEnd()
        if (output.isEmpty()) {
            return ToolResult(output = "No matches found for pattern: ${regex.pattern}")
        }

        return ToolResult(output = output)
    }
}
