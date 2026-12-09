package com.example.data.local

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import com.example.data.model.FileBackupSnapshot
import com.example.data.model.IndexedProjectResult
import com.example.data.model.ProjectFileNode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

class SafProjectRepository(private val context: Context) {

    private val ignoredDirs = setOf(
        ".git", "node_modules", "build", ".gradle", ".idea", "dist",
        "out", "target", "__pycache__", ".venv", "venv", ".dart_tool", ".cxx"
    )

    private val textExtensions = setOf(
        "kt", "kts", "java", "py", "js", "jsx", "ts", "tsx", "json", "xml",
        "yaml", "yml", "toml", "md", "txt", "c", "cpp", "h", "hpp", "rs",
        "go", "swift", "php", "rb", "dart", "sql", "sh", "bash", "html",
        "css", "scss", "gradle", "properties", "env", "gitignore", "dockerfile"
    )

    fun takePersistablePermission(uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        try {
            context.contentResolver.takePersistableUriPermission(uri, flags)
        } catch (_: SecurityException) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
        }
    }

    suspend fun indexProjectFolder(treeUri: Uri): Result<IndexedProjectResult> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            val rootName = queryDisplayName(rootDocUri) ?: "Layihə"

            val collected = mutableListOf<ProjectFileNode>()
            val detectedTags = linkedSetOf<String>()

            fun walk(parentDocId: String, prefix: String, depth: Int) {
                if (depth > 6 || collected.size >= 400) return
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
                val projection = arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE
                )
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

                    while (cursor.moveToNext() && collected.size < 400) {
                        val docId = cursor.getString(idIdx) ?: continue
                        val name = cursor.getString(nameIdx) ?: continue
                        val mime = cursor.getString(mimeIdx) ?: ""
                        val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                        val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                        val relPath = if (prefix.isEmpty()) name else "$prefix/$name"

                        if (isDir) {
                            if (name !in ignoredDirs) {
                                walk(docId, relPath, depth + 1)
                            }
                        } else {
                            val ext = name.substringAfterLast('.', "").lowercase()
                            detectStackFromFile(name, ext, detectedTags)
                            val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            collected.add(
                                ProjectFileNode(
                                    uriString = fileUri.toString(),
                                    relativePath = relPath,
                                    name = name,
                                    isDirectory = false,
                                    sizeBytes = size,
                                    extension = ext
                                )
                            )
                        }
                    }
                }
            }

            walk(rootDocId, "", 0)
            val sorted = collected.sortedBy { it.relativePath.lowercase() }
            val stackText = if (detectedTags.isEmpty()) "Ümumi Kod Layihəsi" else detectedTags.take(6).joinToString(", ")
            Result.success(IndexedProjectResult(rootName, sorted, stackText))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun readFileText(fileUri: Uri, maxChars: Int = 24_000): Result<String> = withContext(Dispatchers.IO) {
        try {
            val stream = context.contentResolver.openInputStream(fileUri)
                ?: return@withContext Result.failure(IllegalStateException("Fayl oxuna bilmədi."))
            stream.use { input ->
                val reader = BufferedReader(InputStreamReader(input, Charsets.UTF_8))
                val sb = StringBuilder()
                val buf = CharArray(4096)
                while (sb.length < maxChars) {
                    val read = reader.read(buf)
                    if (read == -1) break
                    val remaining = maxChars - sb.length
                    sb.append(buf, 0, minOf(read, remaining))
                }
                Result.success(sb.toString())
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun readRelativeFileText(treeUri: Uri, relativePath: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val cleanSegments = relativePath.split('/').map { it.trim() }.filter { it.isNotEmpty() && it != "." && it != ".." }
            if (cleanSegments.isEmpty()) return@withContext Result.failure(IllegalArgumentException("Yanlış fayl yolu."))
            val fileUri = findDocumentUri(treeUri, cleanSegments)
                ?: return@withContext Result.failure(IllegalStateException("Fayl tapılmadı: $relativePath"))
            readFileText(fileUri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createOrUpdateFile(
        projectId: String,
        treeUri: Uri,
        relativePath: String,
        newContent: String
    ): Result<FileBackupSnapshot> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val segments = relativePath.split('/').map { it.trim() }.filter { it.isNotEmpty() && it != "." && it != ".." }
            if (segments.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Fayl yolu boş ola bilməz."))
            }

            var currentDocId = DocumentsContract.getTreeDocumentId(treeUri)
            for (dirName in segments.dropLast(1)) {
                val existingDirId = findChildDocumentId(treeUri, currentDocId, dirName, wantDir = true)
                currentDocId = if (existingDirId != null) {
                    existingDirId
                } else {
                    val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, currentDocId)
                    val createdUri = DocumentsContract.createDocument(
                        resolver,
                        parentUri,
                        DocumentsContract.Document.MIME_TYPE_DIR,
                        dirName
                    ) ?: return@withContext Result.failure(IllegalStateException("Qovluq yaradıla bilmədi: $dirName"))
                    DocumentsContract.getDocumentId(createdUri)
                }
            }

            val fileName = segments.last()
            val existingFileId = findChildDocumentId(treeUri, currentDocId, fileName, wantDir = false)
            val existedBefore = existingFileId != null
            val targetUri: Uri
            val previousContent: String?

            if (existingFileId != null) {
                targetUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, existingFileId)
                previousContent = readFileText(targetUri).getOrNull()
            } else {
                previousContent = null
                val parentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, currentDocId)
                val mime = mimeTypeForName(fileName)
                targetUri = DocumentsContract.createDocument(resolver, parentUri, mime, fileName)
                    ?: return@withContext Result.failure(IllegalStateException("Fayl yaradıla bilmədi: $fileName"))
            }

            val out = resolver.openOutputStream(targetUri, "wt")
                ?: resolver.openOutputStream(targetUri, "w")
                ?: return@withContext Result.failure(IllegalStateException("Fayla yazmaq mümkün olmadı."))
            out.use { stream ->
                stream.write(newContent.toByteArray(Charsets.UTF_8))
                stream.flush()
            }

            Result.success(
                FileBackupSnapshot(
                    projectId = projectId,
                    relativePath = segments.joinToString("/"),
                    existedBefore = existedBefore,
                    previousContent = previousContent
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteRelativeFile(
        projectId: String,
        treeUri: Uri,
        relativePath: String
    ): Result<FileBackupSnapshot> = withContext(Dispatchers.IO) {
        try {
            val segments = relativePath.split('/').map { it.trim() }.filter { it.isNotEmpty() && it != "." && it != ".." }
            if (segments.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Fayl yolu boş ola bilməz."))
            }
            val fileUri = findDocumentUri(treeUri, segments)
                ?: return@withContext Result.failure(IllegalStateException("Silinəcək fayl tapılmadı: $relativePath"))
            val prev = readFileText(fileUri).getOrNull()
            val deleted = DocumentsContract.deleteDocument(context.contentResolver, fileUri)
            if (!deleted) {
                return@withContext Result.failure(IllegalStateException("Fayl silinə bilmədi."))
            }
            Result.success(
                FileBackupSnapshot(
                    projectId = projectId,
                    relativePath = segments.joinToString("/"),
                    existedBefore = true,
                    previousContent = prev
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun isReadableTextFile(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in textExtensions || name.lowercase() in setOf("makefile", "dockerfile", "readme", "license")
    }

    private fun findDocumentUri(treeUri: Uri, segments: List<String>): Uri? {
        var currentDocId = DocumentsContract.getTreeDocumentId(treeUri)
        for ((idx, segment) in segments.withIndex()) {
            val isLast = idx == segments.lastIndex
            val childId = findChildDocumentId(treeUri, currentDocId, segment, wantDir = !isLast)
                ?: return null
            currentDocId = childId
        }
        return DocumentsContract.buildDocumentUriUsingTree(treeUri, currentDocId)
    }

    private fun findChildDocumentId(
        treeUri: Uri,
        parentDocId: String,
        name: String,
        wantDir: Boolean
    ): String? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (cursor.moveToNext()) {
                val childName = cursor.getString(nameIdx) ?: continue
                if (childName == name) {
                    val mime = cursor.getString(mimeIdx) ?: ""
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    if (isDir == wantDir) {
                        return cursor.getString(idIdx)
                    }
                }
            }
        }
        return null
    }

    private fun queryDisplayName(docUri: Uri): String? {
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        context.contentResolver.query(docUri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return null
    }

    private fun mimeTypeForName(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        return mime ?: "text/plain"
    }

    private fun detectStackFromFile(name: String, ext: String, tags: MutableSet<String>) {
        when (name.lowercase()) {
            "build.gradle.kts", "build.gradle" -> tags.add("Android / Gradle")
            "package.json" -> tags.add("Node.js / JS-TS")
            "requirements.txt", "pyproject.toml" -> tags.add("Python")
            "cargo.toml" -> tags.add("Rust")
            "go.mod" -> tags.add("Go")
            "pubspec.yaml" -> tags.add("Flutter / Dart")
            "pom.xml" -> tags.add("Java / Maven")
            "composer.json" -> tags.add("PHP")
        }
        when (ext) {
            "kt", "kts" -> tags.add("Kotlin")
            "py" -> tags.add("Python")
            "ts", "tsx" -> tags.add("TypeScript")
            "js", "jsx" -> tags.add("JavaScript")
            "rs" -> tags.add("Rust")
            "go" -> tags.add("Go")
            "cpp", "c", "h", "hpp" -> tags.add("C/C++")
            "java" -> tags.add("Java")
            "swift" -> tags.add("Swift")
            "dart" -> tags.add("Dart")
            "sql" -> tags.add("SQL")
        }
    }
}
