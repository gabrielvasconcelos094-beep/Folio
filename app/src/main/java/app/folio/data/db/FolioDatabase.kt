package app.folio.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Banco local do Folio.
 *
 * Regras de evolução do esquema:
 *  - Cada mudança incrementa [version] e ganha uma Migration explícita em [Migrations].
 *  - O esquema de cada versão é exportado em app/schemas (versionado no git).
 *  - Nunca usar fallbackToDestructiveMigration: perder dados do usuário não é aceitável.
 */
@Database(
    entities = [FolderEntity::class, NoteEntity::class, BlockEntity::class, CopyHistoryEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class FolioDatabase : RoomDatabase() {
    abstract fun folders(): FolderDao
    abstract fun notes(): NoteDao
    abstract fun blocks(): BlockDao
    abstract fun copyHistory(): CopyHistoryDao

    companion object {
        const val NAME = "folio.db"

        fun build(context: Context): FolioDatabase =
            Room.databaseBuilder(context.applicationContext, FolioDatabase::class.java, NAME)
                .addMigrations(*Migrations.ALL)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
    }
}

object Migrations {
    /** Migrações futuras são adicionadas aqui (ex.: MIGRATION_1_2). */
    val ALL: Array<androidx.room.migration.Migration> = emptyArray()
}
