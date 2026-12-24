package dev.practicejournal.core.database

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * Version 1 → 2: goals get a place within their type (spec §4.4). Existing goals keep the
 * order they were added in, by taking their id as their place.
 */
internal val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE goal ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("UPDATE goal SET sortOrder = id")
    }
}

/**
 * Version 2 → 3: names get a history, like targets (spec §3.1). Each goal's name becomes its
 * first name, from its start date, and the goal table is rebuilt without its name column.
 * Room turns foreign keys on only after migrating, so the rebuild checks them itself.
 */
internal val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `goal_name` (`goalId` INTEGER NOT NULL, `effectiveFrom` TEXT NOT NULL, " +
                "`name` TEXT NOT NULL, PRIMARY KEY(`goalId`, `effectiveFrom`), FOREIGN KEY(`goalId`) " +
                "REFERENCES `goal`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )",
        )
        connection.execSQL("INSERT INTO goal_name (goalId, effectiveFrom, name) SELECT id, startDate, name FROM goal")
        connection.execSQL(
            "CREATE TABLE `_new_goal` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `practiceType` TEXT NOT NULL, " +
                "`startDate` TEXT NOT NULL, `deletedDate` TEXT, `sortOrder` INTEGER NOT NULL DEFAULT 0)",
        )
        connection.execSQL(
            "INSERT INTO _new_goal (id, practiceType, startDate, deletedDate, sortOrder) " +
                "SELECT id, practiceType, startDate, deletedDate, sortOrder FROM goal",
        )
        connection.execSQL("DROP TABLE goal")
        connection.execSQL("ALTER TABLE _new_goal RENAME TO goal")
        connection.prepare("PRAGMA foreign_key_check").use { check ->
            check(!check.step()) { "goal rebuild broke a foreign key in ${check.getText(0)}" }
        }
    }
}

/** Version 3 → 4: vows, with their terms and counts, in three new tables. Nothing else changes. */
internal val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `vow` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`practiceType` TEXT NOT NULL, `name` TEXT, `startDate` TEXT NOT NULL, `checkIn` TEXT NOT NULL, " +
                "`sortOrder` INTEGER NOT NULL, `closedDate` TEXT, `expiryPromptedFor` TEXT)",
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `vow_terms` (`vowId` INTEGER NOT NULL, `effectiveFrom` TEXT NOT NULL, " +
                "`periodsFrom` TEXT NOT NULL, `total` INTEGER NOT NULL, `endDate` TEXT NOT NULL, `anchor` TEXT NOT NULL, " +
                "PRIMARY KEY(`vowId`, `periodsFrom`), FOREIGN KEY(`vowId`) REFERENCES `vow`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE NO ACTION )",
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `vow_count` (`vowId` INTEGER NOT NULL, `date` TEXT NOT NULL, " +
                "`count` INTEGER NOT NULL, PRIMARY KEY(`vowId`, `date`), FOREIGN KEY(`vowId`) REFERENCES `vow`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE NO ACTION )",
        )
    }
}

/**
 * Version 4 → 5: a vow's terms can carry over what was done before it was recorded here, such
 * as on paper. Every existing version of the terms carried over nothing.
 */
internal val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE vow_terms ADD COLUMN carriedOver INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * Version 5 → 6: a vow can have no end date, so vow_terms.endDate may be null. SQLite can't drop
 * NOT NULL from a column, so the table is rebuilt with every row copied as it was. Room turns
 * foreign keys on only after migrating, so the rebuild checks them itself.
 */
internal val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE `_new_vow_terms` (`vowId` INTEGER NOT NULL, `effectiveFrom` TEXT NOT NULL, " +
                "`periodsFrom` TEXT NOT NULL, `total` INTEGER NOT NULL, `endDate` TEXT, `anchor` TEXT NOT NULL, " +
                "`carriedOver` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`vowId`, `periodsFrom`), FOREIGN KEY(`vowId`) " +
                "REFERENCES `vow`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )",
        )
        connection.execSQL(
            "INSERT INTO _new_vow_terms (vowId, effectiveFrom, periodsFrom, total, endDate, anchor, carriedOver) " +
                "SELECT vowId, effectiveFrom, periodsFrom, total, endDate, anchor, carriedOver FROM vow_terms",
        )
        connection.execSQL("DROP TABLE vow_terms")
        connection.execSQL("ALTER TABLE _new_vow_terms RENAME TO vow_terms")
        connection.prepare("PRAGMA foreign_key_check").use { check ->
            check(!check.step()) { "vow_terms rebuild broke a foreign key in ${check.getText(0)}" }
        }
    }
}

/** Version 6 → 7: a vow with no end date may ask for a fixed amount each period; existing terms ask for none. */
internal val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE vow_terms ADD COLUMN periodAmount INTEGER")
    }
}

/**
 * Version 7 → 8: the 度人 type is gone, so any vow of it is wiped with its terms and counts; an
 * unknown type code couldn't be read. The tables stay as they are.
 */
internal val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("DELETE FROM vow_count WHERE vowId IN (SELECT id FROM vow WHERE practiceType = 'duren')")
        connection.execSQL("DELETE FROM vow_terms WHERE vowId IN (SELECT id FROM vow WHERE practiceType = 'duren')")
        connection.execSQL("DELETE FROM vow WHERE practiceType = 'duren'")
    }
}

/**
 * Version 8 → 9: a vow with no end date may have no check-in period, so vow.checkIn may be null.
 * SQLite can't drop NOT NULL from a column, so the table is rebuilt with every row copied as it
 * was. vow_terms and vow_count point at vow, and foreign keys may be enforced while migrating,
 * so they're set aside and rebuilt too: vow is only dropped once nothing points at it, and they
 * go back after it, so no row is ever without its vow. The checks also wait for the commit. It
 * then checks the links itself, and keeps the highest id ever handed out, so a removed vow's id
 * is never used again.
 */
internal val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("PRAGMA defer_foreign_keys = ON")
        val lastId = connection.prepare("SELECT seq FROM sqlite_sequence WHERE name = 'vow'").use {
            if (it.step()) it.getLong(0) else 0L
        }
        listOf("vow", "vow_terms", "vow_count").forEach { connection.execSQL("CREATE TABLE _kept_$it AS SELECT * FROM $it") }
        listOf("vow_count", "vow_terms", "vow").forEach { connection.execSQL("DROP TABLE $it") }
        connection.execSQL(
            "CREATE TABLE `vow` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `practiceType` TEXT NOT NULL, " +
                "`name` TEXT, `startDate` TEXT NOT NULL, `checkIn` TEXT, `sortOrder` INTEGER NOT NULL, " +
                "`closedDate` TEXT, `expiryPromptedFor` TEXT)",
        )
        connection.execSQL(
            "CREATE TABLE `vow_terms` (`vowId` INTEGER NOT NULL, `effectiveFrom` TEXT NOT NULL, `periodsFrom` TEXT NOT NULL, " +
                "`total` INTEGER NOT NULL, `endDate` TEXT, `anchor` TEXT NOT NULL, `carriedOver` INTEGER NOT NULL DEFAULT 0, " +
                "`periodAmount` INTEGER, PRIMARY KEY(`vowId`, `periodsFrom`), FOREIGN KEY(`vowId`) REFERENCES `vow`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE NO ACTION )",
        )
        connection.execSQL(
            "CREATE TABLE `vow_count` (`vowId` INTEGER NOT NULL, `date` TEXT NOT NULL, `count` INTEGER NOT NULL, " +
                "PRIMARY KEY(`vowId`, `date`), FOREIGN KEY(`vowId`) REFERENCES `vow`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )",
        )
        connection.execSQL(
            "INSERT INTO vow (id, practiceType, name, startDate, checkIn, sortOrder, closedDate, expiryPromptedFor) " +
                "SELECT id, practiceType, name, startDate, checkIn, sortOrder, closedDate, expiryPromptedFor FROM _kept_vow",
        )
        connection.execSQL(
            "INSERT INTO vow_terms (vowId, effectiveFrom, periodsFrom, total, endDate, anchor, carriedOver, periodAmount) " +
                "SELECT vowId, effectiveFrom, periodsFrom, total, endDate, anchor, carriedOver, periodAmount FROM _kept_vow_terms",
        )
        connection.execSQL("INSERT INTO vow_count (vowId, date, count) SELECT vowId, date, count FROM _kept_vow_count")
        listOf("vow_count", "vow_terms", "vow").forEach { connection.execSQL("DROP TABLE _kept_$it") }
        connection.execSQL("UPDATE sqlite_sequence SET seq = MAX(seq, $lastId) WHERE name = 'vow'")
        connection.execSQL(
            "INSERT INTO sqlite_sequence (name, seq) SELECT 'vow', $lastId " +
                "WHERE $lastId > 0 AND NOT EXISTS (SELECT 1 FROM sqlite_sequence WHERE name = 'vow')",
        )
        connection.prepare("PRAGMA foreign_key_check").use { check ->
            check(!check.step()) { "vow rebuild broke a foreign key in ${check.getText(0)}" }
        }
    }
}
