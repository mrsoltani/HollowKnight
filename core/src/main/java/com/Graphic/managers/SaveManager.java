package com.Graphic.managers;

import com.Graphic.models.GameSaveData;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

public class SaveManager {

    private static String dbUrl;


    public static GameSaveData currentSave;

    private static final String SAVE_DIR = ".ap-graphic-project/saves";
    private static final String SAVE_FILE = SAVE_DIR + "/savedata.db";
    private static final String BUNDLED_SAVE = "saves/savedata.db";

    public static void init() {
        FileHandle dbFile = getDatabaseFile();
        dbFile.parent().mkdirs();
        if (!dbFile.exists()) seedFromBundledSave(dbFile);

        dbUrl = "jdbc:sqlite:" + dbFile.file().getAbsolutePath();
        Gdx.app.log("SaveManager", "Save file: " + dbFile.file().getAbsolutePath());
        createTableIfNotExists();
    }

    private static FileHandle getDatabaseFile() {
        return Gdx.files.external(SAVE_FILE);
    }

    private static void seedFromBundledSave(FileHandle target) {
        FileHandle bundled = Gdx.files.internal(BUNDLED_SAVE);
        if (!bundled.exists()) return;
        FileHandle temp = target.sibling(target.name() + ".tmp");
        try {
            bundled.copyTo(temp);
            temp.moveTo(target);
        } catch (Exception e) {
            temp.delete();
            Gdx.app.error("SaveManager", "Could not copy the default save file.", e);
        }
    }

    private static void createTableIfNotExists() {
        String sql = "CREATE TABLE IF NOT EXISTS saves (\n"
            + " slot_id INTEGER PRIMARY KEY,\n"
            + " time_played REAL,\n"
            + " enemies_killed INTEGER,\n"
            + " deaths INTEGER,\n"
            + " charm_acquired_1 INTEGER,\n"
            + " charm_acquired_2 INTEGER,\n"
            + " wall_broken INTEGER,\n"
            + " game_beaten INTEGER,\n"
            + " last_area TEXT,\n"
            + " equipped_charm_1 TEXT,\n"
            + " equipped_charm_2 TEXT,\n"
            + " equipped_charm_3 TEXT\n"
            + ");";

        try (Connection conn = DriverManager.getConnection(dbUrl);
             Statement stmt = conn.createStatement()) {
            stmt.execute(sql);
        } catch (Exception e) {
            Gdx.app.error("SaveManager", "Failed to create database table.", e);
        }

        migrateAddColumnIfMissing("equipped_charm_1","INTEGER");
        migrateAddColumnIfMissing("equipped_charm_2","INTEGER");
        migrateAddColumnIfMissing("equipped_charm_3","INTEGER");
        migrateAddColumnIfMissing("charm_acquired_1","INTEGER");
        migrateAddColumnIfMissing("charm_acquired_2","INTEGER");
        migrateAddColumnIfMissing("equipped_charm_4","TEXT");
        migrateAddColumnIfMissing("equipped_charm_5","TEXT");
        migrateAddColumnIfMissing("warden_notch","INTEGER");
        migrateAddColumnIfMissing("crown_notch","INTEGER");
    }


    private static void migrateAddColumnIfMissing(String columnName, String type) {
        try (Connection conn = DriverManager.getConnection(dbUrl);
             Statement stmt = conn.createStatement()) {
            stmt.execute("ALTER TABLE saves ADD COLUMN " + columnName + " " + type + ";");
        } catch (Exception e) {
        }
    }


    public static GameSaveData loadSlot(int slotId) {
        String sql = "SELECT * FROM saves WHERE slot_id = ?";

        try (Connection conn = DriverManager.getConnection(dbUrl);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, slotId);
            ResultSet rs = pstmt.executeQuery();

            if (rs.next()) {
                GameSaveData data = new GameSaveData(
                    rs.getInt("slot_id"),
                    rs.getFloat("time_played"),
                    rs.getInt("enemies_killed"),
                    rs.getInt("deaths"),
                    rs.getInt("charm_acquired_1") == 1,
                    rs.getInt("charm_acquired_2") == 1,
                    rs.getInt("wall_broken") == 1,
                    rs.getInt("game_beaten") == 1,
                    rs.getString("last_area"),
                    rs.getString("equipped_charm_1"),
                    rs.getString("equipped_charm_2"),
                    rs.getString("equipped_charm_3")
                );
                data.equippedCharm4 = GameSaveData.parseCharmId(rs.getString("equipped_charm_4"));
                data.equippedCharm5 = GameSaveData.parseCharmId(rs.getString("equipped_charm_5"));
                data.wardenNotch = rs.getInt("warden_notch") == 1;
                data.crownNotch  = rs.getInt("crown_notch") == 1;
                return data;
            }
        } catch (Exception e) {
            Gdx.app.error("SaveManager", "Error loading save slot " + slotId, e);
        }

        return new GameSaveData(slotId);
    }

    public static void saveCurrentGame() {
        if (currentSave == null) return;

        String sql = "INSERT INTO saves (slot_id, time_played, enemies_killed, deaths, charm_acquired_1, charm_acquired_2, wall_broken, game_beaten, last_area, " +
            "equipped_charm_1, equipped_charm_2, equipped_charm_3, equipped_charm_4, equipped_charm_5, warden_notch, crown_notch) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) " +
            "ON CONFLICT(slot_id) DO UPDATE SET " +
            "time_played=excluded.time_played, " +
            "enemies_killed=excluded.enemies_killed, " +
            "deaths=excluded.deaths, " +
            "charm_acquired_1=excluded.charm_acquired_1, " +
            "charm_acquired_2=excluded.charm_acquired_2, " +
            "wall_broken=excluded.wall_broken, " +
            "game_beaten=excluded.game_beaten, " +
            "last_area=excluded.last_area, " +
            "equipped_charm_1=excluded.equipped_charm_1, " +
            "equipped_charm_2=excluded.equipped_charm_2, " +
            "equipped_charm_3=excluded.equipped_charm_3, " +
            "equipped_charm_4=excluded.equipped_charm_4, " +
            "equipped_charm_5=excluded.equipped_charm_5, " +
            "warden_notch=excluded.warden_notch, " +
            "crown_notch=excluded.crown_notch;";

        try (Connection conn = DriverManager.getConnection(dbUrl);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setInt(1, currentSave.slotId);
            pstmt.setFloat(2, currentSave.timePlayed);
            pstmt.setInt(3, currentSave.enemiesKilled);
            pstmt.setInt(4, currentSave.deaths);
            pstmt.setInt(5, currentSave.charmAcquired1 ? 1 : 0);
            pstmt.setInt(6, currentSave.charmAcquired2 ? 1 : 0);
            pstmt.setInt(7, currentSave.wallBroken ? 1 : 0);
            pstmt.setInt(8, currentSave.gameBeaten ? 1 : 0);
            pstmt.setString(9, currentSave.lastArea.name());
            pstmt.setString(10, currentSave.equippedCharm1.name());
            pstmt.setString(11, currentSave.equippedCharm2.name());
            pstmt.setString(12, currentSave.equippedCharm3.name());
            pstmt.setString(13, currentSave.equippedCharm4.name());
            pstmt.setString(14, currentSave.equippedCharm5.name());
            pstmt.setInt(15, currentSave.wardenNotch ? 1 : 0);
            pstmt.setInt(16, currentSave.crownNotch ? 1 : 0);

            pstmt.executeUpdate();
            Gdx.app.log("SaveManager", "Game saved successfully to slot " + currentSave.slotId);
        } catch (Exception e) {
            Gdx.app.error("SaveManager", "Error saving game.", e);
        }
    }


    public static void clearAllSaves() {
        try (Connection conn = DriverManager.getConnection(dbUrl);
             Statement stmt = conn.createStatement()) {
            stmt.executeUpdate("DELETE FROM saves;");
            Gdx.app.log("SaveManager", "All save slots cleared.");
        } catch (Exception e) {
            Gdx.app.error("SaveManager", "Failed to clear the save slots.", e);
        }
        currentSave = null;
    }

    public static void deleteAndResetDatabase() {
        try {
            FileHandle dbFile = getDatabaseFile();
            if (dbFile.exists()) {
                dbFile.delete();
                Gdx.app.log("SaveManager", "Database deleted successfully.");
            }
            createTableIfNotExists();
        } catch (Exception e) {
            Gdx.app.error("SaveManager", "Failed to clear the save database.", e);
        }
    }
}
