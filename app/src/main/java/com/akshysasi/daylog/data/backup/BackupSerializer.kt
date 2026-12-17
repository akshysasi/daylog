package com.akshysasi.daylog.data.backup

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonSyntaxException

/**
 * JSON serialization for Daylog backups, kept separate from UI and database code.
 * Serialization only: parsing a malformed file throws [BackupParseException];
 * semantic validation lives in [BackupValidator].
 */
object BackupSerializer {
    private val gson: Gson = GsonBuilder()
        .setPrettyPrinting()
        .disableHtmlEscaping()
        .create()

    fun serialize(backup: DaylogBackupFile): String = gson.toJson(backup)

    fun deserialize(json: String): DaylogBackupFile {
        return try {
            gson.fromJson(json, DaylogBackupFile::class.java)
                ?: throw BackupParseException("The file is empty or not a Daylog backup.")
        } catch (e: JsonSyntaxException) {
            throw BackupParseException("The file is not valid JSON.", e)
        }
    }
}

class BackupParseException(message: String, cause: Throwable? = null) : Exception(message, cause)
