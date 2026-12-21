package com.akshysasi.daylog.data

import com.akshysasi.daylog.data.search.JournalSearchUtils
import kotlinx.coroutines.flow.Flow

/**
 * Reflections data operations: validation lives here (blank content is
 * rejected before any database write), timestamps are supplied by the caller
 * so behaviour is deterministic in tests.
 */
class ReflectionsRepository(private val dao: ReflectionJournalDao) {

    fun observeAll(): Flow<List<ReflectionEntry>> = dao.observeAll()

    fun observeCount(): Flow<Int> = dao.observeCount()

    fun observeById(id: Long): Flow<ReflectionEntry?> = dao.observeById(id)

    fun search(query: String): Flow<List<ReflectionEntry>> =
        dao.search(JournalSearchUtils.escapeLikePattern(query.trim()))

    suspend fun create(title: String?, content: String, nowMillis: Long): ReflectionEntry? {
        if (content.isBlank()) return null
        val entry = ReflectionEntry(
            title = title?.trim()?.ifBlank { null },
            content = content.trim(),
            createdAt = nowMillis,
            updatedAt = nowMillis
        )
        val id = dao.insert(entry)
        return entry.copy(id = id)
    }

    suspend fun update(existing: ReflectionEntry, title: String?, content: String, nowMillis: Long): ReflectionEntry? {
        if (content.isBlank()) return null
        val updated = existing.copy(
            title = title?.trim()?.ifBlank { null },
            content = content.trim(),
            updatedAt = nowMillis
        )
        dao.update(updated)
        return updated
    }

    suspend fun delete(id: Long) = dao.delete(id)
}
