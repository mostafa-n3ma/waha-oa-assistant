package com.mostafanema.wahatimesheet.delivery

import com.mostafanema.wahatimesheet.model.EmployeeContact
import java.io.File

class GeneratedImageDirectory {
    fun match(directory: File, contacts: Collection<EmployeeContact>): Map<String, File> {
        require(directory.isDirectory) { "Choose a valid folder containing generated report images." }
        val images = directory.listFiles()
            .orEmpty()
            .filter { it.isFile && it.extension.lowercase() in supportedExtensions }

        return contacts.mapNotNull { contact ->
            bestMatch(contact, images)?.let { contact.employeeId to it }
        }.toMap()
    }

    private fun bestMatch(contact: EmployeeContact, images: List<File>): File? {
        val safeName = sanitize(contact.employeeName).lowercase()
        val employeeIdToken = "(${contact.employeeId.lowercase()})"
        return images.mapNotNull { image ->
            val stem = image.nameWithoutExtension.lowercase()
            val score = when {
                employeeIdToken.length > 2 && stem.contains(employeeIdToken) -> 2
                stem == safeName || stem.startsWith("$safeName ") -> 1
                else -> return@mapNotNull null
            }
            Match(image, score)
        }.maxWithOrNull(compareBy<Match> { it.score }.thenBy { it.file.lastModified() })?.file
    }

    private fun sanitize(value: String): String =
        value.replace(Regex("[\\\\/:*?\"<>|]"), " ").replace(Regex("\\s+"), " ").trim()

    private data class Match(val file: File, val score: Int)

    private companion object {
        val supportedExtensions = setOf("jpg", "jpeg")
    }
}
