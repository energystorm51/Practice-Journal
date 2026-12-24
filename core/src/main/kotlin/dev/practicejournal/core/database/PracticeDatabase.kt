package dev.practicejournal.core.database

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteOpenHelper

/**
 * The app's database as `app` sees it: something to open once and hand to the repositories.
 * The Room classes stay internal, so screens can't reach the tables directly.
 */
class PracticeDatabase internal constructor(internal val room: AppDatabase) {

    fun close() = room.close()

    companion object {
        /** Opens (or creates) the database file. Call once per process, from AppContainer. */
        fun open(context: Context): PracticeDatabase = open(context, "practice-journal.db")

        /**
         * A database in memory, for app tests: nothing is kept, and every query and transaction
         * runs straight away on the thread that asks, so a test dispatcher decides when it happens.
         */
        fun inMemory(context: Context): PracticeDatabase =
            PracticeDatabase(
                Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
                    .allowMainThreadQueries()
                    .setQueryExecutor(Runnable::run)
                    .setTransactionExecutor(Runnable::run)
                    .build(),
            )

        /**
         * The same, on another file, so tests can open a file the way the app does. A test can
         * pass its own [helperFactory], for example to open with foreign keys enforced.
         */
        internal fun open(
            context: Context,
            fileName: String,
            helperFactory: SupportSQLiteOpenHelper.Factory? = null,
        ): PracticeDatabase =
            PracticeDatabase(
                Room.databaseBuilder(context, AppDatabase::class.java, fileName)
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
                    .apply { if (helperFactory != null) openHelperFactory(helperFactory) }
                    .build(),
            )
    }
}
