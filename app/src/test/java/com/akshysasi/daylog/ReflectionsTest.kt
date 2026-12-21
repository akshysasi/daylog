package com.akshysasi.daylog

import com.akshysasi.daylog.data.ReflectionEntry
import com.akshysasi.daylog.data.ReflectionJournalDao
import com.akshysasi.daylog.data.ReflectionsRepository
import com.akshysasi.daylog.data.backup.BackupData
import com.akshysasi.daylog.data.backup.BackupReflectionEntry
import com.akshysasi.daylog.data.backup.BackupValidation
import com.akshysasi.daylog.data.backup.BackupValidator
import com.akshysasi.daylog.data.backup.DaylogBackupFile
import com.akshysasi.daylog.data.backup.RestoreMode
import com.akshysasi.daylog.data.backup.RestorePlanner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeReflectionDao : ReflectionJournalDao {
    val store = mutableListOf<ReflectionEntry>()
    private var nextId = 1L

    private fun sorted() = store.sortedWith(compareByDescending<ReflectionEntry> { it.createdAt }.thenByDescending { it.id })

    override fun observeAll(): Flow<List<ReflectionEntry>> = flow { emit(sorted()) }
    override fun observeCount(): Flow<Int> = flow { emit(store.size) }
    override suspend fun getAll(): List<ReflectionEntry> = store.sortedWith(compareBy({ it.createdAt }, { it.id }))
    override fun observeById(id: Long): Flow<ReflectionEntry?> = flow { emit(store.firstOrNull { it.id == id }) }
    override suspend fun getById(id: Long): ReflectionEntry? = store.firstOrNull { it.id == id }
    override fun search(query: String): Flow<List<ReflectionEntry>> = flow {
        emit(sorted().filter {
            (it.title?.contains(query, ignoreCase = true) == true) || it.content.contains(query, ignoreCase = true)
        })
    }
    override suspend fun insert(entry: ReflectionEntry): Long {
        val id = nextId++
        store.add(entry.copy(id = id))
        return id
    }
    override suspend fun update(entry: ReflectionEntry) {
        val index = store.indexOfFirst { it.id == entry.id }
        if (index >= 0) store[index] = entry
    }
    override suspend fun delete(id: Long) {
        store.removeAll { it.id == id }
    }
    override suspend fun deleteAll() = store.clear()
}

class ReflectionsTest {

    @Test
    fun `create stores reflection with optional title and timestamps`() = runBlocking {
        val dao = FakeReflectionDao()
        val repo = ReflectionsRepository(dao)
        val created = repo.create("  A thought  ", "  something stayed with me  ", nowMillis = 1000L)
        assertEquals(1L, created?.id)
        assertEquals("A thought", created?.title)
        assertEquals("something stayed with me", created?.content)
        assertEquals(1000L, created?.createdAt)
        assertEquals(1000L, created?.updatedAt)

        val untitled = repo.create("   ", "no title here", nowMillis = 2000L)
        assertNull(untitled?.title)
    }

    @Test
    fun `blank content is rejected and stores nothing`() = runBlocking {
        val dao = FakeReflectionDao()
        val repo = ReflectionsRepository(dao)
        assertNull(repo.create("t", "   ", nowMillis = 1L))
        assertEquals(0, dao.store.size)
    }

    @Test
    fun `multiple reflections on the same day order newest first`() = runBlocking {
        val dao = FakeReflectionDao()
        val repo = ReflectionsRepository(dao)
        repo.create(null, "first", nowMillis = 1000L)
        repo.create(null, "second same time", nowMillis = 1000L)
        repo.create(null, "earlier", nowMillis = 500L)
        val all = repo.observeAll().first()
        assertEquals(listOf("second same time", "first", "earlier"), all.map { it.content })
        assertEquals(3, repo.observeCount().first())
    }

    @Test
    fun `editing preserves creation time and updates modification time`() = runBlocking {
        val dao = FakeReflectionDao()
        val repo = ReflectionsRepository(dao)
        val created = repo.create("old", "before", nowMillis = 1000L)!!
        val updated = repo.update(created, "new", "after", nowMillis = 2500L)
        assertEquals(1000L, updated?.createdAt)
        assertEquals(2500L, updated?.updatedAt)
        assertEquals("after", dao.getById(created.id)?.content)
        assertNull(repo.update(created, "x", "  ", nowMillis = 3000L))
        assertEquals("after", dao.getById(created.id)?.content)
    }

    @Test
    fun `delete removes only the selected reflection`() = runBlocking {
        val dao = FakeReflectionDao()
        val repo = ReflectionsRepository(dao)
        val a = repo.create(null, "keep", nowMillis = 1L)!!
        val b = repo.create(null, "remove", nowMillis = 2L)!!
        repo.delete(b.id)
        assertEquals(listOf(a.id), dao.store.map { it.id })
    }

    @Test
    fun `search matches title and content case-insensitively`() = runBlocking {
        val dao = FakeReflectionDao()
        val repo = ReflectionsRepository(dao)
        repo.create("Mountain light", "quiet morning", nowMillis = 1L)
        repo.create(null, "The MOUNTAIN was silent", nowMillis = 2L)
        repo.create(null, "unrelated", nowMillis = 3L)
        val results = repo.search("mountain").first()
        assertEquals(2, results.size)
        assertTrue(repo.search("absent").first().isEmpty())
    }

    private fun backupWith(reflections: List<BackupReflectionEntry>, version: Int = 6) = DaylogBackupFile(
        app = "SOHO", backupVersion = version, createdAt = "2026-12-20T10:00:00", encrypted = false,
        data = BackupData(
            journalEntries = emptyList(), routines = emptyList(), routineCompletions = emptyList(),
            reflections = reflections
        )
    )

    @Test
    fun `validator accepts reflections and older backups without the section`() {
        val valid = backupWith(
            listOf(BackupReflectionEntry(id = 1L, title = null, content = "a thought", createdAt = 10L, updatedAt = 20L))
        )
        assertTrue(BackupValidator.validate(valid) is BackupValidation.Valid)
        // v5 backup without the reflections section entirely
        val legacy = backupWith(emptyList(), version = 5).apply { data!!.reflections = null }
        assertTrue(BackupValidator.validate(legacy) is BackupValidation.Valid)
    }

    @Test
    fun `validator rejects blank content duplicate ids and bad timestamps`() {
        val blank = backupWith(listOf(BackupReflectionEntry(id = 1L, content = "  ", createdAt = 1L, updatedAt = 1L)))
        assertTrue((BackupValidator.validate(blank) as BackupValidation.Invalid).errors.any { it.contains("missing its content") })

        val dup = backupWith(
            listOf(
                BackupReflectionEntry(id = 1L, content = "a", createdAt = 1L, updatedAt = 1L),
                BackupReflectionEntry(id = 1L, content = "b", createdAt = 2L, updatedAt = 2L)
            )
        )
        assertTrue((BackupValidator.validate(dup) as BackupValidation.Invalid).errors.any { it.contains("Duplicate reflection") })

        val badTime = backupWith(listOf(BackupReflectionEntry(id = 1L, content = "a", createdAt = -5L, updatedAt = 1L)))
        assertTrue((BackupValidator.validate(badTime) as BackupValidation.Invalid).errors.any { it.contains("creation timestamp") })
    }

    @Test
    fun `merge planner inserts only new reflection ids`() {
        val existing = listOf(ReflectionEntry(id = 1L, content = "local", createdAt = 1L, updatedAt = 1L))
        val plan = RestorePlanner.plan(
            RestoreMode.MERGE,
            backupWith(
                listOf(
                    BackupReflectionEntry(id = 1L, content = "backup copy", createdAt = 5L, updatedAt = 5L),
                    BackupReflectionEntry(id = 2L, title = "new", content = "from backup", createdAt = 6L, updatedAt = 6L)
                )
            ),
            emptyList(), emptyList(), emptyList(), nowMillis = 0L,
            existingThoughtReflections = existing
        )
        assertEquals(listOf(2L), plan.thoughtReflectionsToInsert.map { it.id })
    }

    @Test
    fun `replace planner inserts all reflections`() {
        val existing = listOf(ReflectionEntry(id = 1L, content = "local", createdAt = 1L, updatedAt = 1L))
        val plan = RestorePlanner.plan(
            RestoreMode.REPLACE,
            backupWith(listOf(BackupReflectionEntry(id = 1L, content = "backup", createdAt = 5L, updatedAt = 5L))),
            emptyList(), emptyList(), emptyList(), nowMillis = 0L,
            existingThoughtReflections = existing
        )
        assertEquals(listOf("backup"), plan.thoughtReflectionsToInsert.map { it.content })
    }
}
