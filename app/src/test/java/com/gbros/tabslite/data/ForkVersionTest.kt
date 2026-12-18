package com.gbros.tabslite.data

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * The fork's database versions: upstream's times 100 plus a fork revision (see ForkMigrations.kt)
 */
class ForkVersionTest {
    private class Step(start: Int, end: Int) : Migration(start, end) {
        override fun migrate(connection: SQLiteConnection) = Unit
    }

    private val List<Migration>.steps get() = map { it.startVersion to it.endVersion }

    /** The newest version Room exported a schema of, which is the `@Database` version */
    private val currentVersion = listOf("../shared/schemas", "shared/schemas")
        .map { File(it, "com.gbros.tabslite.data.AppDatabase") }
        .first { it.isDirectory }
        .listFiles()!!
        .maxOf { it.nameWithoutExtension.toInt() }

    @Test
    fun theMigrationsLeadFromTheForksVersion29ToTheCurrentOne() {
        val byStart = AppDatabase.MIGRATIONS.groupBy { it.startVersion }
        var version = 29
        while (version != currentVersion) {
            val next = byStart[version]
            assertEquals("migrations from $version", 1, next?.size)
            version = next!!.single().endVersion
        }
    }

    @Test
    fun upstreamMigrationsRunBetweenUpstreamVersionsTimes100() {
        assertEquals(
            listOf(2300 to 2400, 2400 to 2500),
            withForkRevisions(listOf(Step(23, 24), Step(24, 25)), emptyList()).steps,
        )
    }

    @Test
    fun theNextUpstreamMigrationStartsFromTheLastForkRevision() {
        val revisions = listOf(Step(2400, 2401), Step(2401, 2402))

        assertEquals(
            listOf(2300 to 2400, 2400 to 2401, 2401 to 2402, 2402 to 2500),
            withForkRevisions(listOf(Step(23, 24), Step(24, 25)), revisions).steps,
        )
    }

    @Test
    fun upstreamMigrationsSkippingVersionsAreRefused() {
        assertThrows(IllegalArgumentException::class.java) { withForkRevisions(listOf(Step(23, 25)), emptyList()) }
    }

    @Test
    fun forkRevisionsCrossingIntoTheNextUpstreamVersionAreRefused() {
        assertThrows(IllegalArgumentException::class.java) { withForkRevisions(emptyList(), listOf(Step(2499, 2500))) }
    }
}
