package dev.gearturner.sparklauncher.core.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import dev.gearturner.sparklauncher.core.data.db.MIGRATION_8_9
import dev.gearturner.sparklauncher.core.data.db.SparkDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), SparkDatabase::class.java)

    @Test
    fun version1LayoutSurvivesMigrationTo2() {
        helper.createDatabase(DB_NAME, 1).apply {
            execSQL(
                "INSERT INTO workspace_items (id, type, container, folder_id, page, cell_x, cell_y, span_x, span_y, " +
                    "package_name, class_name, user_serial, custom_title) " +
                    "VALUES (7, 'APP', 'dock', NULL, 0, 2, 0, 1, 1, 'com.example', 'com.example.Main', 0, 'Mine')",
            )
            close()
        }
        val migrated = helper.runMigrationsAndValidate(DB_NAME, 2, true)
        migrated.query("SELECT id, container, cell_x, custom_title, shortcut_id FROM workspace_items").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(7L, cursor.getLong(0))
            assertEquals("dock", cursor.getString(1))
            assertEquals(2, cursor.getInt(2))
            assertEquals("Mine", cursor.getString(3))
            assertTrue(cursor.isNull(4))
        }
        migrated.query("SELECT COUNT(*) FROM app_overrides").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }
    }

    @Test
    fun version2ShortcutsSurviveMigrationTo3() {
        helper.createDatabase(DB_NAME, 2).apply {
            execSQL(
                "INSERT INTO workspace_items (id, type, container, page, cell_x, cell_y, span_x, span_y, " +
                    "package_name, class_name, user_serial, custom_title, shortcut_id) " +
                    "VALUES (3, 'SHORTCUT', 'desktop', 1, 0, 2, 1, 1, 'com.maps', 'com.maps.Main', 0, 'Home', 'home')",
            )
            close()
        }
        val migrated = helper.runMigrationsAndValidate(DB_NAME, 3, true)
        migrated.query("SELECT shortcut_id, page, app_widget_id, widget_options FROM workspace_items").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("home", cursor.getString(0))
            assertEquals(1, cursor.getInt(1))
            assertTrue(cursor.isNull(2))
            assertTrue(cursor.isNull(3))
        }
    }

    @Test
    fun version3OverridesSurviveMigrationTo4() {
        helper.createDatabase(DB_NAME, 3).apply {
            execSQL(
                "INSERT INTO app_overrides (package_name, class_name, user_serial, hidden, custom_label) " +
                    "VALUES ('com.bank', 'com.bank.Main', 0, 1, 'Money')",
            )
            close()
        }
        val migrated = helper.runMigrationsAndValidate(DB_NAME, 4, true)
        migrated.query("SELECT hidden, custom_label, icon_pack, icon_drawable FROM app_overrides").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
            assertEquals("Money", cursor.getString(1))
            assertTrue(cursor.isNull(2))
            assertTrue(cursor.isNull(3))
        }
    }

    @Test
    fun existingRowsBecomeTheDrawerLayoutInVersion5() {
        helper.createDatabase(DB_NAME, 4).apply {
            execSQL(
                "INSERT INTO workspace_items (id, type, container, page, cell_x, cell_y, span_x, span_y, " +
                    "package_name, class_name, user_serial) VALUES (4, 'APP', 'desktop', 0, 1, 1, 1, 1, 'com.a', 'com.a.Main', 0)",
            )
            close()
        }
        val migrated = helper.runMigrationsAndValidate(DB_NAME, 5, true)
        migrated.query("SELECT layout FROM workspace_items WHERE id = 4").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("drawer", cursor.getString(0))
        }
    }

    @Test
    fun version6OverridesSurviveMigrationTo7WithNoSwipes() {
        helper.createDatabase(DB_NAME, 6).apply {
            execSQL(
                "INSERT INTO app_overrides (package_name, class_name, user_serial, hidden, custom_label) " +
                    "VALUES ('com.bank', 'com.bank.Main', 0, 1, 'Money')",
            )
            close()
        }
        val migrated = helper.runMigrationsAndValidate(DB_NAME, 7, true)
        migrated.query("SELECT hidden, custom_label, swipe_up, swipe_down FROM app_overrides").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
            assertEquals("Money", cursor.getString(1))
            assertTrue(cursor.isNull(2))
            assertTrue(cursor.isNull(3))
        }
    }

    @Test
    fun version7OverridesSurviveMigrationTo8NotRemovedFromHome() {
        helper.createDatabase(DB_NAME, 7).apply {
            execSQL(
                "INSERT INTO app_overrides (package_name, class_name, user_serial, hidden, custom_label) " +
                    "VALUES ('com.bank', 'com.bank.Main', 0, 1, 'Money')",
            )
            close()
        }
        val migrated = helper.runMigrationsAndValidate(DB_NAME, 8, true)
        migrated.query("SELECT hidden, custom_label, home_removed FROM app_overrides").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
            assertEquals("Money", cursor.getString(1))
            assertEquals(0, cursor.getInt(2))
        }
    }

    @Test
    fun version8HomeAppTitlesBecomeAppNamesInVersion9() {
        helper.createDatabase(DB_NAME, 8).apply {
            val columns = "(id, type, container, page, cell_x, cell_y, span_x, span_y, package_name, class_name, user_serial, custom_title, shortcut_id, layout)"
            // an app renamed on two tiles, where the newer tile wins, and one renamed in the drawer before
            execSQL("INSERT INTO workspace_items $columns VALUES (1, 'APP', 'desktop', 0, 0, 0, 2, 2, 'com.chat', 'com.chat.Main', 0, 'Old', NULL, 'drawer')")
            execSQL("INSERT INTO workspace_items $columns VALUES (2, 'APP', 'dock', 0, 0, 0, 1, 1, 'com.chat', 'com.chat.Main', 0, 'Chat', NULL, 'home_only')")
            execSQL("INSERT INTO workspace_items $columns VALUES (3, 'APP', 'desktop', 0, 2, 0, 2, 2, 'com.bank', 'com.bank.Main', 0, 'Wallet', NULL, 'drawer')")
            execSQL("INSERT INTO workspace_items $columns VALUES (4, 'SHORTCUT', 'desktop', 0, 4, 0, 2, 2, 'com.maps', 'com.maps.Main', 0, 'Home', 'home', 'drawer')")
            execSQL("INSERT INTO workspace_items $columns VALUES (5, 'FOLDER', 'desktop', 0, 6, 0, 2, 2, NULL, NULL, NULL, 'Games', NULL, 'drawer')")
            execSQL("INSERT INTO workspace_items $columns VALUES (6, 'APP', 'desktop', 1, 0, 0, 2, 2, 'com.plain', 'com.plain.Main', 0, NULL, NULL, 'drawer')")
            execSQL(
                "INSERT INTO app_overrides (package_name, class_name, user_serial, hidden, custom_label, home_removed) " +
                    "VALUES ('com.bank', 'com.bank.Main', 0, 1, 'Money', 0)",
            )
            close()
        }
        val migrated = helper.runMigrationsAndValidate(DB_NAME, 9, true, MIGRATION_8_9)
        migrated.query("SELECT package_name, hidden, custom_label FROM app_overrides ORDER BY package_name").use { cursor ->
            assertEquals(2, cursor.count)
            assertTrue(cursor.moveToFirst())
            assertEquals("com.bank", cursor.getString(0))
            assertEquals(1, cursor.getInt(1))
            assertEquals("Wallet", cursor.getString(2))
            assertTrue(cursor.moveToNext())
            assertEquals("com.chat", cursor.getString(0))
            assertEquals(0, cursor.getInt(1))
            assertEquals("Chat", cursor.getString(2))
        }
        migrated.query("SELECT id, custom_title FROM workspace_items ORDER BY id").use { cursor ->
            val titles = buildMap { while (cursor.moveToNext()) put(cursor.getLong(0), cursor.getString(1)) }
            assertEquals(mapOf(1L to null, 2L to null, 3L to null, 4L to "Home", 5L to "Games", 6L to null), titles)
        }
    }

    @Test
    fun version9FoldersSurviveMigrationTo10WithNoSwipes() {
        helper.createDatabase(DB_NAME, 9).apply {
            val columns = "(id, type, container, page, cell_x, cell_y, span_x, span_y, custom_title, layout)"
            execSQL("INSERT INTO workspace_items $columns VALUES (1, 'FOLDER', 'desktop', 0, 0, 0, 2, 2, 'Games', 'drawer')")
            close()
        }
        val migrated = helper.runMigrationsAndValidate(DB_NAME, 10, true)
        migrated.query("SELECT custom_title, swipe_up, swipe_down FROM workspace_items").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Games", cursor.getString(0))
            assertTrue(cursor.isNull(1))
            assertTrue(cursor.isNull(2))
        }
    }

    private companion object {
        const val DB_NAME = "migration-test"
    }
}
