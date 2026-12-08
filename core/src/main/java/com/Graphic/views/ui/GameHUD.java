package com.Graphic.views.ui;

import com.Graphic.Main;
import com.Graphic.managers.*;
import com.Graphic.models.Player;
import com.Graphic.models.GameSaveData;
import com.Graphic.models.enums.GameViewScreen;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Align;

public class GameHUD {
    private final DialogueBox dialogueBox;
    private final SoulOrb soulOrb;
    private final HealthSystem healthSystem;
    private final AchievementPopup achievementPopup;
    private int lastKnownHealth;

    private boolean showingCharmCutscene = false;
    private float charmCutsceneAlpha = 0f;
    private float charmCutsceneTimer = 0f;
    private static final float CARD_BLOOM_IN    = 0.55f;
    private static final float CARD_QUOTE_START = 0.65f;
    private static final float CARD_LETTER_STEP = 0.04f;
    private static final float CARD_LETTER_FADE = 0.5f;
    private static final float CARD_HOLD_END    = 5.2f;
    private static final float CARD_TEXT_OUT    = 0.6f;
    private static final float CARD_WHITE_OUT   = 1.4f;
    private Texture cardBloom;
    private final GlyphLayout cardLayout = new GlyphLayout();

    private boolean showingEndScreen = false;
    private float endScreenTimer = 0f;
    private float endScreenBgAlpha = 0f;
    private static final float END_SCREEN_FADE_SPEED = 0.5f;

    private String cutsceneQuoteText = "no cost too great";
    private String cutsceneSubtitleText = null;


    public GameHUD(int playerMaxHealth) {
        dialogueBox = new DialogueBox(new Texture(Gdx.files.internal("ui/menu/Title Bottom.png")));
        soulOrb = new SoulOrb();
        healthSystem = new HealthSystem(playerMaxHealth);
        achievementPopup = new AchievementPopup();
        lastKnownHealth = playerMaxHealth;
    }

    public void update(float delta, Player player) {
        dialogueBox.update(delta);
        dialogueBox.handleInput();
        soulOrb.update(delta);
        healthSystem.update(delta);
        achievementPopup.update(delta);

        syncHud(player);

        if (showingCharmCutscene) {
            charmCutsceneTimer += delta;
            float t = charmCutsceneTimer;
            float outStart = CARD_HOLD_END + CARD_TEXT_OUT * 0.6f;
            if (t < CARD_BLOOM_IN) charmCutsceneAlpha = smooth(t / CARD_BLOOM_IN);
            else if (t < outStart) charmCutsceneAlpha = 1f;
            else charmCutsceneAlpha = 1f - smooth((t - outStart) / CARD_WHITE_OUT);
            if (t >= outStart + CARD_WHITE_OUT) {
                charmCutsceneAlpha = 0f;
                showingCharmCutscene = false;
            }
        }

        if (showingEndScreen) {
            endScreenTimer += delta;
            if (endScreenBgAlpha < 1f) {
                endScreenBgAlpha += delta * END_SCREEN_FADE_SPEED;
                if (endScreenBgAlpha > 1f) {
                    endScreenBgAlpha = 1f;
                }
            }
        }
    }

    private void syncHud(Player player) {
        int health = player.getHealth();
        if (health < lastKnownHealth) healthSystem.takeDamage(lastKnownHealth - health);
        else if (health > lastKnownHealth) healthSystem.heal(health - lastKnownHealth);
        lastKnownHealth = health;
        soulOrb.setSoul(player.getSoul());
    }

    public void triggerCharmCutscene() {
        triggerCharmCutscene("no cost too great", null);
    }

    public void showQuoteCutscene(String quote, String subtitle) {
        triggerCharmCutscene(quote, subtitle);
    }

    public void triggerCharmUnlockCutscene(String quote, String charmName) {
        triggerCharmCutscene(quote, charmName + " unlocked");
    }
    private void triggerCharmCutscene(String quote, String subtitle) {
        showingCharmCutscene = true;
        com.Graphic.managers.AudioManager.playSFX("quote_card_hit");
        charmCutsceneAlpha = 0f;
        charmCutsceneTimer = 0f;
        cutsceneQuoteText = quote;
        cutsceneSubtitleText = subtitle;
    }

    public boolean isCardOpaque() {
        return showingCharmCutscene && charmCutsceneTimer > CARD_BLOOM_IN + 0.35f
            && charmCutsceneTimer < CARD_HOLD_END;
    }

    public void resetEndScreen() {
        showingEndScreen = false;
        endScreenTimer = 0f;
        endScreenBgAlpha = 0f;
    }

    public boolean isShowingEndScreen() {
        return showingEndScreen;
    }

    public void triggerEndScreen() {
        showingEndScreen = true;
        endScreenTimer = 0f;
        endScreenBgAlpha = 0f;
        SaveManager.saveCurrentGame();
    }

    public void showDialogue(String key) {
        dialogueBox.show(DialogueManager.getInitialLines(key));
    }

    public void showDialogueText(String text) {
        dialogueBox.show(new String[]{ text });
    }

    public void closeDialogue() {
        dialogueBox.hide();
    }

    public void render(SpriteBatch batch, ShapeRenderer shapeRenderer, Matrix4 projectionMatrix) {
        batch.setProjectionMatrix(projectionMatrix);
        batch.begin();

        if (!showingEndScreen || endScreenBgAlpha < 1f) {
            dialogueBox.render(batch);
            soulOrb.render(batch);
            healthSystem.render(batch);
        }

        if (showingCharmCutscene || charmCutsceneAlpha > 0f) {
            batch.end();
            renderCharmCutscene(batch, shapeRenderer, projectionMatrix);
            batch.begin();
        }

        if (showingEndScreen) {
            batch.end();
            renderEndScreen(batch, shapeRenderer, projectionMatrix);
            batch.begin();
        }

        if (!showingEndScreen || endScreenBgAlpha < 1f) {
            achievementPopup.render(batch);
        }

        batch.end();
    }

    private static float smooth(float x) {
        x = MathUtils.clamp(x, 0f, 1f);
        return x * x * (3f - 2f * x);
    }

    private Texture cardBloom() {
        if (cardBloom == null) {
            int n = 128;
            com.badlogic.gdx.graphics.Pixmap pm = new com.badlogic.gdx.graphics.Pixmap(n, n, com.badlogic.gdx.graphics.Pixmap.Format.RGBA8888);
            pm.setBlending(com.badlogic.gdx.graphics.Pixmap.Blending.None);
            float c = (n - 1) / 2f;
            for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) {
                float d = (float) Math.sqrt((x - c) * (x - c) + (y - c) * (y - c)) / c;
                float a = smooth(1f - d);
                pm.drawPixel(x, y, Color.rgba8888(1f, 1f, 1f, a));
            }
            cardBloom = new Texture(pm);
            cardBloom.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            pm.dispose();
        }
        return cardBloom;
    }

    private void renderCharmCutscene(SpriteBatch batch, ShapeRenderer shapeRenderer, Matrix4 projectionMatrix) {
        float t = charmCutsceneTimer;
        float W = Gdx.graphics.getWidth(), H = Gdx.graphics.getHeight();
        float white = charmCutsceneAlpha;
        float textOut = 1f - smooth((t - CARD_HOLD_END) / CARD_TEXT_OUT);

        Gdx.gl.glEnable(com.badlogic.gdx.graphics.GL20.GL_BLEND);
        shapeRenderer.setProjectionMatrix(projectionMatrix);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        float edge = 0.88f, mid = 1f;
        float wash = t < CARD_BLOOM_IN + 0.3f ? white * white : white;
        Color cEdge = new Color(edge, edge, edge * 0.98f, wash);
        Color cMid = new Color(mid, mid, mid, wash);
        shapeRenderer.rect(0, 0, W, H / 2f, cEdge, cEdge, cMid, cMid);
        shapeRenderer.rect(0, H / 2f, W, H / 2f, cMid, cMid, cEdge, cEdge);
        shapeRenderer.end();

        batch.begin();
        if (t < CARD_BLOOM_IN + 0.3f) {
            float k = smooth(t / (CARD_BLOOM_IN + 0.3f));
            float size = (float) Math.sqrt(W * W + H * H) * 2.4f * k;
            batch.setBlendFunction(com.badlogic.gdx.graphics.GL20.GL_SRC_ALPHA, com.badlogic.gdx.graphics.GL20.GL_ONE);
            batch.setColor(1f, 1f, 1f, 1f - k * k);
            batch.draw(cardBloom(), W / 2f - size / 2f, H / 2f - size / 2f, size, size);
            batch.draw(cardBloom(), W / 2f - size / 4f, H / 2f - size / 4f, size / 2f, size / 2f);
            batch.setBlendFunction(com.badlogic.gdx.graphics.GL20.GL_SRC_ALPHA, com.badlogic.gdx.graphics.GL20.GL_ONE_MINUS_SRC_ALPHA);
            batch.setColor(Color.WHITE);
        }

        if (t < 1.2f) {
            batch.setBlendFunction(com.badlogic.gdx.graphics.GL20.GL_SRC_ALPHA, com.badlogic.gdx.graphics.GL20.GL_ONE);
            float f = t / 1.2f;
            float fa = (t < 0.06f ? t / 0.06f : 1f) * (1f - f) * (1f - f);
            float fw = W * (0.4f + 2.2f * com.badlogic.gdx.math.Interpolation.pow3Out.apply(f));
            float fh = H * (0.16f - 0.12f * f);
            batch.setColor(1f, 0.97f, 0.9f, fa);
            batch.draw(cardBloom(), W / 2f - fw / 2f, H / 2f - fh / 2f, fw, fh);
            batch.setColor(1f, 1f, 1f, fa * 0.8f);
            batch.draw(cardBloom(), W / 2f - fw * 0.3f, H / 2f - fh * 0.15f, fw * 0.6f, fh * 0.3f);
            if (t < 0.25f) {
                batch.setColor(1f, 1f, 1f, 0.9f * (1f - t / 0.25f));
                float ps = Math.max(W, H) * 2.2f;
                batch.draw(cardBloom(), W / 2f - ps / 2f, H / 2f - ps / 2f, ps, ps);
            }
            batch.setBlendFunction(com.badlogic.gdx.graphics.GL20.GL_SRC_ALPHA, com.badlogic.gdx.graphics.GL20.GL_ONE_MINUS_SRC_ALPHA);
            batch.setColor(Color.WHITE);
        }

        BitmapFont titleFont = FontManager.getTitle();
        BitmapFont bodyFont = FontManager.getBody();
        String quote = cutsceneQuoteText;
        float oldScaleX = titleFont.getData().scaleX, oldScaleY = titleFont.getData().scaleY;
        cardLayout.setText(titleFont, quote);
        if (cardLayout.width > W * 0.72f) {
            float f = W * 0.72f / cardLayout.width;
            titleFont.getData().setScale(oldScaleX * f, oldScaleY * f);
            cardLayout.setText(titleFont, quote);
        }
        float qw = cardLayout.width, qh = cardLayout.height;
        float textX = (W - qw) / 2f;
        float textY = (H + qh) / 2f + 20f;

        int n = quote.length();
        for (int i = 0; i < n; i++) {
            char ch = quote.charAt(i);
            if (ch == ' ') continue;
            float a = smooth((t - CARD_QUOTE_START - i * CARD_LETTER_STEP) / CARD_LETTER_FADE) * textOut;
            if (a <= 0f) continue;
            cardLayout.setText(titleFont, quote, 0, i, Color.WHITE, 0, Align.left, false, null);
            float x = textX + cardLayout.width;
            float rise = (1f - a) * 10f;
            titleFont.setColor(0.05f, 0.05f, 0.06f, a);
            titleFont.draw(batch, String.valueOf(ch), x, textY - rise);
        }
        titleFont.setColor(Color.WHITE);
        titleFont.getData().setScale(oldScaleX, oldScaleY);
        float quoteDone = CARD_QUOTE_START + n * CARD_LETTER_STEP + CARD_LETTER_FADE;

        float lineY = textY - qh - 34f;
        if (cutsceneSubtitleText != null) {
            float a = smooth((t - quoteDone + 0.1f) / 0.7f) * textOut;
            if (a > 0f) {
                cardLayout.setText(bodyFont, cutsceneSubtitleText);
                float subX = (W - cardLayout.width) / 2f;
                float subY = lineY - 26f;
                bodyFont.setColor(0.2f, 0.2f, 0.22f, a);
                bodyFont.draw(batch, cutsceneSubtitleText, subX, subY);
                bodyFont.setColor(Color.WHITE);
            }
        }
        batch.end();

        float grow = smooth((t - CARD_QUOTE_START - 0.4f) / 1.1f) * textOut;
        if (grow > 0f) {
            shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
            float half = Math.max(qw * 0.45f, 160f) * grow;
            float cx = W / 2f;
            Color lc = new Color(0.1f, 0.1f, 0.12f, 0.75f * textOut);
            Color lf = new Color(0.1f, 0.1f, 0.12f, 0f);
            shapeRenderer.rect(cx - 14f - half, lineY, half, 1.5f, lf, lc, lc, lf);
            shapeRenderer.rect(cx + 14f, lineY, half, 1.5f, lc, lf, lf, lc);
            float d = 5f * grow;
            shapeRenderer.setColor(lc);
            shapeRenderer.triangle(cx - d, lineY + 0.75f, cx, lineY + 0.75f + d, cx + d, lineY + 0.75f);
            shapeRenderer.triangle(cx - d, lineY + 0.75f, cx, lineY + 0.75f - d, cx + d, lineY + 0.75f);
            shapeRenderer.end();
        }
        Gdx.gl.glDisable(com.badlogic.gdx.graphics.GL20.GL_BLEND);
    }

    private void renderEndScreen(SpriteBatch batch, ShapeRenderer shapeRenderer, Matrix4 projectionMatrix) {
        Gdx.gl.glEnable(com.badlogic.gdx.graphics.GL20.GL_BLEND);
        shapeRenderer.setProjectionMatrix(projectionMatrix);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(0f, 0f, 0f, endScreenBgAlpha);
        shapeRenderer.rect(0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        shapeRenderer.end();
        Gdx.gl.glDisable(com.badlogic.gdx.graphics.GL20.GL_BLEND);

        batch.begin();
        BitmapFont titleFont = FontManager.getTitle();
        BitmapFont menuFont = FontManager.getMenu();
        BitmapFont bodyFont = FontManager.getBody();

        float titleAlpha = MathUtils.clamp(endScreenTimer - 1.0f, 0f, 1f);
        float statsAlpha = MathUtils.clamp(endScreenTimer - 2.5f, 0f, 1f);
        float quoteAlpha = MathUtils.clamp(endScreenTimer - 4.5f, 0f, 1f);
        float creditsAlpha = MathUtils.clamp(endScreenTimer - 6.5f, 0f, 1f);
        float buttonsAlpha = MathUtils.clamp(endScreenTimer - 8.0f, 0f, 1f);

        Color originalTitleColor = new Color(titleFont.getColor());
        Color originalMenuColor = new Color(menuFont.getColor());
        Color originalBodyColor = new Color(bodyFont.getColor());

        float cx = Gdx.graphics.getWidth() / 2f;
        float cy = Gdx.graphics.getHeight() / 2f;

        if (titleAlpha > 0f) {
            titleFont.setColor(1f, 1f, 1f, titleAlpha);
            GlyphLayout titleLayout = new GlyphLayout(titleFont, LocalizationManager.get("end.title"));
            titleFont.draw(batch, titleLayout, cx - (titleLayout.width / 2f), cy + 320);
        }

        if (statsAlpha > 0f) {
            int kills = 0;
            int deaths = 0;
            float time = 0f;

            GameSaveData save = SaveManager.currentSave;
            if (save != null) {
                kills = save.enemiesKilled;
                deaths = save.deaths;
                time = save.timePlayed;
            }

            int hours = (int) (time / 3600);
            int minutes = (int) ((time % 3600) / 60);
            int seconds = (int) (time % 60);
            String timeStr = String.format("%02d:%02d:%02d", hours, minutes, seconds);

            String statsStr = LocalizationManager.get("end.kills") + ": " + kills + "\n\n" +
                LocalizationManager.get("end.deaths") + ": " + deaths + "\n\n" +
                LocalizationManager.get("end.time") + ": " + timeStr;

            menuFont.setColor(0.9f, 0.9f, 0.9f, statsAlpha);
            GlyphLayout statsLayout = new GlyphLayout(menuFont, statsStr, menuFont.getColor(), 0, Align.center, false);
            menuFont.draw(batch, statsLayout, cx, cy + 160);
        }

        if (quoteAlpha > 0f) {
            bodyFont.setColor(0.8f, 0.8f, 0.8f, quoteAlpha);
            GlyphLayout quoteLayout = new GlyphLayout(bodyFont, LocalizationManager.get("end.quote"), bodyFont.getColor(), 0, Align.center, false);
            bodyFont.draw(batch, quoteLayout, cx, cy - 140);
        }

        if (creditsAlpha > 0f) {
            bodyFont.setColor(0.6f, 0.6f, 0.6f, creditsAlpha);
            GlyphLayout creditsLayout = new GlyphLayout(bodyFont, LocalizationManager.get("end.credits"), bodyFont.getColor(), 0, Align.center, false);
            bodyFont.draw(batch, creditsLayout, cx, cy - 260);
        }

        if (buttonsAlpha > 0f) {
            String restartText = LocalizationManager.get("end.restart");
            String menuText = LocalizationManager.get("end.menu");

            GlyphLayout restartLayout = new GlyphLayout(menuFont, restartText);
            GlyphLayout menuLayout = new GlyphLayout(menuFont, menuText);

            float buttonSpacing = 150f;
            float totalWidth = restartLayout.width + buttonSpacing + menuLayout.width;
            float startX = cx - (totalWidth / 2f);
            float buttonsY = cy - 360f;

            float restartX = startX;
            float menuX = startX + restartLayout.width + buttonSpacing;

            float mx = Gdx.input.getX();
            float my = Gdx.graphics.getHeight() - Gdx.input.getY();

            boolean restartHovered = mx >= restartX && mx <= restartX + restartLayout.width &&
                my >= buttonsY - restartLayout.height && my <= buttonsY;

            boolean menuHovered = mx >= menuX && mx <= menuX + menuLayout.width &&
                my >= buttonsY - menuLayout.height && my <= buttonsY;

            if (buttonsAlpha >= 1f) {
                if (restartHovered) {
                    menuFont.setColor(Color.YELLOW);
                    if (Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
                        Main.getInstance().setScreen(GameViewScreen.StartGameMenu);
                    }
                } else {
                    menuFont.setColor(1f, 1f, 1f, buttonsAlpha);
                }
            } else {
                menuFont.setColor(1f, 1f, 1f, buttonsAlpha);
            }
            menuFont.draw(batch, restartLayout, restartX, buttonsY);

            if (buttonsAlpha >= 1f) {
                if (menuHovered) {
                    menuFont.setColor(Color.YELLOW);
                    if (Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
                        Main.getInstance().setScreen(GameViewScreen.MainMenu);
                    }
                } else {
                    menuFont.setColor(1f, 1f, 1f, buttonsAlpha);
                }
            } else {
                menuFont.setColor(1f, 1f, 1f, buttonsAlpha);
            }
            menuFont.draw(batch, menuLayout, menuX, buttonsY);
        }

        titleFont.setColor(originalTitleColor);
        menuFont.setColor(originalMenuColor);
        bodyFont.setColor(originalBodyColor);

        batch.end();
        EventBus.emit(EventBus.Event.ENTER_END);
    }

    public void resize(int w, int h) {
        soulOrb.resize(w, h);
        healthSystem.resize(w, h);
    }

    public void dispose() {
        if (cardBloom != null) cardBloom.dispose();
        soulOrb.dispose();
        healthSystem.dispose();
    }
}
