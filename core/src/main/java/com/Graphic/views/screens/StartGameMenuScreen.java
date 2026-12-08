package com.Graphic.views.screens;

import com.Graphic.controllers.MainMenuController;
import com.Graphic.controllers.StartGameController;
import com.Graphic.managers.FontManager;
import com.Graphic.managers.LocalizationManager;
import com.Graphic.managers.SaveManager;
import com.Graphic.models.GameSaveData;
import com.Graphic.models.enums.GameArea;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;

import static com.Graphic.utils.Constants.SettingsMenu.TITLE_Y;
import static com.Graphic.utils.Constants.V_HEIGHT;

public class StartGameMenuScreen extends BaseMenuScreen {


    private static final float HIGHER_TITLE_OFFSET   = 150f;
    private static final float NUMBER_COLUMN_PADDING = -90f;
    private static final float SLOT_SPACING          = 200f;
    private static final float STARTING_Y            = V_HEIGHT - 320f;
    private static final float CLEAR_BUTTON_Y        = 135f;
    private static final float BACK_BUTTON_Y         = 60f;
    private static final int   CLEAR_INDEX           = 4;
    private static final int   BACK_INDEX            = 5;
    private static final float CONFIRM_WINDOW        = 3.5f;

    private float confirmTimer;
    private float clearedTimer;


    private Texture texCrossroads;
    private Texture texCrystalPeak;
    private Texture texEmpty;

    private final GameSaveData[] saveSlots = new GameSaveData[4];


    private float slotDrawWidth  = 600f;
    private float slotDrawHeight = 120f;

    @Override
    protected void onShow() {
        texCrossroads  = new Texture(Gdx.files.internal("ui/start game/crossroads.png"));
        texCrystalPeak = new Texture(Gdx.files.internal("ui/start game/crystalpeak.png"));
        texEmpty       = new Texture(Gdx.files.internal("ui/start game/empty.png"));


        slotDrawWidth  = 1200f;
        slotDrawHeight = 180f;

        for (int i = 0; i < 4; i++) {
            saveSlots[i] = SaveManager.loadSlot(i + 1);
        }
    }

    @Override
    protected String getTitle() {
        return LocalizationManager.get("menu.select_save");
    }

    @Override
    protected int getItemCount() {
        return 6;
    }

    @Override
    protected float getItemY(int index) {
        if (index == BACK_INDEX) return BACK_BUTTON_Y;
        if (index == CLEAR_INDEX) return CLEAR_BUTTON_Y;
        return STARTING_Y - (index * SLOT_SPACING);
    }

    @Override
    protected float getRowStartX(int index) {
        if (index == BACK_INDEX) return centeredStartX(LocalizationManager.get("menu.back"), FontManager.getMenu());
        if (index == CLEAR_INDEX) return centeredStartX(clearLabel(), FontManager.getMenu());
        return (viewport.getWorldWidth() - slotDrawWidth) / 2f;
    }

    @Override
    protected float getRowEndX(int index) {
        if (index == BACK_INDEX) return centeredEndX(LocalizationManager.get("menu.back"), FontManager.getMenu());
        if (index == CLEAR_INDEX) return centeredEndX(clearLabel(), FontManager.getMenu());
        return (viewport.getWorldWidth() + slotDrawWidth) / 2f;
    }

    @Override
    protected void renderHeader() {
        String t = getTitle();
        layout.setText(FontManager.getTitle(), t);
        FontManager.getTitle().setColor(1f, 1f, 1f, 1f);


        float raisedY = TITLE_Y + HIGHER_TITLE_OFFSET;

        FontManager.getTitle().draw(batch, t,
            (viewport.getWorldWidth() - layout.width) / 2f, raisedY);

        float dw = titleBottom.getWidth();
        float dh = titleBottom.getHeight();
        batch.draw(titleBottom, (viewport.getWorldWidth() - dw) / 2f, raisedY - dh - 90f);
    }

    @Override
    protected void renderItems() {
        float centerX = viewport.getWorldWidth() / 2f;
        float startX  = centerX - (slotDrawWidth / 2f);

        BitmapFont titleFont = FontManager.getTitle();
        BitmapFont menuFont  = FontManager.getMenu();


        for (int i = 0; i < 4; i++) {
            GameSaveData slotData = saveSlots[i];
            float yPos = getItemY(i);


            Texture slotBg = texEmpty;
            if (slotData.lastArea == GameArea.CROSSROADS) slotBg = texCrossroads;
            else if (slotData.lastArea == GameArea.CRYSTAL_PEAK) slotBg = texCrystalPeak;


            Color tint = (i == selectedIndex) ? Color.WHITE : new Color(0.6f, 0.6f, 0.6f, 0.9f);
            batch.setColor(tint);


            batch.draw(slotBg, startX, yPos - (slotDrawHeight / 2f), slotDrawWidth, slotDrawHeight);
            batch.setColor(Color.WHITE);


            titleFont.setColor(tint);
            String numberStr = String.valueOf(i + 1);
            layout.setText(titleFont, numberStr);
            titleFont.draw(batch, numberStr, startX - NUMBER_COLUMN_PADDING - layout.width, yPos + (layout.height / 2f));


            if (slotData.lastArea != GameArea.NONE) {
                int totalSeconds = (int) slotData.timePlayed;
                int hours   = totalSeconds / 3600;
                int minutes = (totalSeconds % 3600) / 60;

                String timeStr = String.format("%dh %02dm", hours, minutes);
                menuFont.setColor(tint);
                layout.setText(menuFont, timeStr);


                float timeX = (startX + slotDrawWidth) - layout.width - 70f;
                float timeY = (yPos - (slotDrawHeight / 2f)) + layout.height + 20f;

                menuFont.draw(batch, timeStr, timeX, timeY);
            }
        }


        float dt = Gdx.graphics.getDeltaTime();
        if (selectedIndex != CLEAR_INDEX) confirmTimer = 0f;
        confirmTimer = Math.max(0f, confirmTimer - dt);
        clearedTimer = Math.max(0f, clearedTimer - dt);
        boolean sel = selectedIndex == CLEAR_INDEX;
        if (confirmTimer > 0f) {
            float pulse = 0.75f + 0.25f * (float) Math.sin(confirmTimer * 9f);
            menuFont.setColor(1f, 0.32f * pulse, 0.3f * pulse, 1f);
        } else if (clearedTimer > 0f) {
            menuFont.setColor(0.75f, 0.9f, 1f, 1f);
        } else {
            menuFont.setColor(sel ? new Color(1f, 0.55f, 0.5f, 1f) : new Color(0.55f, 0.3f, 0.3f, 0.75f));
        }
        drawCentered(clearLabel(), getItemY(CLEAR_INDEX), menuFont);

        menuFont.setColor(BACK_INDEX == selectedIndex ? Color.WHITE : new Color(0.35f, 0.35f, 0.4f, 0.75f));
        drawCentered(LocalizationManager.get("menu.back"), getItemY(BACK_INDEX), menuFont);
        menuFont.setColor(Color.WHITE);
    }

    @Override
    protected void selectCurrent() {
        if (selectedIndex == BACK_INDEX) {
            goBack();
        } else if (selectedIndex == CLEAR_INDEX) {
            if (confirmTimer > 0f) {
                confirmTimer = 0f;
                SaveManager.clearAllSaves();
                com.Graphic.managers.AchievementManager.resetAll();
                for (int i = 0; i < 4; i++) saveSlots[i] = SaveManager.loadSlot(i + 1);
                clearedTimer = 2.5f;
            } else {
                confirmTimer = CONFIRM_WINDOW;
            }
        } else {

            SaveManager.currentSave = saveSlots[selectedIndex];

            if (SaveManager.currentSave.lastArea == GameArea.NONE) {
                SaveManager.currentSave.lastArea = GameArea.CROSSROADS;
            }
            StartGameController.startGame();
        }
    }

    private String clearLabel() {
        if (confirmTimer > 0f) return tr("menu.clear_memory.confirm", "Press again to erase everything");
        if (clearedTimer > 0f) return tr("menu.clear_memory.done", "Memory cleared");
        return tr("menu.clear_memory", "Clear memory");
    }

    private static String tr(String key, String fallback) {
        try { return LocalizationManager.get(key); } catch (Exception e) { return fallback; }
    }

    @Override
    protected void goBack() {
        MainMenuController.returnToMainMenu();
    }

    @Override
    protected void onDispose() {
        if (texCrossroads != null) texCrossroads.dispose();
        if (texCrystalPeak != null) texCrystalPeak.dispose();
        if (texEmpty != null) texEmpty.dispose();
    }
}
