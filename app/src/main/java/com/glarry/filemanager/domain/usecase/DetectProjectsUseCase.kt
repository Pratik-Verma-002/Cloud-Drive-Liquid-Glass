package com.glarry.filemanager.domain.usecase

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

data class ProjectInfo(
    val id: String,
    val name: String,
    val path: String,
    val type: String,
    val fileCount: Int,
    val lastModified: Long
)

class DetectProjectsUseCase {

    suspend fun findProjects(searchRoots: List<File>): List<ProjectInfo> = withContext(Dispatchers.IO) {
        val projects = mutableListOf<ProjectInfo>()
        val visited = HashSet<String>()

        for (root in searchRoots) {
            currentCoroutineContext().ensureActive()
            if (root.exists() && root.isDirectory) {
                scanDirectory(root, projects, visited, depth = 0, maxDepth = 2)
            }
        }

        projects.distinctBy { it.path }.sortedByDescending { it.lastModified }
    }

    private suspend fun scanDirectory(
        dir: File,
        list: MutableList<ProjectInfo>,
        visited: MutableSet<String>,
        depth: Int,
        maxDepth: Int
    ) {
        currentCoroutineContext().ensureActive()
        if (!dir.exists() || !dir.isDirectory || depth > maxDepth || list.size >= 40) return
        val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
        if (!visited.add(canonical)) return
        val children = dir.listFiles() ?: return

        var detectedType: String? = null
        for (child in children) {
            when (child.name) {
                "settings.gradle.kts", "build.gradle.kts", "build.gradle" -> {
                    detectedType = "Android / Gradle Project"
                    break
                }
                "package.json" -> {
                    detectedType = "Node.js / Web Project"
                    break
                }
                "requirements.txt", "pyproject.toml" -> {
                    detectedType = "Python Project"
                    break
                }
                "Cargo.toml" -> {
                    detectedType = "Rust Project"
                    break
                }
                "go.mod" -> {
                    detectedType = "Go Project"
                    break
                }
                "pubspec.yaml" -> {
                    detectedType = "Flutter / Dart Project"
                    break
                }
            }
        }

        if (detectedType != null) {
            list.add(
                ProjectInfo(
                    id = dir.absolutePath.hashCode().toString(),
                    name = dir.name,
                    path = dir.absolutePath,
                    type = detectedType,
                    fileCount = children.size,
                    lastModified = dir.lastModified()
                )
            )
            return
        }

        for (child in children) {
            if (child.isDirectory && !child.name.startsWith(".") && child.name !in listOf("build", "node_modules", "vendor", "cache", "Android")) {
                scanDirectory(child, list, visited, depth + 1, maxDepth)
            }
        }
    }
}
