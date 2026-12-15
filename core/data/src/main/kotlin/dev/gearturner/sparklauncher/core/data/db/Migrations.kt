package dev.gearturner.sparklauncher.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dev.gearturner.sparklauncher.core.model.SUBGRID

/**
 * home rows move from whole cells to half cells, so every desktop position and size doubles and
 * the layout looks exactly as before. dock slots and folder ranks keep their meaning.
 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "UPDATE workspace_items SET cell_x = cell_x * $SUBGRID, cell_y = cell_y * $SUBGRID, " +
                "span_x = span_x * $SUBGRID, span_y = span_y * $SUBGRID WHERE container = '${ContainerNames.DESKTOP}'",
        )
    }
}

/**
 * a name given to an app icon on home now belongs to the app itself, so the drawer, search and
 * widget picker show it too. each renamed home app moves its title onto the app, the newest tile
 * winning when one app was renamed on several, and replaces a name given in the drawer since the
 * home name is the one the user last saw. the tiles' own titles are then cleared. pinned shortcuts
 * and folders keep their titles, which are not app names.
 */
val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        fun renamedApps(p: String) = "${p}type = 'APP' AND ${p}custom_title IS NOT NULL AND ${p}package_name IS NOT NULL " +
            "AND ${p}class_name IS NOT NULL AND ${p}user_serial IS NOT NULL"
        db.execSQL(
            "INSERT OR IGNORE INTO app_overrides (package_name, class_name, user_serial, hidden, home_removed) " +
                "SELECT DISTINCT package_name, class_name, user_serial, 0, 0 FROM workspace_items WHERE ${renamedApps("")}",
        )
        db.execSQL(
            "UPDATE app_overrides SET custom_label = (" +
                "SELECT w.custom_title FROM workspace_items w WHERE ${renamedApps("w.")} " +
                "AND w.package_name = app_overrides.package_name AND w.class_name = app_overrides.class_name " +
                "AND w.user_serial = app_overrides.user_serial ORDER BY w.id DESC LIMIT 1" +
                ") WHERE EXISTS (" +
                "SELECT 1 FROM workspace_items w WHERE ${renamedApps("w.")} " +
                "AND w.package_name = app_overrides.package_name AND w.class_name = app_overrides.class_name " +
                "AND w.user_serial = app_overrides.user_serial)",
        )
        db.execSQL("UPDATE workspace_items SET custom_title = NULL WHERE type = 'APP'")
    }
}

/** every hand written migration, for the database builder and the migration tests */
val MANUAL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_5_6, MIGRATION_8_9)
