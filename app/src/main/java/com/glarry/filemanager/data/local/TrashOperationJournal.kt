package com.glarry.filemanager.data.local

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Properties
import java.util.UUID

/** Durable intent records for the filesystem/Room transaction gap in Trash and restore. */
internal class TrashOperationJournal(private val directory: File) {
    data class Record(
        val operation: Operation,
        val id: String,
        val name: String,
        val originalPath: String,
        val trashPath: String,
        val isDirectory: Boolean,
        val size: Long,
        val deletedAt: Long
    )

    enum class Operation { TRASH, RESTORE }

    fun write(record: Record) {
        check(directory.isDirectory || directory.mkdirs()) { "Could not create recovery journal" }
        val properties = Properties().apply {
            setProperty("operation", record.operation.name)
            setProperty("id", record.id)
            setProperty("name", record.name)
            setProperty("originalPath", record.originalPath)
            setProperty("trashPath", record.trashPath)
            setProperty("isDirectory", record.isDirectory.toString())
            setProperty("size", record.size.toString())
            setProperty("deletedAt", record.deletedAt.toString())
        }
        val target = File(directory, "${record.id}.pending")
        val temporary = File(directory, ".${record.id}.${UUID.randomUUID()}.tmp")
        try {
            FileOutputStream(temporary).use { output ->
                properties.store(output, "Cloud Drive recoverable Trash operation")
                output.fd.sync()
            }
            check(temporary.renameTo(target)) { "Could not publish recovery journal" }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    fun records(): List<Record> {
        if (!directory.exists()) return emptyList()
        return directory.listFiles { file -> file.isFile && file.extension == "pending" }
            .orEmpty().map { file ->
                val p = Properties().apply { FileInputStream(file).use(::load) }
                Record(
                    operation = Operation.valueOf(p.getProperty("operation")),
                    id = p.getProperty("id"),
                    name = p.getProperty("name"),
                    originalPath = p.getProperty("originalPath"),
                    trashPath = p.getProperty("trashPath"),
                    isDirectory = p.getProperty("isDirectory").toBooleanStrict(),
                    size = p.getProperty("size").toLong(),
                    deletedAt = p.getProperty("deletedAt").toLong()
                )
            }
    }

    fun remove(id: String): Boolean {
        val file = File(directory, "$id.pending")
        return !file.exists() || file.delete()
    }
}
