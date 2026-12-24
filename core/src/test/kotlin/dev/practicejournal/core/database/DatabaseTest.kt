package dev.practicejournal.core.database

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import dev.practicejournal.core.days.DaysRepository
import dev.practicejournal.core.goals.data.GoalEntity
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.testing.date
import dev.practicejournal.core.testing.fixedToday
import dev.practicejournal.core.vows.data.VowEntity
import dev.practicejournal.core.vows.data.VowTermsEntity
import dev.practicejournal.core.vows.model.Anchor
import dev.practicejournal.core.vows.model.CheckIn
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

private const val MIGRATION_DB = "migration-test"

@RunWith(RobolectricTestRunner::class)
class DatabaseTest {

    private val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java)
        .allowMainThreadQueries()
        .build()

    @After fun close() = db.close()

    @Test fun `a fresh database has all ten tables`() {
        val tables = mutableSetOf<String>()
        db.openHelper.readableDatabase.query("SELECT name FROM sqlite_master WHERE type = 'table'").use {
            while (it.moveToNext()) tables += it.getString(0)
        }
        assertTrue(
            tables.toString(),
            tables.containsAll(listOf(
                    "goal", "goal_target", "goal_name", "goal_count", "reason", "day_reason", "day_note",
                    "vow", "vow_terms", "vow_count",
                ),),
        )
    }

    @Test fun `dates are stored as ISO text and read back equal`() = runTest {
        val start = LocalDate.parse("2026-12-10")
        db.goalDao().insertGoal(GoalEntity(type = PracticeType.NIANJING, startDate = start))

        assertEquals(start, db.goalDao().goals().first().single().startDate)
        db.openHelper.readableDatabase.query("SELECT startDate FROM goal").use {
            it.moveToFirst()
            assertEquals("2026-12-10", it.getString(0))
        }
    }

    @Test fun `practice types are stored as their codes and read back equal`() = runTest {
        PracticeType.entries.forEach {
            db.goalDao().insertGoal(GoalEntity(type = it, startDate = LocalDate.parse("2026-12-10")))
        }

        assertEquals(PracticeType.entries, db.goalDao().goals().first().map { it.type })
        val codes = mutableListOf<String>()
        db.openHelper.readableDatabase.query("SELECT practiceType FROM goal ORDER BY id").use {
            while (it.moveToNext()) codes += it.getString(0)
        }
        assertEquals(PracticeType.entries.map { it.code }, codes)
    }

    @get:Rule val migrations = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test fun `version 1 to 2 keeps every goal and orders them as they were added`() {
        migrations.createDatabase(MIGRATION_DB, 1).use {
            it.execSQL(
                "INSERT INTO goal (id, practiceType, name, startDate, deletedDate) VALUES " +
                    "(1, 'nianjing', '大悲咒', '2026-12-01', NULL), (4, 'nianjing', '心经', '2026-12-02', '2026-12-05')",
            )
            it.execSQL("INSERT INTO goal_target (goalId, effectiveFrom, target) VALUES (1, '2026-12-01', 21)")
            it.execSQL("INSERT INTO goal_count (goalId, date, count) VALUES (1, '2026-12-03', 7)")
        }

        val migrated = migrations.runMigrationsAndValidate(MIGRATION_DB, 2, true, MIGRATION_1_2)

        val rows = mutableListOf<String>()
        migrated.query("SELECT id, name, deletedDate, sortOrder FROM goal ORDER BY id").use {
            while (it.moveToNext()) rows += "${it.getLong(0)} ${it.getString(1)} ${it.getString(2)} ${it.getInt(3)}"
        }
        assertEquals(listOf("1 大悲咒 null 1", "4 心经 2026-12-05 4"), rows)
        migrated.query("SELECT count FROM goal_count WHERE goalId = 1").use {
            it.moveToFirst()
            assertEquals(7, it.getInt(0))
        }
    }

    @Test fun `version 2 to 3 gives each goal its name from its start date and keeps everything else`() {
        migrations.createDatabase(MIGRATION_DB, 2).use {
            it.execSQL(
                "INSERT INTO goal (id, practiceType, name, startDate, deletedDate, sortOrder) VALUES " +
                    "(1, 'nianjing', '大悲咒', '2026-12-01', NULL, 2), (4, 'baihua', '白话佛法', '2026-12-02', '2026-12-05', 1)",
            )
            it.execSQL("INSERT INTO goal_target (goalId, effectiveFrom, target) VALUES (1, '2026-12-01', 21), (1, '2026-12-08', 30)")
            it.execSQL("INSERT INTO goal_count (goalId, date, count) VALUES (1, '2026-12-03', 7), (4, '2026-12-04', 1)")
        }

        val migrated = migrations.runMigrationsAndValidate(MIGRATION_DB, 3, true, MIGRATION_2_3)

        fun rows(sql: String) = mutableListOf<String>().also { out ->
            migrated.query(sql).use { c ->
                while (c.moveToNext()) out += (0 until c.columnCount).joinToString(" ") { "${c.getString(it)}" }
            }
        }
        assertEquals(
            listOf("1 nianjing 2026-12-01 null 2", "4 baihua 2026-12-02 2026-12-05 1"),
            rows("SELECT id, practiceType, startDate, deletedDate, sortOrder FROM goal ORDER BY id"),
        )
        assertEquals(
            listOf("1 2026-12-01 大悲咒", "4 2026-12-02 白话佛法"),
            rows("SELECT goalId, effectiveFrom, name FROM goal_name ORDER BY goalId"),
        )
        assertEquals(listOf("1 2026-12-01 21", "1 2026-12-08 30"), rows("SELECT * FROM goal_target ORDER BY effectiveFrom"))
        assertEquals(listOf("1 2026-12-03 7", "4 2026-12-04 1"), rows("SELECT * FROM goal_count ORDER BY goalId"))
    }

    @Test fun `a goal added after migrating gets the next id`() {
        migrations.createDatabase(MIGRATION_DB, 2).use {
            it.execSQL("INSERT INTO goal (id, practiceType, name, startDate, sortOrder) VALUES (7, 'nianjing', '大悲咒', '2026-12-01', 1)")
        }
        val migrated = migrations.runMigrationsAndValidate(MIGRATION_DB, 3, true, MIGRATION_2_3)

        migrated.execSQL("INSERT INTO goal (practiceType, startDate) VALUES ('nianjing', '2026-12-10')")
        migrated.query("SELECT MAX(id) FROM goal").use {
            it.moveToFirst()
            assertEquals(8, it.getInt(0))
        }
    }

    @Test fun `the app opens a version 2 file with its goals, names, targets and counts intact`() = runTest {
        migrations.createDatabase(MIGRATION_DB, 2).use {
            it.execSQL("INSERT INTO goal (id, practiceType, name, startDate, sortOrder) VALUES (1, 'nianjing', '大悲咒', '2026-12-01', 1)")
            it.execSQL("INSERT INTO goal_target (goalId, effectiveFrom, target) VALUES (1, '2026-12-01', 21)")
            it.execSQL("INSERT INTO goal_count (goalId, date, count) VALUES (1, '2026-12-03', 7)")
        }
        val app = RuntimeEnvironment.getApplication()
        val opened = PracticeDatabase.open(app, MIGRATION_DB).room

        try {
            val days = DaysRepository(opened, fixedToday()).day(date("12-03")).first()
            val goal = days.groups.single().goals.single()
            assertEquals(listOf("大悲咒", "21", "7"), listOf(goal.name, "${goal.target}", "${goal.count}"))
        } finally {
            opened.close()
        }
    }

    @Test fun `vows store their check-in, anchor and type as codes and read back equal`() = runTest {
        val start = LocalDate.parse("2026-12-10")
        val id = db.vowDao().insertVowWithTerms(
            VowEntity(type = PracticeType.CHANHUI, name = null, startDate = start, checkIn = CheckIn.MONTH, sortOrder = 0),
            VowTermsEntity(0, start, start, 100, LocalDate.parse("2027-12-09"), Anchor.END),
        )

        val vow = db.vowDao().vows().first().single()
        assertEquals(listOf(PracticeType.CHANHUI, CheckIn.MONTH), listOf(vow.type, vow.checkIn))
        assertEquals(Anchor.END, db.vowDao().terms().first().single { it.vowId == id }.anchor)
        db.openHelper.readableDatabase.query(
            "SELECT practiceType, checkIn, anchor FROM vow JOIN vow_terms ON vow.id = vow_terms.vowId",
        ).use {
            it.moveToFirst()
            assertEquals(listOf("chanhui", "month", "end"), listOf(it.getString(0), it.getString(1), it.getString(2)))
        }
    }

    @Test fun `version 3 to 4 keeps goals, names, targets and counts and adds empty vow tables`() {
        migrations.createDatabase(MIGRATION_DB, 3).use {
            it.execSQL(
                "INSERT INTO goal (id, practiceType, startDate, deletedDate, sortOrder) VALUES " +
                    "(1, 'nianjing', '2026-12-01', NULL, 2), (4, 'baihua', '2026-12-02', '2026-12-05', 1)",
            )
            it.execSQL("INSERT INTO goal_name (goalId, effectiveFrom, name) VALUES (1, '2026-12-01', '大悲咒'), (4, '2026-12-02', '白话佛法')")
            it.execSQL("INSERT INTO goal_target (goalId, effectiveFrom, target) VALUES (1, '2026-12-01', 21), (1, '2026-12-08', 30)")
            it.execSQL("INSERT INTO goal_count (goalId, date, count) VALUES (1, '2026-12-03', 7), (4, '2026-12-04', 1)")
        }

        val migrated = migrations.runMigrationsAndValidate(MIGRATION_DB, 4, true, MIGRATION_3_4)

        fun rows(sql: String) = mutableListOf<String>().also { out ->
            migrated.query(sql).use { c ->
                while (c.moveToNext()) out += (0 until c.columnCount).joinToString(" ") { "${c.getString(it)}" }
            }
        }
        assertEquals(
            listOf("1 nianjing 2026-12-01 null 2", "4 baihua 2026-12-02 2026-12-05 1"),
            rows("SELECT id, practiceType, startDate, deletedDate, sortOrder FROM goal ORDER BY id"),
        )
        assertEquals(listOf("1 2026-12-01 大悲咒", "4 2026-12-02 白话佛法"), rows("SELECT * FROM goal_name ORDER BY goalId"))
        assertEquals(listOf("1 2026-12-01 21", "1 2026-12-08 30"), rows("SELECT * FROM goal_target ORDER BY effectiveFrom"))
        assertEquals(listOf("1 2026-12-03 7", "4 2026-12-04 1"), rows("SELECT * FROM goal_count ORDER BY goalId"))
        listOf("vow", "vow_terms", "vow_count").forEach { table ->
            assertEquals(table, listOf("0"), rows("SELECT COUNT(*) FROM $table"))
        }
    }

    @Test fun `version 4 to 5 keeps vows, terms and counts, each carrying over nothing`() {
        migrations.createDatabase(MIGRATION_DB, 4).use {
            it.execSQL(
                "INSERT INTO vow (id, practiceType, name, startDate, checkIn, sortOrder, closedDate, expiryPromptedFor) " +
                    "VALUES (1, 'baihua', '白话', '2026-12-01', 'week', 0, NULL, NULL)",
            )
            it.execSQL(
                "INSERT INTO vow_terms (vowId, effectiveFrom, periodsFrom, total, endDate, anchor) VALUES " +
                    "(1, '2026-12-01', '2026-12-01', 100, '2026-12-28', 'start'), " +
                    "(1, '2026-12-08', '2026-12-15', 120, '2026-12-28', 'start')",
            )
            it.execSQL("INSERT INTO vow_count (vowId, date, count) VALUES (1, '2026-12-02', 7)")
        }

        val migrated = migrations.runMigrationsAndValidate(MIGRATION_DB, 5, true, MIGRATION_4_5)

        fun rows(sql: String) = mutableListOf<String>().also { out ->
            migrated.query(sql).use { c ->
                while (c.moveToNext()) out += (0 until c.columnCount).joinToString(" ") { "${c.getString(it)}" }
            }
        }
        assertEquals(listOf("1 baihua 白话 2026-12-01 week"), rows("SELECT id, practiceType, name, startDate, checkIn FROM vow"))
        assertEquals(
            listOf("2026-12-01 100 0", "2026-12-08 120 0"),
            rows("SELECT effectiveFrom, total, carriedOver FROM vow_terms ORDER BY periodsFrom"),
        )
        assertEquals(listOf("1 2026-12-02 7"), rows("SELECT * FROM vow_count"))
    }

    @Test fun `version 5 to 6 keeps every vow's terms, end dates included, and allows no end date`() {
        migrations.createDatabase(MIGRATION_DB, 5).use {
            it.execSQL(
                "INSERT INTO vow (id, practiceType, name, startDate, checkIn, sortOrder, closedDate, expiryPromptedFor) " +
                    "VALUES (1, 'baihua', '白话', '2026-12-01', 'week', 0, NULL, NULL)",
            )
            it.execSQL(
                "INSERT INTO vow_terms (vowId, effectiveFrom, periodsFrom, total, endDate, anchor, carriedOver) VALUES " +
                    "(1, '2026-12-01', '2026-12-01', 100, '2026-12-28', 'start', 0), " +
                    "(1, '2026-12-08', '2026-12-15', 120, '2027-01-04', 'end', 12)",
            )
            it.execSQL("INSERT INTO vow_count (vowId, date, count) VALUES (1, '2026-12-02', 7)")
        }

        val migrated = migrations.runMigrationsAndValidate(MIGRATION_DB, 6, true, MIGRATION_5_6)

        fun rows(sql: String) = mutableListOf<String>().also { out ->
            migrated.query(sql).use { c ->
                while (c.moveToNext()) out += (0 until c.columnCount).joinToString(" ") { "${c.getString(it)}" }
            }
        }
        assertEquals(
            listOf("1 2026-12-01 2026-12-01 100 2026-12-28 start 0", "1 2026-12-08 2026-12-15 120 2027-01-04 end 12"),
            rows("SELECT * FROM vow_terms ORDER BY periodsFrom"),
        )
        assertEquals(listOf("1 2026-12-02 7"), rows("SELECT * FROM vow_count"))
        migrated.execSQL(
            "INSERT INTO vow_terms (vowId, effectiveFrom, periodsFrom, total, endDate, anchor, carriedOver) " +
                "VALUES (1, '2027-01-05', '2027-01-05', 10, NULL, 'start', 0)",
        )
        assertEquals(listOf("null"), rows("SELECT endDate FROM vow_terms WHERE periodsFrom = '2027-01-05'"))
    }

    @Test fun `version 6 to 7 keeps every vow's terms and gives each no amount per period`() {
        migrations.createDatabase(MIGRATION_DB, 6).use {
            it.execSQL(
                "INSERT INTO vow (id, practiceType, name, startDate, checkIn, sortOrder, closedDate, expiryPromptedFor) " +
                    "VALUES (1, 'baihua', '白话', '2026-12-01', 'week', 0, NULL, NULL)",
            )
            it.execSQL(
                "INSERT INTO vow_terms (vowId, effectiveFrom, periodsFrom, total, endDate, anchor, carriedOver) VALUES " +
                    "(1, '2026-12-01', '2026-12-01', 100, '2026-12-28', 'start', 0), " +
                    "(1, '2026-12-08', '2026-12-15', 120, NULL, 'start', 12)",
            )
            it.execSQL("INSERT INTO vow_count (vowId, date, count) VALUES (1, '2026-12-02', 7)")
        }

        val migrated = migrations.runMigrationsAndValidate(MIGRATION_DB, 7, true, MIGRATION_6_7)

        fun rows(sql: String) = mutableListOf<String>().also { out ->
            migrated.query(sql).use { c ->
                while (c.moveToNext()) out += (0 until c.columnCount).joinToString(" ") { "${c.getString(it)}" }
            }
        }
        assertEquals(
            listOf(
                "1 2026-12-01 2026-12-01 100 2026-12-28 start 0 null",
                "1 2026-12-08 2026-12-15 120 null start 12 null",
            ),
            rows("SELECT vowId, effectiveFrom, periodsFrom, total, endDate, anchor, carriedOver, periodAmount FROM vow_terms ORDER BY periodsFrom"),
        )
        assertEquals(listOf("1 2026-12-02 7"), rows("SELECT * FROM vow_count"))
        migrated.execSQL(
            "INSERT INTO vow_terms (vowId, effectiveFrom, periodsFrom, total, endDate, anchor, carriedOver, periodAmount) " +
                "VALUES (1, '2027-01-05', '2027-01-05', 10, NULL, 'start', 0, 20)",
        )
        assertEquals(listOf("20"), rows("SELECT periodAmount FROM vow_terms WHERE periodsFrom = '2027-01-05'"))
    }

    @Test fun `version 7 to 8 wipes 度人 vows with their terms and counts, and keeps the rest`() {
        migrations.createDatabase(MIGRATION_DB, 7).use {
            it.execSQL(
                "INSERT INTO vow (id, practiceType, name, startDate, checkIn, sortOrder, closedDate, expiryPromptedFor) VALUES " +
                    "(1, 'baihua', '白话', '2026-12-01', 'week', 0, NULL, NULL), " +
                    "(2, 'duren', NULL, '2026-12-01', 'month', 1, NULL, NULL)",
            )
            it.execSQL(
                "INSERT INTO vow_terms (vowId, effectiveFrom, periodsFrom, total, endDate, anchor, carriedOver, periodAmount) VALUES " +
                    "(1, '2026-12-01', '2026-12-01', 100, NULL, 'start', 0, 20), " +
                    "(2, '2026-12-01', '2026-12-01', 12, '2027-11-30', 'start', 0, NULL)",
            )
            it.execSQL("INSERT INTO vow_count (vowId, date, count) VALUES (1, '2026-12-02', 7), (2, '2026-12-02', 1)")
        }

        val migrated = migrations.runMigrationsAndValidate(MIGRATION_DB, 8, true, MIGRATION_7_8)

        fun rows(sql: String) = mutableListOf<String>().also { out ->
            migrated.query(sql).use { c ->
                while (c.moveToNext()) out += (0 until c.columnCount).joinToString(" ") { "${c.getString(it)}" }
            }
        }
        assertEquals(listOf("1 baihua"), rows("SELECT id, practiceType FROM vow"))
        assertEquals(listOf("1 100 20"), rows("SELECT vowId, total, periodAmount FROM vow_terms"))
        assertEquals(listOf("1 2026-12-02 7"), rows("SELECT * FROM vow_count"))
    }

    @Test fun `version 8 to 9 keeps every vow, term and count, and allows a vow with no check-in`() {
        migrations.createDatabase(MIGRATION_DB, 8).use {
            it.execSQL(
                "INSERT INTO vow (id, practiceType, name, startDate, checkIn, sortOrder, closedDate, expiryPromptedFor) VALUES " +
                    "(1, 'baihua', '白话', '2026-12-01', 'week', 0, NULL, NULL), " +
                    "(4, 'nianjing', NULL, '2026-11-01', 'day', 1, '2026-12-05', '2026-11-30')",
            )
            it.execSQL(
                "INSERT INTO vow_terms (vowId, effectiveFrom, periodsFrom, total, endDate, anchor, carriedOver, periodAmount) VALUES " +
                    "(1, '2026-12-01', '2026-12-01', 100, NULL, 'start', 3, 20), " +
                    "(4, '2026-11-01', '2026-11-01', 30, '2026-11-30', 'end', 0, NULL)",
            )
            it.execSQL("INSERT INTO vow_count (vowId, date, count) VALUES (1, '2026-12-02', 7), (4, '2026-11-02', 1)")
            // A vow made and later wiped: its id must not be handed out again.
            it.execSQL("INSERT INTO vow (id, practiceType, name, startDate, checkIn, sortOrder) VALUES (9, 'other', 'x', '2026-12-01', 'day', 2)")
            it.execSQL("DELETE FROM vow WHERE id = 9")
        }

        val migrated = migrations.runMigrationsAndValidate(MIGRATION_DB, 9, true, MIGRATION_8_9)

        fun rows(sql: String) = mutableListOf<String>().also { out ->
            migrated.query(sql).use { c ->
                while (c.moveToNext()) out += (0 until c.columnCount).joinToString(" ") { "${c.getString(it)}" }
            }
        }
        assertEquals(
            listOf("1 baihua 白话 2026-12-01 week 0 null null", "4 nianjing null 2026-11-01 day 1 2026-12-05 2026-11-30"),
            rows("SELECT * FROM vow ORDER BY id"),
        )
        assertEquals(
            listOf("1 2026-12-01 2026-12-01 100 null start 3 20", "4 2026-11-01 2026-11-01 30 2026-11-30 end 0 null"),
            rows("SELECT * FROM vow_terms ORDER BY vowId"),
        )
        assertEquals(listOf("1 2026-12-02 7", "4 2026-11-02 1"), rows("SELECT * FROM vow_count ORDER BY vowId"))
        migrated.execSQL("INSERT INTO vow (practiceType, name, startDate, checkIn, sortOrder) VALUES ('chanhui', NULL, '2026-12-10', NULL, 3)")
        assertEquals(listOf("10 null"), rows("SELECT id, checkIn FROM vow WHERE practiceType = 'chanhui'"))
    }

    @Test fun `the app opens a version 8 file with foreign keys enforced, keeping every vow's terms and counts`() = runTest {
        migrations.createDatabase(MIGRATION_DB, 8).use {
            it.execSQL(
                "INSERT INTO vow (id, practiceType, name, startDate, checkIn, sortOrder, closedDate, expiryPromptedFor) " +
                    "VALUES (1, 'baihua', '白话', '2026-12-01', 'week', 0, NULL, NULL)",
            )
            it.execSQL(
                "INSERT INTO vow_terms (vowId, effectiveFrom, periodsFrom, total, endDate, anchor, carriedOver, periodAmount) " +
                    "VALUES (1, '2026-12-01', '2026-12-01', 100, NULL, 'start', 0, 20)",
            )
            it.execSQL("INSERT INTO vow_count (vowId, date, count) VALUES (1, '2026-12-02', 7)")
        }
        var enforcedWhileMigrating = false
        // Opens the file the app's way, but with foreign keys enforced from the start, migrations included.
        val enforcing = SupportSQLiteOpenHelper.Factory { config ->
            val room = config.callback
            FrameworkSQLiteOpenHelperFactory().create(
                SupportSQLiteOpenHelper.Configuration.builder(config.context)
                    .name(config.name)
                    .callback(
                        object : SupportSQLiteOpenHelper.Callback(room.version) {
                            override fun onConfigure(db: SupportSQLiteDatabase) {
                                room.onConfigure(db)
                                db.setForeignKeyConstraintsEnabled(true)
                            }
                            override fun onCreate(db: SupportSQLiteDatabase) = room.onCreate(db)
                            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                                db.query("PRAGMA foreign_keys").use { c -> c.moveToFirst(); enforcedWhileMigrating = c.getInt(0) == 1 }
                                room.onUpgrade(db, oldVersion, newVersion)
                            }
                            override fun onDowngrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) =
                                room.onDowngrade(db, oldVersion, newVersion)
                            override fun onOpen(db: SupportSQLiteDatabase) = room.onOpen(db)
                        },
                    )
                    .build(),
            )
        }
        val opened = PracticeDatabase.open(RuntimeEnvironment.getApplication(), MIGRATION_DB, enforcing).room
        try {
            assertEquals(listOf(1L), opened.vowDao().vows().first().map { it.id })
            assertTrue("foreign keys were enforced while migrating", enforcedWhileMigrating)
            assertEquals(listOf(100 to 20), opened.vowDao().terms().first().map { it.total to it.periodAmount })
            assertEquals(listOf(7), opened.vowDao().counts().first().map { it.count })
        } finally {
            opened.close()
        }
    }

    @Test fun `the app opens a version 1 file through every migration`() = runTest {
        migrations.createDatabase(MIGRATION_DB, 1).use {
            it.execSQL("INSERT INTO goal (id, practiceType, name, startDate) VALUES (1, 'nianjing', '大悲咒', '2026-12-01')")
            it.execSQL("INSERT INTO goal_target (goalId, effectiveFrom, target) VALUES (1, '2026-12-01', 21)")
        }
        val opened = PracticeDatabase.open(RuntimeEnvironment.getApplication(), MIGRATION_DB).room
        try {
            val goal = DaysRepository(opened, fixedToday()).day(date("12-03")).first().groups.single().goals.single()
            assertEquals(listOf("大悲咒", "21"), listOf(goal.name, "${goal.target}"))
            assertEquals(emptyList<Any>(), opened.vowDao().terms().first())
        } finally {
            opened.close()
        }
    }

    @Test fun `the first schema is exported for future migrations`() {
        val schema = File("schemas/dev.practicejournal.core.database.AppDatabase/1.json")
        assertTrue("missing ${schema.absolutePath}", schema.exists())
    }
}
