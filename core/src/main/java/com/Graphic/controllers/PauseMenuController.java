package com.Graphic.controllers;

import com.Graphic.Main;
import com.Graphic.managers.CharmManager;
import com.Graphic.managers.SaveManager;
import com.Graphic.models.Charm;
import com.Graphic.models.enums.GameViewScreen;

public class PauseMenuController {
    public static void resume() {
        Main.getInstance().setScreen(GameViewScreen.GameScreen);
    }

    public static void switchToSettings() {
        Main.getInstance().setScreen(GameViewScreen.SettingsMenu);
    }
    public static void switchToCheatCodes() {
        Main.getInstance().setScreen(GameViewScreen.CheatsScreen);
    }

    public static void saveAndQuit() {
        CharmManager.writeEquippedCharms(SaveManager.currentSave);
        SaveManager.saveCurrentGame();
        Main.getInstance().setInGame(false);
        Main.getInstance().setScreen(GameViewScreen.MainMenu);
    }
}
