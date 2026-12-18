package com.gbros.tabslite.data

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.gbros.tabslite.data.tab.Tab
import com.gbros.tabslite.data.tab.TabLocalDataTable

/*
 * Database versions of this fork.
 *
 * Up to 16 the fork and upstream share their versions and migrations. From there the fork went its
 * own way (17 to 29, already on devices), while upstream numbered its own, different, 17 to 23.
 * From upstream's 23 on, the fork's version is upstream's times 100 plus a fork revision
 * ([forkVersion]), so rebasing onto upstream needs no renumbering: [BridgeMigration] turns the
 * fork's 29 into 2300 (upstream's 23 plus the fork's tables), and upstream's migration N to N+1
 * runs from the last fork revision of N to (N+1) * 100 ([withForkRevisions]).
 *
 * A fork-only schema change on top of upstream's N: add
 * `Migration(forkVersion(N, r - 1), forkVersion(N, r))` to [FORK_REVISION_MIGRATIONS] and set the
 * `@Database` version to `forkVersion(N, r)`.
 */

/** How many fork revisions each upstream version has room for */
private const val REVISIONS_PER_UPSTREAM_VERSION = 100

/** The upstream version [BridgeMigration] brings a fork database to */
private const val BRIDGED_UPSTREAM_VERSION = 23

/** The last version both share; upstream's migrations from here to [BRIDGED_UPSTREAM_VERSION] never run on the fork's databases */
private const val LAST_SHARED_VERSION = 16

/** The fork's schema changes on top of upstream's versions, from [BRIDGED_UPSTREAM_VERSION] on (see the top of this file) */
private val FORK_REVISION_MIGRATIONS: List<Migration> = emptyList()

/** The fork's database version of upstream's version [upstream] with the fork's [revision] of it */
fun forkVersion(upstream: Int, revision: Int = 0): Int {
    require(revision in 0 until REVISIONS_PER_UPSTREAM_VERSION) { "fork revision $revision out of range" }
    return upstream * REVISIONS_PER_UPSTREAM_VERSION + revision
}

/**
 * Every migration for the fork's database, from upstream's list of every migration: the shared ones
 * up to [LAST_SHARED_VERSION], the fork's own up to 29, the bridge to upstream's
 * [BRIDGED_UPSTREAM_VERSION], and upstream's later ones in the fork's versions with
 * [FORK_REVISION_MIGRATIONS] in between.
 */
internal fun withForkMigrations(upstream: Array<Migration>): Array<Migration> {
    val shared = upstream.filter { it.endVersion <= LAST_SHARED_VERSION }
    val bridged = upstream.filter { it.startVersion >= LAST_SHARED_VERSION && it.endVersion <= BRIDGED_UPSTREAM_VERSION }
        .sortedBy { it.startVersion }
    val later = upstream.filter { it.startVersion >= BRIDGED_UPSTREAM_VERSION }
    return (shared + FORK_MIGRATIONS + BridgeMigration(bridged) + withForkRevisions(later, FORK_REVISION_MIGRATIONS))
        .toTypedArray()
}

/**
 * Upstream's single-step migrations ([upstream]) in the fork's versions, interleaved with the fork's
 * own [revisions]: upstream's N to N+1 runs from the last fork revision of N (or N's revision 0) to
 * N+1's revision 0.
 */
fun withForkRevisions(upstream: List<Migration>, revisions: List<Migration>): List<Migration> {
    revisions.forEach {
        require(it.endVersion == it.startVersion + 1 && it.endVersion % REVISIONS_PER_UPSTREAM_VERSION != 0) {
            "fork revision ${it.startVersion} to ${it.endVersion} is not one step within an upstream version"
        }
    }
    val renumbered = upstream.map { migration ->
        require(migration.endVersion == migration.startVersion + 1) {
            "upstream migration ${migration.startVersion} to ${migration.endVersion} is not a single step"
        }
        val start = revisions.map { it.endVersion }
            .filter { it / REVISIONS_PER_UPSTREAM_VERSION == migration.startVersion }
            .maxOrNull() ?: forkVersion(migration.startVersion)
        RenumberedMigration(migration, start, forkVersion(migration.endVersion))
    }
    return (revisions + renumbered).sortedBy { it.startVersion }
}

/**
 * Runs upstream's [migration] between the fork's versions [startVersion] and [endVersion]
 */
private class RenumberedMigration(private val migration: Migration, startVersion: Int, endVersion: Int) :
    Migration(startVersion, endVersion) {
    override fun migrate(connection: SQLiteConnection) = migration.migrate(connection)
}

private val MIGRATION_16_17 = object : Migration(16, 17) {
    // per-song display preferences, remembered across app restarts
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE tabs ADD COLUMN two_column_view INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE tabs ADD COLUMN text_size_sp REAL DEFAULT NULL")
    }
}

private val MIGRATION_17_18 = object : Migration(17, 18) {
    // fallback transpose value for a tab that isn't in a playlist or favorited
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE tabs ADD COLUMN default_transpose INTEGER NOT NULL DEFAULT 0")
    }
}

private val MIGRATION_18_19 = object : Migration(18, 19) {
    // per-song favourite transposition (user-chosen) and original-key transposition
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE tabs ADD COLUMN favorite_transpose INTEGER DEFAULT NULL")
        connection.execSQL("ALTER TABLE tabs ADD COLUMN original_transpose INTEGER NOT NULL DEFAULT 0")
    }
}

private val MIGRATION_19_20 = object : Migration(19, 20) {
    // tempo and strumming patterns from local song file headers
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE tabs ADD COLUMN tempo TEXT NOT NULL DEFAULT ''")
        connection.execSQL("ALTER TABLE tabs ADD COLUMN rhythm TEXT NOT NULL DEFAULT ''")
    }
}

private val MIGRATION_20_21 = object : Migration(20, 21) {
    // a list of favourite transpositions; favorite_transpose stays as the best one
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE tabs ADD COLUMN favorite_transposes TEXT NOT NULL DEFAULT ''")
        connection.execSQL("UPDATE tabs SET favorite_transposes = CAST(favorite_transpose AS TEXT) WHERE favorite_transpose IS NOT NULL")
    }
}

private val MIGRATION_21_22 = object : Migration(21, 22) {
    // the capo the user plays with; favourites become transpose@capo pairs (bare values still parse)
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE tabs ADD COLUMN current_capo INTEGER DEFAULT NULL")
    }
}

private val MIGRATION_22_23 = object : Migration(22, 23) {
    // per-song autoscroll speed; null falls back to the last used speed
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE tabs ADD COLUMN autoscroll_slider REAL DEFAULT NULL")
    }
}

private val MIGRATION_23_24 = object : Migration(23, 24) {
    // tags from local song file headers, comma-separated
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE tabs ADD COLUMN tags TEXT NOT NULL DEFAULT ''")
    }
}

private val MIGRATION_24_25 = object : Migration(24, 25) {
    // when each song was played, for sorting by it and listing tonight's songs
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("CREATE TABLE IF NOT EXISTS play_history (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, tab_id TEXT NOT NULL, played_at INTEGER NOT NULL)")
        connection.execSQL("CREATE INDEX IF NOT EXISTS index_play_history_tab_id ON play_history (tab_id)")
    }
}

private val MIGRATION_25_26 = object : Migration(25, 26) {
    // the language of a local song's words, from its `language` header (cz, en)
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE tabs ADD COLUMN language TEXT NOT NULL DEFAULT ''")
    }
}

private val MIGRATION_26_27 = object : Migration(26, 27) {
    // whether the song's two_column_view is its own choice; 0 falls back to the app-wide default
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE tabs ADD COLUMN two_column_view_set INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("UPDATE tabs SET two_column_view_set = 1 WHERE two_column_view = 1")
    }
}

private val MIGRATION_27_28 = object : Migration(27, 28) {
    // the former false/true values become one/two columns; newer values remain arbitrary positive counts
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("UPDATE tabs SET two_column_view = two_column_view + 1")
    }
}

private val MIGRATION_28_29 = object : Migration(28, 29) {
    // what a local song's `description` header says about the song, apart from its version_description
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE tabs ADD COLUMN song_description TEXT NOT NULL DEFAULT ''")
    }
}

private val FORK_MIGRATIONS = listOf(
    MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21,
    MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26,
    MIGRATION_26_27, MIGRATION_27_28, MIGRATION_28_29,
)

/**
 * The fork's version 29 to upstream's version 23 plus the fork's tables (29 to 2300):
 * upstream's own migrations from 16 to 23 ([upstreamMigrations]) apply as they are, since the fork's
 * schema only added to version 16. The fork's per-song columns then move out of `tabs` (which goes
 * back to upstream's columns) into `tab_local_data`, and its zoom and autoscroll speed into
 * upstream's `tab_settings`.
 */
private class BridgeMigration(private val upstreamMigrations: List<Migration>) :
    Migration(29, forkVersion(BRIDGED_UPSTREAM_VERSION)) {
    override fun migrate(connection: SQLiteConnection) {
        upstreamMigrations.forEach { it.migrate(connection) }

        connection.execSQL(TabLocalDataTable.CREATE)
        connection.execSQL(
            "CREATE TABLE local_song (song_id TEXT PRIMARY KEY NOT NULL, song_name TEXT NOT NULL, " +
                "artist_id TEXT NOT NULL, artist_name TEXT NOT NULL, song_genre TEXT NOT NULL)"
        )
        connection.execSQL("CREATE TABLE local_tab_personal_data (tab_id TEXT PRIMARY KEY NOT NULL, note TEXT, stars INTEGER)")
        connection.execSQL(
            "INSERT INTO tab_local_data (tab_id, column_count, column_count_set, default_transpose, " +
                "favorite_transpose, favorite_transposes, current_capo, original_transpose, tempo, rhythm, " +
                "tags, language, song_description) " +
                "SELECT id, two_column_view, two_column_view_set, default_transpose, favorite_transpose, " +
                "favorite_transposes, current_capo, original_transpose, tempo, rhythm, tags, language, " +
                "song_description FROM tabs WHERE two_column_view_set != 0 OR default_transpose != 0 " +
                "OR favorite_transpose IS NOT NULL OR favorite_transposes != '' OR current_capo IS NOT NULL " +
                "OR original_transpose != 0 OR tempo != '' OR rhythm != '' OR tags != '' OR language != '' " +
                "OR song_description != ''"
        )
        connection.execSQL(
            "INSERT OR REPLACE INTO tab_settings (tab_id, font_size_sp, autoscroll_slider_position) " +
                "SELECT id, text_size_sp, autoscroll_slider FROM tabs " +
                "WHERE text_size_sp IS NOT NULL OR autoscroll_slider IS NOT NULL"
        )

        // upstream's tabs table: version 16's, plus the private tab columns from 19 to 20
        connection.execSQL("DROP TABLE IF EXISTS tabs_new")
        connection.execSQL(
            "CREATE TABLE tabs_new (id TEXT PRIMARY KEY NOT NULL, song_id TEXT NOT NULL DEFAULT '', " +
                "song_name TEXT NOT NULL DEFAULT '', song_genre TEXT NOT NULL DEFAULT '', artist_name TEXT NOT NULL DEFAULT '', " +
                "artist_id TEXT NOT NULL DEFAULT '', type TEXT NOT NULL DEFAULT '', part TEXT NOT NULL DEFAULT '', " +
                "version INTEGER NOT NULL DEFAULT 0, votes INTEGER NOT NULL DEFAULT 0, rating REAL NOT NULL DEFAULT 0.0, " +
                "date INTEGER NOT NULL DEFAULT 0, status TEXT NOT NULL DEFAULT '', tab_access_type TEXT NOT NULL DEFAULT 'public', " +
                "tonality_name TEXT NOT NULL DEFAULT '', version_description TEXT NOT NULL DEFAULT '', " +
                "verified INTEGER NOT NULL DEFAULT 0, versions_count INTEGER NOT NULL DEFAULT 1, recommended TEXT NOT NULL DEFAULT '', " +
                "difficulty TEXT NOT NULL DEFAULT 'novice', tuning TEXT NOT NULL DEFAULT 'E A D G B E', capo INTEGER NOT NULL DEFAULT 0, " +
                "contributor_user_id TEXT NOT NULL DEFAULT '', contributor_user_name TEXT NOT NULL DEFAULT 'Unregistered', " +
                "content TEXT NOT NULL DEFAULT '', is_tab_ml INTEGER NOT NULL DEFAULT 0, " +
                "readers TEXT NOT NULL DEFAULT '[]', shared_via TEXT NOT NULL DEFAULT '[]')"
        )
        val columns = "id, song_id, song_name, song_genre, artist_name, artist_id, type, part, version, votes, " +
            "rating, date, status, tab_access_type, tonality_name, version_description, verified, versions_count, " +
            "recommended, difficulty, tuning, capo, contributor_user_id, contributor_user_name, content, is_tab_ml, " +
            "readers, shared_via"
        connection.execSQL("INSERT INTO tabs_new ($columns) SELECT $columns FROM tabs")
        connection.execSQL("DROP TABLE tabs")
        connection.execSQL("ALTER TABLE tabs_new RENAME TO tabs")

        // The old editor assigned UUIDv4 IDs to locally authored tabs, without an ownership flag.
        connection.execSQL(
            "UPDATE tabs SET tab_access_type = '${Tab.LOCAL_AUTHOR_ACCESS_TYPE}', status = '${Tab.STATUS_PRIVATE}', " +
                "contributor_user_id = '${LocalAccountAuth.UID}', readers = '[\"${LocalAccountAuth.UID}\"]' " +
                "WHERE status = '${Tab.STATUS_APPROVED}' AND tab_access_type = 'public' " +
                "AND id GLOB '????????-????-4???-[89ab]???-????????????' AND id NOT GLOB '*[^0-9a-f-]*'"
        )
    }
}
