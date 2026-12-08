package com.Graphic.models;

import com.Graphic.Main;
import com.Graphic.managers.*;
import com.Graphic.models.boss.FalseKnight;
import com.Graphic.models.enemies.*;
import com.Graphic.models.enums.GameArea;
import com.Graphic.models.enums.GameMap;
import com.Graphic.models.enums.GameViewScreen;
import com.Graphic.models.spells.Damageable;
import com.Graphic.models.spells.Fireball;
import com.Graphic.models.spells.Scream;
import com.Graphic.utils.*;
import com.Graphic.views.ui.GameHUD;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.maps.MapProperties;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapRenderer;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.maps.tiled.renderers.OrthogonalTiledMapRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.ExtendViewport;
import com.badlogic.gdx.utils.viewport.Viewport;

import java.util.Arrays;

import static com.Graphic.utils.Constants.V_HEIGHT;
import static com.Graphic.utils.Constants.V_WIDTH;
public class GameScreen implements Screen {


    private OrthographicCamera camera;
    private OrthographicCamera screenCam;
    private Viewport           viewport;
    private SpriteBatch        batch;
    private ShapeRenderer      shapeRenderer;

    private Array<PlatformPuzzle> platformPuzzles;
    private Texture platformTexture;
    private Texture pressurePlateTexture;

    private TiledMap           tiledMap;
    private TiledMapRenderer   mapRenderer;
    private int[]              backgroundLayers;
    private int[]              foregroundLayers;
    private float              mapPixelWidth;
    private float              mapPixelHeight;


    private TextureAtlas       playerAtlas;
    private Player             player;
    private ZoteNPC            zote;
    private CharmEntity        charmEntity;
    private Array<SolidBlock>  solidBlocks;
    private Array<TeleportZone> teleportZones;
    private final com.Graphic.views.atmosphere.ExitShade exitShade = new com.Graphic.views.atmosphere.ExitShade();
    private Array<FallingSpikeEntity> fallingSpikes;


    private final Array<BaseEnemy> enemies = new Array<>();
    private final Array<BreakableProp> breakableProps = new Array<>();
    private Texture breakableCrystalTexture;
    private Texture brokenCrystalTexture;
    private final Array<Rectangle> enemyCollisionRects = new Array<>();
    private final Array<SolidBlock> puzzlePlatformSolids = new Array<>();



    private final com.badlogic.gdx.utils.ObjectSet<Damageable> hitThisSwing =
        new com.badlogic.gdx.utils.ObjectSet<>();
    private PlayerState prevPlayerState = PlayerState.IDLE;
    private final com.badlogic.gdx.utils.ObjectSet<RotatablePlatform> platformsHitThisSwing =
        new com.badlogic.gdx.utils.ObjectSet<>();

    private final Array<Rectangle> mapBoundaryWalls = new Array<>();
    private Texture            fallingSpikeTexture;
    private AmbientParticleSystem bgParticleSystem;
    private AmbientParticleSystem fgParticleSystem;
    private TextureRegion      singleParticleDot;


    private SpellManager       spellManager;



    private final Array<Damageable> spellTargets = new Array<>();


    private GameHUD            gameHUD;
    private com.Graphic.views.atmosphere.WorldFX worldFx;
    private com.Graphic.views.atmosphere.BossFX  bossFx;
    private com.Graphic.views.atmosphere.ParallaxBackdrop backdrop;
    private com.Graphic.views.atmosphere.AreaTitle areaTitle;
    private com.Graphic.views.atmosphere.PuzzleRoomFX puzzleFx;
    private com.Graphic.views.atmosphere.CharmShrine shrine;
    private NotchPickup crownNotch;
    private float crownCardTimer;
    private float hitStopTimer = 0f;
    private boolean wasPlayerDead = false;
    private float solveCutsceneTimer = 0f;

    private GameMap currentMap;
    private com.Graphic.models.boss.DriftingWarden warden;
    private Damageable wardenDamageable;
    private DreamPortal dreamPortal;
    private com.Graphic.views.atmosphere.DreamArenaArt dreamArt;
    private boolean wardenDeathStarted, wardenRewardShown;
    private Rectangle dreamArena;
    private final com.badlogic.gdx.utils.ObjectSet<BaseEnemy> deathFxDone =
        new com.badlogic.gdx.utils.ObjectSet<>();
    private boolean            initialized = false;
    private boolean            pause = false;
    private boolean            showHitboxes = false;


    private enum TransitionState { NONE, FADING_OUT, FADING_IN }
    private TransitionState    transitionState = TransitionState.NONE;
    private float              transitionAlpha = 0f;
    private static final float TRANSITION_SPEED = 2.5f;
    private GameMap            pendingTargetMap;
    private String             pendingSpawnName;

    private enum DeathTransitionState { NONE, FADING_OUT, BLACK_HOLD, FADING_IN }
    private DeathTransitionState deathTransitionState = DeathTransitionState.NONE;
    private float deathTransitionAlpha = 0f;
    private float deathBlackHoldTimer = 0f;
    private static final float DEATH_FADE_OUT_DURATION = 0.65f;
    private static final float DEATH_BLACK_HOLD_DURATION = 0.45f;
    private static final float DEATH_FADE_IN_DURATION = 0.75f;
    private BreakableWallEntity breakableWall;
    private TiledMapTileLayer breakableWallLayer;

    private BossDoor bossDoor;
    private Texture  bossDoorTexture;
    private FalseKnight falseKnight;
    private Damageable falseKnightDamageable;

    private Rectangle bossTrigger;
    private boolean bossActive = false;
    private Vector2 bossSpawnPoint;
    private Rectangle bossRoomBounds;

    private Array<LaserHazard> lasers;

    private static final Color BG_CROSSROADS   = new Color(0.1f, 0.1f, 0.3f, 1f);
    private static final Color BG_CRYSTAL_PEAK = new Color(0.07f, 0.11f, 0.17f, 1.0f);
    private static final Color BG_DREAM        = new Color(0.07f, 0.05f, 0.13f, 1f);
    private static final Color BG_TRANSITION   = new Color(
        (BG_CROSSROADS.r + BG_CRYSTAL_PEAK.r) / 2f,
        (BG_CROSSROADS.g + BG_CRYSTAL_PEAK.g) / 2f,
        (BG_CROSSROADS.b + BG_CRYSTAL_PEAK.b) / 2f,
        1f
    );
    private static final float BG_LERP_SPEED = 1.2f;

    private final Color currentBgColor = new Color(BG_CROSSROADS);
    private final Color targetBgColor  = new Color(BG_CROSSROADS);

    @Override
    public void show() {
        pause = false;
        if (initialized) return;
        initialized = true;

        camera    = new OrthographicCamera();
        viewport  = new ExtendViewport(V_WIDTH, V_HEIGHT, camera);
        viewport.apply();

        screenCam = new OrthographicCamera();
        screenCam.setToOrtho(false, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());

        playerAtlas   = new TextureAtlas(Gdx.files.internal("sprites/knight.atlas"));
        batch         = new SpriteBatch();
        shapeRenderer = new ShapeRenderer();
        spellManager  = new SpellManager();
        worldFx       = new com.Graphic.views.atmosphere.WorldFX(camera);
        puzzleFx      = new com.Graphic.views.atmosphere.PuzzleRoomFX(worldFx);
        spellManager.setImpactListener(new SpellManager.ImpactListener() {
            @Override public void fireballHit(float x, float y, boolean right, boolean v) {
                worldFx.spawnSpellImpact(x, y, right, v);
                hitStopTimer = Math.max(hitStopTimer, 0.05f);
                CameraManager.shake(9f, 0.14f);
            }
            @Override public void fireballWall(float x, float y, boolean right, boolean v) {
                worldFx.spawnSpellWallSplash(x, y, right, v);
                CameraManager.shake(5f, 0.1f);
            }
            @Override public void screamHit(float x, float y, boolean v) {
                worldFx.spawnScreamHit(x, y, v);
                hitStopTimer = Math.max(hitStopTimer, 0.035f);
            }
        });
        bossFx        = new com.Graphic.views.atmosphere.BossFX(worldFx);
        backdrop      = new com.Graphic.views.atmosphere.ParallaxBackdrop();
        areaTitle     = new com.Graphic.views.atmosphere.AreaTitle();
        spawn();
        gameHUD = new GameHUD(player.getMaxHealth());
        ScreenCapture.init(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    public void spawn(){
        if (gameHUD != null) gameHUD.resetEndScreen();
        if(SaveManager.currentSave.lastArea==GameArea.CROSSROADS){
            loadRoom(GameMap.CROSSROADS_01, "SpawnPlayer");
        }

        if(SaveManager.currentSave.lastArea==GameArea.CRYSTAL_PEAK){
            loadRoom(GameMap.CRYSTAL_PEAK_01, "SpawnPlayer");
        }
        player.reset();

    }

    private void loadRoom(GameMap targetMap, String spawnPointName) {
        if (player != null) player.silenceFootsteps();
        if (tiledMap != null) tiledMap.dispose();
        currentMap = targetMap;

        TiledMapHelper helper = new TiledMapHelper();
        tiledMap = helper.loadMap(targetMap.getFilePath());
        mapRenderer = new OrthogonalTiledMapRenderer(tiledMap);

        MapProperties props = tiledMap.getProperties();
        mapPixelWidth  = props.get("width", Integer.class) * props.get("tilewidth", Integer.class);
        mapPixelHeight = props.get("height", Integer.class) * props.get("tileheight", Integer.class);
        Mosquito.setMapBounds(new Rectangle(0, 0, mapPixelWidth, mapPixelHeight));

        CameraManager.init(camera, new Vector2(mapPixelWidth, mapPixelHeight));
        Array<Rectangle> cameraZones = helper.getCameraZones();
        CameraManager.setCameraZones(cameraZones);

        bossRoomBounds = helper.getBossRoom();
        if (bossRoomBounds == null && cameraZones != null && cameraZones.size > 0) {
            bossRoomBounds = cameraZones.first();
        }
        bossTrigger = helper.getBossTrigger();
        bossActive = false;
        solidBlocks   = helper.getSolidRectangles();
        breakableWall = helper.getBreakableWall();
        breakableWallLayer = (com.badlogic.gdx.maps.tiled.TiledMapTileLayer)
            tiledMap.getLayers().get("BreakableWall");
        if (breakableWallLayer != null) breakableWallLayer.setVisible(true);
        if (SaveManager.currentSave.wallBroken && breakableWall != null) {
            breakableWallLayer.setVisible(false);
            breakableWall = null;
        }
        if (breakableWall != null) {
            SolidBlock s = new SolidBlock(0, 0, 0, 0, false, false);
            s.bounds = breakableWall.getBounds();
            solidBlocks.add(s);
        }
        if (bossDoorTexture == null)
            bossDoorTexture = new Texture(Gdx.files.internal("maps/dynamic/door.png"));

        TiledMapHelper.BossDoorData doorData = helper.getBossDoor();
        bossDoor = (doorData != null)
            ? new BossDoor(bossDoorTexture, doorData.openPos, doorData.closedPos)
            : null;
        teleportZones = helper.getTeleportZones();
        exitShade.reset();
        AudioManager.stopEnemyChannels();
        splitLayersAroundMain("Main");

        initSpikes(helper);
        initLasers(helper);
        initParticles();
        initPuzzles(helper);
        if (puzzleFx != null) puzzleFx.setPuzzles(platformPuzzles);
        spawnPlayer(helper, spawnPointName);
        spawnEnemies(helper);
        spawnBreakableProps(helper);

        if(!SaveManager.currentSave.charmAcquired2) {
            if (charmEntity != null) charmEntity.dispose();
            CharmSpawnData charmData = helper.getCharmData();
            charmEntity = (charmData != null) ? new CharmEntity(charmData) : null;
        } else {
            charmEntity = null;
        }
        setupShrine(helper, targetMap);
        setupCrownNotch(helper, targetMap);

        Vector2 zoteSpawn = helper.findObjectPosition("logical", "SPAWN_ZOTE");
        if (zote != null) zote.dispose();
        zote = (zoteSpawn != null) ? new ZoteNPC(zoteSpawn) : null;
        if (falseKnight != null) falseKnight.dispose();
        falseKnight = null;
        falseKnightDamageable = null;
        bossActive = false;


        bossSpawnPoint = helper.findObjectPosition("logical", "BOSS_SPAWN");


        bossTrigger = helper.getBossTrigger();
        hitThisSwing.clear();
        if (player != null) {
            Rectangle pb = player.getBounds();
            camera.position.set(pb.x + pb.width / 2f, pb.y + pb.height / 2f, 0);
            updateCamera(999f);
        }

        if ("CROSSROADS".equals(targetMap.getAreaTag())) {
            SaveManager.currentSave.lastArea= GameArea.CROSSROADS;
            EventBus.emit(EventBus.Event.ENTER_CROSSROADS, targetMap.name());
        }
        if ("CRYSTAL_PEAK".equals(targetMap.getAreaTag())) {
            SaveManager.currentSave.lastArea= GameArea.CRYSTAL_PEAK;
            EventBus.emit(EventBus.Event.ENTER_CRYSTAL_PEAK);
        }
        if (worldFx != null) worldFx.setArea(targetMap.getAreaTag());
        if (bossFx != null) bossFx.setBoss(null, null);
        if (backdrop != null) backdrop.setRoom(targetMap.name(), targetMap.getAreaTag());
        if (worldFx != null) worldFx.setSolids(solidBlocks);
        setupDream(helper, targetMap);
        Color newTarget = resolveBgColorForTag(targetMap.getAreaTag());
        targetBgColor.set(newTarget);
    }

    private void setupShrine(TiledMapHelper helper, GameMap targetMap) {
        if (shrine != null) { shrine.dispose(); shrine = null; }
        if (targetMap != GameMap.CROSSROADS_04) return;
        CharmSpawnData data = helper.getCharmData();
        if (data == null || data.animPos == null) return;
        hideTileset("Holder");
        float cx = data.animPos.x, cy = data.animPos.y, floorY = 0f, ceilY = mapPixelHeight;
        for (SolidBlock b : solidBlocks) {
            if (b.bounds.x > cx || b.bounds.x + b.bounds.width < cx) continue;
            float top = b.bounds.y + b.bounds.height;
            if (top <= cy && top > floorY) floorY = top;
            if (b.bounds.y >= cy && b.bounds.y < ceilY) ceilY = b.bounds.y;
        }
        shrine = new com.Graphic.views.atmosphere.CharmShrine(worldFx, cx, floorY, cy, ceilY);
    }

    private void setupCrownNotch(TiledMapHelper helper, GameMap targetMap) {
        if (crownNotch != null) { crownNotch.dispose(); crownNotch = null; }
        if (targetMap != GameMap.CRYSTAL_PEAK_05 || SaveManager.currentSave.crownNotch) return;
        Vector2 east = helper.findObjectPosition("logical", "SPAWN_EAST");
        if (east == null) return;
        float x = east.x - CROWN_NOTCH_OFFSET, floorY = -1f;
        for (SolidBlock b : solidBlocks) {
            if (b.isDeadly || b.bounds.x > x || b.bounds.x + b.bounds.width < x) continue;
            float top = b.bounds.y + b.bounds.height;
            if (top <= east.y + 60f && top > floorY) floorY = top;
        }
        if (floorY < 0f) return;
        crownNotch = new NotchPickup(worldFx, x, floorY);
    }
    private static final float CROWN_NOTCH_OFFSET = 260f;

    private void hideTileset(String name) {
        com.badlogic.gdx.maps.tiled.TiledMapTileSet set = tiledMap.getTileSets().getTileSet(name);
        if (set == null) return;
        com.badlogic.gdx.utils.IntSet ids = new com.badlogic.gdx.utils.IntSet();
        for (com.badlogic.gdx.maps.tiled.TiledMapTile t : set) ids.add(t.getId());
        for (com.badlogic.gdx.maps.MapLayer ml : tiledMap.getLayers()) {
            if (!(ml instanceof com.badlogic.gdx.maps.tiled.TiledMapTileLayer)) continue;
            com.badlogic.gdx.maps.tiled.TiledMapTileLayer tl = (com.badlogic.gdx.maps.tiled.TiledMapTileLayer) ml;
            for (int y = 0; y < tl.getHeight(); y++) for (int x = 0; x < tl.getWidth(); x++) {
                com.badlogic.gdx.maps.tiled.TiledMapTileLayer.Cell c = tl.getCell(x, y);
                if (c != null && c.getTile() != null && ids.contains(c.getTile().getId())) tl.setCell(x, y, null);
            }
        }
    }

    private void setupDream(TiledMapHelper helper, GameMap targetMap) {
        if (warden != null) { warden.dispose(); warden = null; }
        wardenDamageable = null;
        wardenDeathStarted = false;
        wardenRewardShown = false;
        if (dreamPortal != null) { dreamPortal.dispose(); dreamPortal = null; }

        Vector2 portalPos = helper.findObjectPosition("logical", "DREAM_PORTAL");
        if (portalPos != null) dreamPortal = new DreamPortal(portalPos.x, portalPos.y);

        if (targetMap != GameMap.DREAM_ARENA) return;
        if (dreamArt == null) dreamArt = new com.Graphic.views.atmosphere.DreamArenaArt();
        dreamArena = new Rectangle(40f, 160f, mapPixelWidth - 80f, 1000f);
        Vector2 sp = helper.findObjectPosition("logical", "WARDEN_SPAWN");
        if (sp == null) sp = new Vector2(mapPixelWidth * 0.75f, 640f);
        warden = new com.Graphic.models.boss.DriftingWarden(sp.x, sp.y, dreamArena, worldFx);
        final com.Graphic.models.boss.DriftingWarden w = warden;
        wardenDamageable = new Damageable() {
            @Override public Rectangle getBounds() { return w.isVulnerable() ? w.getBounds() : null; }
            @Override public void takeDamage(float amount, boolean fromRight) { w.takeDamage(amount, fromRight); }
        };
        AudioManager.subscribeToBossEvents();
        EventBus.emit(EventBus.Event.ENTER_BOSS, "warden");
        bossFx.playIntro("THE DRIFTING", "WARDEN");
    }

    private void updateDream(float delta) {
        if (dreamPortal != null) {
            dreamPortal.update(delta, worldFx);
            if (transitionState == TransitionState.NONE && isNailHitting(dreamPortal.getBounds())) {
                dreamPortal.wake(worldFx);
                pendingTargetMap = GameMap.DREAM_ARENA;
                pendingSpawnName = "SPAWN_DREAM";
                transitionState  = TransitionState.FADING_OUT;
            }
        }
        if (dreamArt != null) dreamArt.update(delta);
        if (warden == null) return;

        Rectangle pb = player.getBounds();
        warden.update(delta, pb);

        PlayerState ps = player.getState();
        Rectangle attackBox = null;
        if (ps == PlayerState.ATTACK || ps == PlayerState.ATTACK_ALT) attackBox = player.getForwardAttackBox();
        else if (ps == PlayerState.DOWN_SLASH) attackBox = player.getDownwardAttackBox();
        else if (ps == PlayerState.UP_SLASH) attackBox = player.getUpwardAttackBox();
        if (attackBox != null
            && warden.nailHitGlaives(attackBox, pb.x + pb.width / 2f, ps == PlayerState.DOWN_SLASH)
            && ps == PlayerState.DOWN_SLASH) {
            player.triggerPogoBounce();
        }

        if (!player.isInvincible() && !player.isGodMode() && warden.hitsPlayer(pb)) {
            player.takeDamage(1, warden.damageFromRight(pb), true);
        }

        if (warden.isDead() && !wardenDeathStarted) {
            wardenDeathStarted = true;
            bossFx.startDeath(warden.getCenterX(), warden.getCenterY());
        }
        if (warden.consumeGatherStart()) AudioManager.playSFX("warden_gather");
        if (warden.consumeShatter()) {
            AudioManager.playSFX("warden_shatter");
            bossFx.burst(warden.getCenterX(), warden.getCenterY(), new Color(0.85f, 0.9f, 1f, 1f));
        }
        if (wardenDeathStarted && !wardenRewardShown && warden.isDeathFinished()
            && (bossFx.isDeathCinematicDone() || !bossFx.isDeathCinematicRunning())) {
            wardenRewardShown = true;
            String sub = "Drifting Warden defeated";
            if (!SaveManager.currentSave.wardenNotch) {
                SaveManager.currentSave.wardenNotch = true;
                sub = "Drifting Warden defeated  -  a new charm notch";
            }
            gameHUD.showQuoteCutscene("the dreamer wakes, and the warden rests", sub);
            wardenExitPending = true;
        }
    }

    private boolean isNailHitting(Rectangle r) {
        PlayerState ps = player.getState();
        Rectangle box = null;
        if (ps == PlayerState.ATTACK || ps == PlayerState.ATTACK_ALT) box = player.getForwardAttackBox();
        else if (ps == PlayerState.DOWN_SLASH) box = player.getDownwardAttackBox();
        else if (ps == PlayerState.UP_SLASH) box = player.getUpwardAttackBox();
        return box != null && box.overlaps(r);
    }

    private Color resolveBgColorForTag(String areaTag) {
        if ("DREAM".equals(areaTag))        return BG_DREAM;
        if ("CROSSROADS".equals(areaTag))   return BG_CROSSROADS;
        if ("CRYSTAL_PEAK".equals(areaTag)) return BG_CRYSTAL_PEAK;
        if ("TRANSITION".equals(areaTag))   return BG_TRANSITION;
        return currentBgColor;
    }
    @Override
    public void render(float delta) {
        delta = Math.min(delta, 0.05f);
        final float realDelta = delta;
        if (bossActive && falseKnight != null && falseKnight.isDead()
            && (bossFx.isDeathCinematicDone() || !bossFx.isDeathCinematicRunning())) {
            bossActive = false;
            triggerEndGame();
        }
        if (gameHUD.isShowingEndScreen()) {
            gameHUD.update(delta, player);
                worldFx.update(delta, player);
            worldFx.renderLightmap();
            renderGameWorld();
            worldFx.renderScreenOverlay(batch, screenCam);
            gameHUD.render(batch, shapeRenderer, screenCam.combined);
            return;
        }

        if (hitStopTimer > 0f) { hitStopTimer -= realDelta; delta *= 0.06f; }
        delta *= bossFx.timeScale();

        handleTransitions(delta);
        currentBgColor.lerp(targetBgColor, Math.min(1f, delta * BG_LERP_SPEED));
        if (player.isDead() && !wasPlayerDead) {
            Rectangle pbd = player.getBounds();
            worldFx.playerKilled(pbd.x + pbd.width / 2f, pbd.y + pbd.height / 2f);
        }
        wasPlayerDead = player.isDead();
        player.updateDeathSequence(delta);
        updateDeathTransition(delta);
        handleInput();

        if (pause) { enterPause(); pause = false; return; }

        boolean deathFreeze = player.isDeathFreezeActive();
        boolean respawnRevealLocked = deathTransitionState == DeathTransitionState.BLACK_HOLD
            || deathTransitionState == DeathTransitionState.FADING_IN;
        if (transitionState != TransitionState.FADING_OUT && !deathFreeze && !respawnRevealLocked) {
            SaveManager.currentSave.timePlayed += delta;
            Rectangle wallBounds = (breakableWall != null) ? breakableWall.getBounds() : null;
            Rectangle doorBounds = (bossDoor != null && bossDoor.isCollisionActive())
                ? bossDoor.getBounds()
                : null;

            player.update(delta, solidBlocks, wallBounds, doorBounds, enemies, mapPixelWidth, mapPixelHeight);
            if (!player.isDead()) {
                handleSpellCasts();
                updateSpellTargets();
                spellManager.update(delta, solidBlocks, spellTargets);
                handleNailDamage();

                updateFallingSpikes(delta);
                updateBreakableWall(delta);
                updateEnemies(delta);
                detectEnemyDeaths();
                updateLasers(delta);
                if (platformPuzzles != null) {
                    for (PlatformPuzzle puzzle : platformPuzzles) {
                        puzzle.update(delta, player.getBounds());

                        if (puzzle.consumeWrongPending()) {
                            worldFx.screenFlash(0.22f, new Color(1f, 0.25f, 0.3f, 1f));
                            Rectangle pr = puzzle.getPlate().getBounds();
                            worldFx.flashLight(pr.x + pr.width / 2f, pr.y + pr.height, 500f, 1f, 0.3f, 0.35f, 0.8f, 0.6f);
                            CameraManager.shake(6f, 0.25f);
                            AudioManager.playSFX("stalactite_impact", 0.6f);
                        }
                        if (puzzle.consumeSolvedPending()) {
                            CharmManager.unlockSharpShadow();
                            solveCutsceneTimer = 2.4f;
                        }
                    }
                }

                if (puzzleFx != null) puzzleFx.update(delta);
                if (crownNotch != null && crownNotch.update(delta, player.getBounds(),
                        Gdx.input.isKeyJustPressed(InputManager.getKeyCode(GameAction.UP)))) {
                    SaveManager.currentSave.crownNotch = true;
                    crownCardTimer = 0.9f;
                }
                if (crownCardTimer > 0f && (crownCardTimer -= delta) <= 0f)
                    gameHUD.showQuoteCutscene("from the crown, the whole kingdom lies below", "A new charm notch");
                if (shrine != null) {
                    shrine.update(delta, charmEntity != null && !charmEntity.isAcquired());
                    if (charmEntity != null) charmEntity.setBob(shrine.bob());
                }
                if (solveCutsceneTimer > 0f && (solveCutsceneTimer -= delta) <= 0f) {
                    gameHUD.triggerCharmUnlockCutscene(
                        "brilliance is the shape left behind by patience",
                        "Sharp Shadow"
                    );
                }
                if (charmEntity != null) charmEntity.update(delta, player, gameHUD);
                if (zote != null) zote.update(delta, player, gameHUD, solidBlocks);
                updateDream(delta);
            }
            if (!player.isDead() && !player.isGodMode()
                && !bossActive && bossTrigger != null && bossSpawnPoint != null) {
                if (bossTrigger.overlaps(player.getBounds())) {
                    bossActive = true;


                    falseKnight = new FalseKnight(bossSpawnPoint.x, bossSpawnPoint.y);
                    AudioManager.subscribeToBossEvents();
                    falseKnight.setSolidBlocks(solidBlocks);
                    falseKnight.setRoomBounds(bossRoomBounds);
                    bossFx.setBoss(falseKnight, bossRoomBounds);


                    final FalseKnight fk = falseKnight;
                    falseKnightDamageable = new Damageable() {
                        @Override public Rectangle getBounds() { return fk.getVulnerableBox(); }
                        @Override public void takeDamage(float amount, boolean fromRight) { fk.takeDamage((int) amount); }
                    };


                    if (bossDoor != null) bossDoor.trigger();


                    EventBus.emit(EventBus.Event.ENTER_BOSS);
                }
            }
            if (!player.isDead()) checkRoomTransitions();
        }
        if (!deathFreeze && !respawnRevealLocked && bossDoor != null) {
            bossDoor.update(delta);
        }
        if (falseKnight != null && falseKnight.isDead()) falseKnight.updateDying(delta);
        player.setCinematicImmune((falseKnight != null && falseKnight.isDead())
            || (warden != null && warden.isDead()));
        if (!respawnRevealLocked && !player.isDead() && !player.isGodMode()
            && falseKnight != null && !falseKnight.isDead()) {
            if (bossActive) {
                falseKnight.update(delta, player.getBounds());

                if (!player.isInvincible()) {
                    Rectangle hitbox = falseKnight.getContactBox(player.getBounds());
                    if (hitbox != null) {
                        float fkCX = hitbox.x + hitbox.width / 2f;
                        float plCX = player.getBounds().x + player.getBounds().width / 2f;
                        player.takeDamage(1, fkCX > plCX, true);
                    }
                }
            }
        }
        if (!deathFreeze && !respawnRevealLocked) {
            bgParticleSystem.update(delta, mapPixelWidth, mapPixelHeight);
            fgParticleSystem.update(delta, mapPixelWidth, mapPixelHeight);
            EffectManager.update(delta);
            worldFx.update(delta, player);
        }
        gameHUD.update(delta, player);


        updateCamera(delta);
        bossFx.update(realDelta);
        backdrop.update(realDelta);
        areaTitle.update(realDelta);


        collectLights();
        worldFx.renderLightmap();
        renderGameWorld();
        worldFx.renderScreenOverlay(batch, screenCam);
        bossFx.renderScreen(batch, screenCam);
        areaTitle.render(batch, screenCam);
        gameHUD.render(batch, shapeRenderer, screenCam.combined);
        worldFx.renderHudFx(batch, screenCam);
        renderTransitionOverlay();
        renderDeathOverlay();

        if (showHitboxes) drawHitboxes();
        drawSpellHitboxes();

        if (player.isReadyForDeathFade() && deathTransitionState == DeathTransitionState.NONE) {
            deathTransitionState = DeathTransitionState.FADING_OUT;
            deathTransitionAlpha = 0f;
        }

    }

    private void respawn(){
        player.reset();
        worldFx.resetDeath();
        wasPlayerDead = false;
        if (currentMap == GameMap.DREAM_ARENA) {
            loadRoom(GameMap.CROSSROADS_04, "SPAWN_PORTAL");
            SaveManager.currentSave.deaths++;
            return;
        }
        loadRoom(GameMap.CROSSROADS_01, "SpawnPlayer");
        SaveManager.currentSave.deaths++;
    }

    private void updateDeathTransition(float delta) {
        switch (deathTransitionState) {
            case FADING_OUT:
                deathTransitionAlpha = MathUtils.clamp(
                    deathTransitionAlpha + delta / DEATH_FADE_OUT_DURATION,
                    0f,
                    1f
                );
                if (deathTransitionAlpha >= 1f) {
                    respawn();
                    deathBlackHoldTimer = 0f;
                    deathTransitionState = DeathTransitionState.BLACK_HOLD;
                }
                break;
            case BLACK_HOLD:
                deathBlackHoldTimer += delta;
                if (deathBlackHoldTimer >= DEATH_BLACK_HOLD_DURATION) {
                    deathTransitionState = DeathTransitionState.FADING_IN;
                }
                break;
            case FADING_IN:
                deathTransitionAlpha = MathUtils.clamp(
                    deathTransitionAlpha - delta / DEATH_FADE_IN_DURATION,
                    0f,
                    1f
                );
                if (deathTransitionAlpha <= 0f) {
                    deathTransitionState = DeathTransitionState.NONE;
                }
                break;
            case NONE:
            default:
                break;
        }
    }

    private void handleSpellCasts() {
        if (player.consumeFireballCastTrigger()) {
            Rectangle pb = player.getBounds();
            float spawnX = pb.x + pb.width / 2f;
            float spawnY = pb.y + pb.height / 2f;
            boolean voidHeartActive = CharmManager.getStats().voidHeartActive;
            spellManager.spawnFireball(spawnX, spawnY, player.isFacingRight(), voidHeartActive);
        }

        if (player.consumeScreamCastTrigger()) {
            Rectangle pb = player.getBounds();
            float spawnX = pb.x + pb.width / 2f;
            float spawnY = pb.y + pb.height / 2f;
            boolean voidHeartActive = CharmManager.getStats().voidHeartActive;
            spellManager.spawnScream(spawnX, spawnY, voidHeartActive);
        }
    }

    private void updateSpellTargets() {
        spellTargets.clear();

        for (BaseEnemy e : enemies) {
            if (e.isAlive()) spellTargets.add(e);
        }

        if (falseKnight != null && !falseKnight.isDead() && falseKnightDamageable != null) {
            spellTargets.add(falseKnightDamageable);
        }
        if (warden != null && wardenDamageable != null && warden.isVulnerable()) {
            spellTargets.add(wardenDamageable);
        }
    }

    private void handleNailDamage() {
        PlayerState ps = player.getState();
        boolean enteringSwing = ps != prevPlayerState
            && (ps == PlayerState.ATTACK || ps == PlayerState.ATTACK_ALT || ps == PlayerState.DOWN_SLASH
                || ps == PlayerState.UP_SLASH);
        if (enteringSwing) { hitThisSwing.clear(); platformsHitThisSwing.clear(); }
        prevPlayerState = ps;

        Rectangle attackBox = null;
        if (ps == PlayerState.ATTACK || ps == PlayerState.ATTACK_ALT) {
            attackBox = player.getForwardAttackBox();
        } else if (ps == PlayerState.DOWN_SLASH) {
            attackBox = player.getDownwardAttackBox();
        } else if (ps == PlayerState.UP_SLASH) {
            attackBox = player.getUpwardAttackBox();
        }
        if (attackBox == null) return;

        Rectangle pb = player.getBounds();
        float playerCX = pb.x + pb.width / 2f;

        for (BreakableProp prop : breakableProps) prop.hit(attackBox, playerCX, worldFx);
        for (Damageable target : spellTargets) {
            if (hitThisSwing.contains(target)) continue;

            Rectangle tb = target.getBounds();
            if (tb == null || !attackBox.overlaps(tb)) continue;

            float targetCX = tb.x + tb.width / 2f;
            boolean fromRight = playerCX > targetCX;
            target.takeDamage(CharmManager.getStats().nailDamage * CharmManager.damageMultiplier(), fromRight);
            hitThisSwing.add(target);
            Rectangle hit = new Rectangle();
            com.badlogic.gdx.math.Intersector.intersectRectangles(attackBox, tb, hit);
            boolean bossHit = target == falseKnightDamageable || target == wardenDamageable;
            worldFx.spawnHitSparks(hit.x + hit.width / 2f, hit.y + hit.height / 2f, !fromRight,
                bossHit ? com.Graphic.views.atmosphere.WorldFX.INFECTION : com.badlogic.gdx.graphics.Color.WHITE);
            if (bossHit) hitStopTimer = Math.max(hitStopTimer, 0.045f);
            player.gainSoul();
            EventBus.emit(EventBus.Event.PLAYER_SOUL_GAIN);
            worldFx.spawnSoulWisps(hit.x + hit.width / 2f, hit.y + hit.height / 2f);
        }
        if (platformPuzzles != null) {
            for (PlatformPuzzle puzzle : platformPuzzles) {
                for (RotatablePlatform plat : puzzle.getPlatforms()) {
                    if (platformsHitThisSwing.contains(plat)) continue;
                    Rectangle pbnd = plat.getBounds();
                    if (!attackBox.overlaps(pbnd)) continue;
                    platformsHitThisSwing.add(plat);
                    float platCX = pbnd.x + pbnd.width / 2f;
                    plat.hit(playerCX > platCX);
                }
            }
        }
    }

    private void renderGameWorld() {
        ScreenUtils.clear(currentBgColor.r, currentBgColor.g, currentBgColor.b, 1f);
        backdrop.render(batch, screenCam, camera, mapPixelWidth, mapPixelHeight);

        mapRenderer.setView(camera);
        mapRenderer.render(backgroundLayers);
        if (currentMap == GameMap.DREAM_ARENA && dreamArt != null) {
            batch.setProjectionMatrix(camera.combined);
            batch.begin();
            float vw = camera.viewportWidth * camera.zoom, vh = camera.viewportHeight * camera.zoom;
            dreamArt.render(batch, solidBlocks,
                new Rectangle(camera.position.x - vw / 2f, camera.position.y - vh / 2f, vw, vh));
            batch.end();
        }

        batch.setProjectionMatrix(camera.combined);
        batch.begin();
        for (FallingSpikeEntity spike : fallingSpikes) spike.render(batch);
        for (LaserHazard laser : lasers) laser.render(batch);
        bgParticleSystem.draw(batch);

        if (zote != null) zote.render(batch);
        if (dreamPortal != null) dreamPortal.render(batch);
        for (BreakableProp prop : breakableProps) prop.render(batch);

        spellManager.render(batch);
        for (BaseEnemy e : enemies) e.render(batch);
        if (platformPuzzles != null) {
            if (platformPuzzles.size == 0) {
            }
            if (shrine != null) shrine.render(batch);
            if (crownNotch != null) crownNotch.render(batch);
            if (puzzleFx != null) puzzleFx.renderBehind(batch);
            for (PlatformPuzzle puzzle : platformPuzzles) {
                puzzle.getPlate().render(batch);
                for (RotatablePlatform plat : puzzle.getPlatforms()) {
                    plat.render(batch);
                }
            }
            if (puzzleFx != null) puzzleFx.renderFront(batch);
        }
        player.render(batch);
        EffectManager.render(batch);
        if (charmEntity != null) charmEntity.render(batch);

        if (bossDoor != null) bossDoor.render(batch);
        if (falseKnight != null) falseKnight.render(batch);
        if (warden != null) warden.render(batch);
        worldFx.renderWorldParticles(batch);
        batch.setColor(Color.WHITE);

        batch.end();

        mapRenderer.render(foregroundLayers);

        batch.begin();
        fgParticleSystem.draw(batch);
        batch.end();

        worldFx.compositeLighting(batch, screenCam);
        exitShade.render(batch, screenCam, teleportZones, player.getBounds(), mapPixelWidth, mapPixelHeight,
            Gdx.graphics.getDeltaTime());
        bossFx.renderWorld(batch, camera);
    }

    private void collectLights() {
        if (puzzleFx != null) puzzleFx.addLights();
        if (shrine != null) shrine.addLights();
        if (crownNotch != null) crownNotch.addLights();
        if (warden != null) warden.addLights(worldFx);
        if (dreamPortal != null) dreamPortal.addLights(worldFx);
        for (Fireball fb : spellManager.getFireballs()) {
            if (fb.isFinished()) continue;
            Rectangle hb = fb.getHitbox();
            float cx = hb.x + hb.width / 2f, cy = hb.y + hb.height / 2f;
            if (fb.getPhase() == Fireball.Phase.TRAVELING)
                worldFx.spawnSpellTrail(fb.getPosition().x, fb.getPosition().y, fb.isFacingRight(), fb.isVoidHeartActive());
            if (fb.isVoidHeartActive()) worldFx.addLight(cx, cy, 480f, 0.55f, 0.42f, 0.85f, 0.75f);
            else                        worldFx.addLight(cx, cy, 480f, 0.80f, 0.88f, 1.00f, 0.80f);
        }
        if (lasers != null) {
            for (LaserHazard l : lasers) {
                Rectangle b = l.getBounds();
                float ox = b.x + b.width / 2f, oy = b.y;
                if (l.getState() == LaserHazard.State.WINDUP) {
                    worldFx.addLight(ox, oy, 260f, 1f, 0.65f, 0.92f, 0.45f);
                } else if (l.isActive()) {
                    float tip = l.getTipY();
                    float len = oy - tip;
                    float flick = 0.9f + 0.1f * MathUtils.sin(l.getSpawnX() + System.nanoTime() * 4e-8f);
                    worldFx.addLightRect(ox - 170f, tip - 60f, 340f, len + 120f, 1f, 0.6f, 0.9f, 0.55f * flick);
                    worldFx.addLight(ox, oy, 320f, 1f, 0.7f, 0.95f, 0.6f);
                    if (l.getExtend() >= 1f) worldFx.addLight(ox, tip + 20f, 300f, 1f, 0.55f, 0.88f, 0.7f * flick);
                }
            }
        }
    }

    private void detectEnemyDeaths() {
        for (BaseEnemy e : enemies) {
            if (e.isAlive() || deathFxDone.contains(e)) continue;
            deathFxDone.add(e);
            Rectangle hb = e.getHitbox();
            worldFx.spawnDeathBurst(hb.x + hb.width / 2f, hb.y + hb.height / 2f, 1f);
            hitStopTimer = Math.max(hitStopTimer, 0.06f);
            CameraManager.shake(8f, 0.15f);
        }
    }

    private void handleInput() {
        if (Gdx.input.isKeyJustPressed(Input.Keys.D)) showHitboxes = !showHitboxes;
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) pause = true;
        if (Gdx.input.isKeyJustPressed(InputManager.getKeyCode(GameAction.INVENTORY))) enterInventory();

        if (Gdx.input.isKeyJustPressed(Input.Keys.T)) gameHUD.showDialogue("zote");

        boolean shift = Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT);
        if (shift && Gdx.input.isKeyJustPressed(Input.Keys.F1)) player.cheatFillSoul();
        if (shift && Gdx.input.isKeyJustPressed(Input.Keys.F2)) player.cheatRestoreOneMask();
        if (shift && Gdx.input.isKeyJustPressed(Input.Keys.F3)) loadRoom(GameMap.CROSSROADS_03, "SPAWN_EAST");

        if (shift && Gdx.input.isKeyJustPressed(Input.Keys.F5)) player.toggleGodMode();
        if (shift && Gdx.input.isKeyJustPressed(Input.Keys.F6)) CharmManager.toggleOneHitMode();

        boolean secret = Gdx.input.isKeyPressed(Input.Keys.CONTROL_LEFT) && shift;
        if (secret && Gdx.input.isKeyJustPressed(Input.Keys.NUM_9)) {
            boolean on = CharmManager.togglePowerCheat();
            worldFx.screenFlash(0.3f, on ? new Color(1f, 0.35f, 0.2f, 1f) : Color.WHITE);
            CameraManager.shake(on ? 12f : 5f, 0.25f);
        }
        if (secret && Gdx.input.isKeyJustPressed(Input.Keys.P) && platformPuzzles != null) {
            boolean any = false;
            for (PlatformPuzzle pz : platformPuzzles) any |= pz.cheatSolve();
            if (any) worldFx.screenFlash(0.25f, new Color(1f, 0.45f, 0.85f, 1f));
        }
    }

    private boolean wardenExitPending;

    private void handleTransitions(float delta) {
        if (wardenExitPending && gameHUD.isCardOpaque()) {
            wardenExitPending = false;
            loadRoom(GameMap.CROSSROADS_04, "SPAWN_PORTAL");
            return;
        }
        if (transitionState == TransitionState.FADING_OUT) {
            transitionAlpha += delta * TRANSITION_SPEED;
            if (transitionAlpha >= 1f) {
                transitionAlpha = 1f;
                loadRoom(pendingTargetMap, pendingSpawnName);
                transitionState = TransitionState.FADING_IN;
            }
        } else if (transitionState == TransitionState.FADING_IN) {
            transitionAlpha -= delta * TRANSITION_SPEED;
            if (transitionAlpha <= 0f) {
                transitionAlpha = 0f;
                transitionState = TransitionState.NONE;
            }
        }
    }

    private void updateFallingSpikes(float delta) {
        Rectangle pb = player.getBounds();
        for (FallingSpikeEntity spike : fallingSpikes) {
            if (spike.update(delta, pb, solidBlocks) && !player.isInvincible()) {
                boolean fromRight = spike.getBounds().x + spike.getBounds().width / 2f < pb.x + pb.width / 2f;
                player.takeDamage(1, fromRight);
            }
            Rectangle sb = spike.getBounds();
            float scx = sb.x + sb.width / 2f;
            if (spike.consumeTriggered()) {
                float top = sb.y + sb.height;
                worldFx.spawnDebris(sb.x, sb.x + sb.width, top - 40f, 7);
                worldFx.spawnSmoke(scx, top - 10f, 3, new Color(0.7f, 0.72f, 0.78f, 1f), 0.35f, false, sb.width * 0.5f);
                CameraManager.shake(3f, 0.15f);
            }
            if (spike.consumeLanded()) {
                float k = Math.min(1f, spike.getImpactSpeed() / 1000f);
                worldFx.spawnChunks(scx, sb.y + 6f, 10, 0.36f, 0.38f, 0.46f, 200f, 520f * (0.6f + 0.4f * k), 0f, 5f, 13f);
                worldFx.spawnGroundDust(scx, sb.y, 12, 0.6f + 0.6f * k, sb.width * 0.4f);
                worldFx.spawnSmoke(scx, sb.y + 20f, 3, new Color(0.7f, 0.72f, 0.78f, 1f), 0.3f, false, sb.width * 0.6f);
                CameraManager.shake(4f + 6f * k, 0.25f);
            }
        }
    }

    private void updateLasers(float delta) {
        if (lasers == null || lasers.size == 0) return;
        Rectangle pb = player.getBounds();
        for (LaserHazard laser : lasers) {
            laser.update(delta, solidBlocks);
            if (laser.consumeFireStart()) {
                worldFx.flashLight(laser.getSpawnX(), laser.getSpawnY(), 420f, 1f, 0.5f, 0.85f, 0.8f, 0.25f);
            }
            if (laser.isActive() && laser.getExtend() >= 1f) {
                if (MathUtils.randomBoolean(0.6f))
                    worldFx.spawnLaserSparks(laser.getSpawnX(), laser.getBeamEndY());
            }
            if (player.isGodMode() || player.isInvincible()) continue;
            if (laser.consumeDamageOnPlayer(pb)) {
                player.takeDamage(1, true);
            }
        }
    }

    private void updateBreakableWall(float delta) {
        if (breakableWall == null || breakableWall.isBroken()) return;

        breakableWall.update(delta);

        if (player.getHitWall()) {
            boolean justBroke = breakableWall.onHit();
            float pcx = player.getBounds().x + player.getBounds().width / 2f;
            if (justBroke) worldFx.spawnWallBreak(breakableWall.getBounds(), pcx);
            else           worldFx.spawnWallHit(breakableWall.getBounds(), pcx);
            EventBus.emit(EventBus.Event.BREAKABLE_WALL_HIT);

            if (justBroke) {
                SaveManager.currentSave.wallBroken=true;
                if (breakableWallLayer != null) breakableWallLayer.setVisible(false);

                for (int i = solidBlocks.size - 1; i >= 0; i--) {
                    if (solidBlocks.get(i).bounds == breakableWall.getBounds()) {
                        solidBlocks.removeIndex(i);
                        break;
                    }
                }

                EventBus.emit(EventBus.Event.BREAKABLE_WALL_BROKEN);
            }
        }
    }

    private void checkRoomTransitions() {
        if (transitionState != TransitionState.NONE) return;
        Rectangle pb = player.getBounds();
        for (TeleportZone zone : teleportZones) {
            if (!zone.bounds.overlaps(pb)) continue;
            GameMap nextMap = GameMap.fromString(zone.targetMapName);
            if (nextMap != null) {
                pendingTargetMap = nextMap;
                pendingSpawnName = zone.targetSpawnName;
                transitionState  = TransitionState.FADING_OUT;
            }
            break;
        }
    }

    private void updateCamera(float delta) {
        Rectangle pb = player.getBounds();
        float targetX = pb.x + pb.width / 2f;
        float targetY = pb.y + pb.height / 2f;


        CameraManager.update(targetX, targetY, delta);
    }

    private void initSpikes(TiledMapHelper helper) {
        if (fallingSpikeTexture == null) fallingSpikeTexture = new Texture(Gdx.files.internal("maps/dynamic/falling_spike.png"));
        fallingSpikes = new Array<>();
        for (FallingSpikeData data : helper.getFallingSpikes()) fallingSpikes.add(new FallingSpikeEntity(data, fallingSpikeTexture));
    }

    private void initLasers(TiledMapHelper helper) {
        if (lasers == null) lasers = new Array<>();
        lasers.clear();
        for (LaserSpawnData data : helper.getLaserSpawns()) {
            lasers.add(new LaserHazard(data.x, data.y, data.beamWidth, data.beamHeight));
        }
    }

    private void initParticles() {
        if (singleParticleDot == null) singleParticleDot = new TextureRegion(new Texture(Gdx.files.internal("sprites/dust_dot.png")));
        bgParticleSystem = new AmbientParticleSystem(singleParticleDot, 120, 0.2f, 0.5f);
        fgParticleSystem = new AmbientParticleSystem(singleParticleDot, 60, 0.6f, 1.2f);
        bgParticleSystem.populateRegion(mapPixelWidth, mapPixelHeight);
        fgParticleSystem.populateRegion(mapPixelWidth, mapPixelHeight);
        bgParticleSystem.setSolids(solidBlocks);
        fgParticleSystem.setSolids(solidBlocks);
        findDarkRockTiles();
        bgParticleSystem.setOccluder(this::isDarkRockBehind);
        fgParticleSystem.setOccluder((x, y) -> isPaintedInFront(x, y) || isDarkRockBehind(x, y));
    }

    private final com.badlogic.gdx.utils.IntSet darkRockTiles = new com.badlogic.gdx.utils.IntSet();

    private void findDarkRockTiles() {
        darkRockTiles.clear();
        if (backgroundLayers == null) return;
        com.badlogic.gdx.utils.ObjectMap<Texture, Pixmap> pixmaps = new com.badlogic.gdx.utils.ObjectMap<>();
        com.badlogic.gdx.utils.IntSet checked = new com.badlogic.gdx.utils.IntSet();
        try {
            for (int idx : backgroundLayers) {
                com.badlogic.gdx.maps.MapLayer ml = tiledMap.getLayers().get(idx);
                if (!(ml instanceof com.badlogic.gdx.maps.tiled.TiledMapTileLayer)) continue;
                com.badlogic.gdx.maps.tiled.TiledMapTileLayer tl = (com.badlogic.gdx.maps.tiled.TiledMapTileLayer) ml;
                for (int y = 0; y < tl.getHeight(); y++) for (int x = 0; x < tl.getWidth(); x++) {
                    com.badlogic.gdx.maps.tiled.TiledMapTileLayer.Cell cell = tl.getCell(x, y);
                    if (cell == null || cell.getTile() == null) continue;
                    int id = cell.getTile().getId();
                    if (!checked.add(id)) continue;
                    TextureRegion r = cell.getTile().getTextureRegion();
                    Pixmap pm = pixmaps.get(r.getTexture());
                    if (pm == null) {
                        com.badlogic.gdx.graphics.TextureData td = r.getTexture().getTextureData();
                        if (!td.isPrepared()) td.prepare();
                        Pixmap src = td.consumePixmap();
                        if (td.disposePixmap()) pm = src;
                        else {
                            pm = new Pixmap(src.getWidth(), src.getHeight(), src.getFormat());
                            pm.drawPixmap(src, 0, 0);
                        }
                        pixmaps.put(r.getTexture(), pm);
                    }
                    if (isDarkRegion(pm, r)) darkRockTiles.add(id);
                }
            }
        } catch (Exception e) {
            Gdx.app.error("GameScreen", "dark rock scan skipped: " + e.getMessage());
        } finally {
            for (Pixmap pm : pixmaps.values()) pm.dispose();
        }
    }

    private static boolean isDarkRegion(Pixmap pm, TextureRegion r) {
        int x0 = r.getRegionX(), y0 = r.getRegionY(), w = Math.abs(r.getRegionWidth()), h = Math.abs(r.getRegionHeight());
        float lum = 0f, alpha = 0f;
        int n = 0;
        for (int y = y0; y < y0 + h; y++) for (int x = x0; x < x0 + w; x++) {
            int c = pm.getPixel(x, y);
            float a = (c & 0xff) / 255f;
            lum += a * (0.3f * ((c >>> 24) & 0xff) + 0.59f * ((c >>> 16) & 0xff) + 0.11f * ((c >>> 8) & 0xff)) / 255f;
            alpha += a;
            n++;
        }
        if (n == 0) return false;
        return alpha / n > 0.85f && lum / n < 0.09f;
    }

    private boolean isDarkRockBehind(float wx, float wy) {
        if (backgroundLayers == null || darkRockTiles.size == 0) return false;
        for (int idx : backgroundLayers) {
            com.badlogic.gdx.maps.MapLayer ml = tiledMap.getLayers().get(idx);
            if (!(ml instanceof com.badlogic.gdx.maps.tiled.TiledMapTileLayer) || !ml.isVisible()) continue;
            com.badlogic.gdx.maps.tiled.TiledMapTileLayer tl = (com.badlogic.gdx.maps.tiled.TiledMapTileLayer) ml;
            com.badlogic.gdx.maps.tiled.TiledMapTileLayer.Cell cell =
                tl.getCell((int) (wx / tl.getTileWidth()), (int) (wy / tl.getTileHeight()));
            if (cell != null && cell.getTile() != null && darkRockTiles.contains(cell.getTile().getId())) return true;
        }
        return false;
    }


    private boolean isPaintedInFront(float wx, float wy) {
        if (foregroundLayers == null) return false;
        for (int idx : foregroundLayers) {
            com.badlogic.gdx.maps.MapLayer ml = tiledMap.getLayers().get(idx);
            if (!(ml instanceof com.badlogic.gdx.maps.tiled.TiledMapTileLayer) || !ml.isVisible()) continue;
            com.badlogic.gdx.maps.tiled.TiledMapTileLayer tl = (com.badlogic.gdx.maps.tiled.TiledMapTileLayer) ml;
            int cx = (int) (wx / tl.getTileWidth()), cy = (int) (wy / tl.getTileHeight());
            com.badlogic.gdx.maps.tiled.TiledMapTileLayer.Cell cell = tl.getCell(cx, cy);
            if (cell != null && cell.getTile() != null) return true;
        }
        return false;
    }

    private void spawnPlayer(TiledMapHelper helper, String spawnPointName) {
        Vector2 spawn = helper.findObjectPosition("logical", spawnPointName);
        if (spawn == null) spawn = helper.findObjectPosition("logical", "SpawnPlayer");
        if (spawn == null) spawn = new Vector2(100, 200);

        if (player == null) player = new Player(playerAtlas, spawn.x, spawn.y);
        else {
            player.getBounds().setPosition(spawn.x, spawn.y);
            player.velocity.set(0, 0);
        }
    }

    private void spawnBreakableProps(TiledMapHelper helper) {
        breakableProps.clear();
        for (var spawn : helper.getBreakablePropSpawns()) {
            if (!BreakableProp.MAP_NAME.equals(spawn.getName())) continue;
            if (breakableCrystalTexture == null) {
                breakableCrystalTexture = new Texture(Gdx.files.internal(BreakableProp.INTACT_ASSET));
                breakableCrystalTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
                brokenCrystalTexture = new Texture(Gdx.files.internal(BreakableProp.BROKEN_ASSET));
                brokenCrystalTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            }
            breakableProps.add(new BreakableProp(spawn.getRectangle(), breakableCrystalTexture, brokenCrystalTexture));
        }
    }

    private void spawnEnemies(TiledMapHelper helper) {
        for (BaseEnemy e : enemies) e.dispose();
        enemies.clear();
        deathFxDone.clear();

        for (TiledMapHelper.EnemySpawnData spawn : helper.getEnemySpawns()) {
            BaseEnemy enemy = createEnemy(spawn.type, spawn.x, spawn.y, spawn.patrolHalfWidth);
            if (enemy != null) enemies.add(enemy);
        }
    }

    private BaseEnemy createEnemy(String type, float x, float y, float patrolHalfWidth) {
        String key = type.toLowerCase().replaceAll("[\\s_]", "");
        BaseEnemy enemy;
        switch (key) {
            case "mosquito":
                enemy = new Mosquito(x, y, false);
                placeCentered(enemy, x, y, false);
                break;
            case "crystalcrawler":
                enemy = new CrystalCrawler(x, y, true);
                placeCentered(enemy, x, y, true);
                break;
            case "huskhornhead":
                enemy = new HuskHornhead(x, y, true);
                placeCentered(enemy, x, y, true);
                break;
            case "crystalguardian":
                enemy = new CrystalGuardian(x, y, true);
                placeCentered(enemy, x, y, true);
                break;
            case "cavehopper":
                enemy = new CaveHopper(x, y);
                placeCentered(enemy, x, y, true);
                break;
            case "wingedlancer":
                enemy = new WingedLancer(x, y);
                break;
            case "ceilingskitterer":
                enemy = new CeilingSkitterer(x, y, patrolHalfWidth);
                break;
            default:
                Gdx.app.error("GameScreen", "Unknown enemy type: " + type);
                return null;
        }
        return enemy;
    }

    private void placeCentered(BaseEnemy e, float x, float y, boolean feetOnPoint) {
        Rectangle hb = e.getHitbox();
        hb.x = x - hb.width / 2f;
        hb.y = feetOnPoint ? y : y - hb.height / 2f;
    }

    private final Rectangle damageBox = new Rectangle();

    private Rectangle damageBoxOf(BaseEnemy e) { return DamageBox.of(e.getHitbox(), damageBox); }

    private void updateEnemies(float delta) {
        if (enemies.isEmpty()) return;

        enemyCollisionRects.clear();
        for (SolidBlock b : solidBlocks) enemyCollisionRects.add(b.bounds);

        Rectangle pb = player.getBounds();
        float playerCX = pb.x + pb.width / 2f;

        for (BaseEnemy e : enemies) {
            e.update(delta, pb, enemyCollisionRects);

            if (!e.isAlive()) continue;

            Rectangle hb = e.getHitbox();
            float enemyCX = hb.x + hb.width / 2f;

            boolean bodyContact = hb.overlaps(pb);
            boolean hurtContact = damageBoxOf(e).overlaps(pb);
            if (!player.isInvincible()) {
                boolean dangerous = (hurtContact && e.dealsContactDamage()) || e.attackHits(pb);
                if (bodyContact && player.isShadowDashing()) {
                    e.takeDamage(5, playerCX > enemyCX);
                }
                if (dangerous) player.takeDamage(1, enemyCX > playerCX);
            }
            if(e instanceof CrystalGuardian){
                CrystalGuardian s=(CrystalGuardian) e;
                s.setPlatforms(enemyCollisionRects);
                if (s.isPlayerInBeam(player.getBounds()) && !player.isInvincible()) {
                    player.takeDamage(1, true);
                }

            }
        }
    }

    private void splitLayersAroundMain(String name) {
        int total = tiledMap.getLayers().getCount();
        int main  = tiledMap.getLayers().getIndex(name);
        if (main == -1) main = total;

        backgroundLayers = new int[main];
        for (int i = 0; i < main; i++) backgroundLayers[i] = i;

        foregroundLayers = new int[total - main];
        for (int i = main; i < total; i++) foregroundLayers[i - main] = i;
    }

    private void enterPause() {
        player.silenceFootsteps();
        ScreenCapture.beginCapture(); renderGameWorld(); ScreenCapture.endCapture();
        Main.getInstance().setInGame(true);
        Main.getInstance().setScreen(GameViewScreen.PauseMenu);
    }

    private void enterInventory() {
        player.silenceFootsteps();
        ScreenCapture.beginCapture(); renderGameWorld(); ScreenCapture.endCapture();
        Main.getInstance().setInGame(true);
        Main.getInstance().setScreen(GameViewScreen.InventoryScreen);
    }

    public void triggerEndGame() {
        player.silenceFootsteps();
        ScreenCapture.beginCapture();
        renderGameWorld();
        ScreenCapture.endCapture();
        EventBus.emit(EventBus.Event.ENTER_END);
        EventBus.emit(EventBus.Event.BOSS_FKNIGHT_DEATH);
        EventBus.emit(EventBus.Event.GAME_COMPLETED,SaveManager.currentSave.timePlayed);
        Main.getInstance().setInGame(false);
        gameHUD.triggerEndScreen();
    }

    private void renderDeathOverlay() {
        if (deathTransitionAlpha <= 0f) return;

        Gdx.gl.glEnable(com.badlogic.gdx.graphics.GL20.GL_BLEND);
        shapeRenderer.setProjectionMatrix(screenCam.combined);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(0f, 0f, 0f, deathTransitionAlpha);
        shapeRenderer.rect(0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        shapeRenderer.end();
        Gdx.gl.glDisable(com.badlogic.gdx.graphics.GL20.GL_BLEND);
    }

    private void renderTransitionOverlay() {
        if (transitionAlpha <= 0f) return;
        Gdx.gl.glEnable(com.badlogic.gdx.graphics.GL20.GL_BLEND);
        shapeRenderer.setProjectionMatrix(screenCam.combined);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        shapeRenderer.setColor(0f, 0f, 0f, transitionAlpha);
        shapeRenderer.rect(0, 0, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        shapeRenderer.end();
        Gdx.gl.glDisable(com.badlogic.gdx.graphics.GL20.GL_BLEND);
    }

    private void drawHitboxes() {
        shapeRenderer.setProjectionMatrix(camera.combined);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);

        for (SolidBlock b : solidBlocks) {
            shapeRenderer.setColor(b.isDeadly ? Color.RED : Color.GREEN);
            shapeRenderer.rect(b.bounds.x, b.bounds.y, b.bounds.width, b.bounds.height);
        }
        for (TeleportZone z : teleportZones) {
            shapeRenderer.setColor(Color.BLUE);
            shapeRenderer.rect(z.bounds.x, z.bounds.y, z.bounds.width, z.bounds.height);
        }
        for (FallingSpikeEntity spike : fallingSpikes) {
            shapeRenderer.setColor(Color.PURPLE);
            Rectangle tz = spike.getTriggerZone();
            shapeRenderer.rect(tz.x, tz.y, tz.width, tz.height);
            shapeRenderer.setColor(Color.ORANGE);
            Rectangle sb = spike.getBounds();
            shapeRenderer.rect(sb.x, sb.y, sb.width, sb.height);
        }
        if (lasers != null) {
            for (LaserHazard laser : lasers) laser.drawDebugHitbox(shapeRenderer);
        }
        if (breakableWall != null && breakableWall.isIntact()) {
            shapeRenderer.setColor(Color.CYAN);
            Rectangle wb = breakableWall.getBounds();
            shapeRenderer.rect(wb.x, wb.y, wb.width, wb.height);
        }
        if (bossDoor != null && bossDoor.isCollisionActive()) {
            shapeRenderer.setColor(Color.GOLD);
            Rectangle db = bossDoor.getBounds();
            shapeRenderer.rect(db.x, db.y, db.width, db.height);
        }
        if (zote != null) {
            shapeRenderer.setColor(Color.CORAL);
            Rectangle zb = zote.getBounds();
            shapeRenderer.rect(zb.x, zb.y, zb.width, zb.height);
        }
        if (falseKnight != null) {
            falseKnight.drawHitboxes(shapeRenderer);
        }
        if (warden != null && !warden.isDead()) {
            Rectangle wb = warden.getBounds(), wd = warden.getDamageBox();
            shapeRenderer.setColor(Color.RED);
            shapeRenderer.rect(wb.x, wb.y, wb.width, wb.height);
            shapeRenderer.setColor(Color.PINK);
            shapeRenderer.rect(wd.x, wd.y, wd.width, wd.height);
        }
        for (BaseEnemy e : enemies) {
            e.renderDebug(shapeRenderer);
            if (!e.isAlive()) continue;
            Rectangle db = damageBoxOf(e);
            shapeRenderer.setColor(Color.PINK);
            shapeRenderer.rect(db.x, db.y, db.width, db.height);
        }

        Rectangle fw = player.getForwardAttackBox();
        Rectangle dw = player.getDownwardAttackBox();
        if (fw != null) { shapeRenderer.setColor(Color.ORANGE); shapeRenderer.rect(fw.x, fw.y, fw.width, fw.height); }
        if (dw != null) { shapeRenderer.setColor(Color.MAGENTA); shapeRenderer.rect(dw.x, dw.y, dw.width, dw.height); }

        Rectangle pb = player.getBounds();
        shapeRenderer.setColor(Color.YELLOW);
        shapeRenderer.rect(pb.x, pb.y, pb.width, pb.height);

        for (Fireball fb : spellManager.getFireballs()) {
            shapeRenderer.setColor(fb.isVoidHeartActive() ? Color.RED : Color.YELLOW);
            Rectangle r = fb.getHitbox();
            shapeRenderer.rect(r.x, r.y, r.width, r.height);
        }
        for (Scream sc : spellManager.getScreams()) {
            if (!sc.isHitboxActive()) continue;
            shapeRenderer.setColor(sc.isVoidHeartActive() ? Color.RED : Color.YELLOW);
            float[] v = sc.getHitboxPolygon().getTransformedVertices();
            shapeRenderer.triangle(v[0], v[1], v[2], v[3], v[4], v[5]);
        }

        shapeRenderer.end();
    }

    private void drawSpellHitboxes() {
        shapeRenderer.setProjectionMatrix(camera.combined);
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        for (Fireball fb : spellManager.getFireballs()) {
            shapeRenderer.setColor(fb.isVoidHeartActive() ? Color.RED : Color.YELLOW);
            Rectangle r = fb.getHitbox();
            shapeRenderer.rect(r.x, r.y, r.width, r.height);
        }
        for (Scream sc : spellManager.getScreams()) {
            if (!sc.isHitboxActive()) continue;
            shapeRenderer.setColor(sc.isVoidHeartActive() ? Color.RED : Color.YELLOW);
            float[] v = sc.getHitboxPolygon().getTransformedVertices();
            shapeRenderer.triangle(v[0], v[1], v[2], v[3], v[4], v[5]);
        }
        shapeRenderer.end();
    }private void initPuzzles(TiledMapHelper helper) {
        for (SolidBlock s : puzzlePlatformSolids) solidBlocks.removeValue(s, true);
        puzzlePlatformSolids.clear();
        if (platformTexture == null)
            platformTexture = new Texture(Gdx.files.internal("maps/crystal peak/puzzle platform.png"));
        if (pressurePlateTexture == null)
            pressurePlateTexture = new Texture(Gdx.files.internal("maps/crystal peak/Mines_Layered_0050_a.png"));

        if (platformPuzzles != null) platformPuzzles.clear();
        else platformPuzzles = new Array<>();

        ObjectMap<String, Array<PlatformSpawnData>> platformGroups = helper.getPlatformGroups();
        ObjectMap<String, PressurePlateSpawnData> plateGroups = helper.getPressurePlateGroups();


        for (ObjectMap.Entry<String, PressurePlateSpawnData> entry : plateGroups) {
            String groupId = entry.key;
            Array<PlatformSpawnData> spawns = platformGroups.get(groupId);

            if (spawns == null || spawns.size == 0) {
                Gdx.app.error("GameScreen", "initPuzzles: plate group '" + groupId
                    + "' has NO matching platforms (check name casing/typos)");
                continue;
            }

            Array<RotatablePlatform> plats = new Array<>();
            for (PlatformSpawnData sd : spawns) plats.add(new RotatablePlatform(sd, platformTexture));

            PressurePlate plate = new PressurePlate(groupId, entry.value.x, entry.value.y, pressurePlateTexture);
            platformPuzzles.add(new PlatformPuzzle(groupId, plate, plats));

            for (RotatablePlatform plat : plats) {
                Array<SolidBlock> slabs = plat.buildCollisionSlabs();
                for (SolidBlock slab : slabs) {
                    puzzlePlatformSolids.add(slab);
                    solidBlocks.add(slab);
                }
            }
        }

    }
    @Override
    public void resize(int w, int w_height) {
        if (w <= 0 || w_height <= 0 || !initialized) return;
        viewport.update(w, w_height);
        screenCam.setToOrtho(false, w, w_height);
        if (gameHUD != null) gameHUD.resize(w, w_height);
        ScreenCapture.init(w, w_height);
    }

    @Override public void pause() {}
    @Override public void resume() {}
    @Override public void hide() {}

    @Override
    public void dispose() {
        if (tiledMap != null) tiledMap.dispose();
        if (playerAtlas != null) playerAtlas.dispose();
        if (batch != null) batch.dispose();
        if (shapeRenderer != null) shapeRenderer.dispose();
        if (fallingSpikeTexture != null) fallingSpikeTexture.dispose();
        if (charmEntity != null) charmEntity.dispose();
        if (gameHUD != null) gameHUD.dispose();
        if (bossFx != null) bossFx.dispose();
        if (puzzleFx != null) puzzleFx.dispose();
        if (shrine != null) shrine.dispose();
        if (crownNotch != null) crownNotch.dispose();
        if (warden != null) warden.dispose();
        if (dreamPortal != null) dreamPortal.dispose();
        if (dreamArt != null) dreamArt.dispose();
        if (backdrop != null) backdrop.dispose();
        if (areaTitle != null) areaTitle.dispose();
        if (worldFx != null) worldFx.dispose();
        exitShade.dispose();
        if (zote != null) zote.dispose();
        for (BaseEnemy e : enemies) e.dispose();
        enemies.clear();
        if (spellManager != null) spellManager.dispose();
        if (breakableCrystalTexture != null) breakableCrystalTexture.dispose();
        if (brokenCrystalTexture != null) brokenCrystalTexture.dispose();
        breakableProps.clear();
        if (bossDoorTexture != null) bossDoorTexture.dispose();
        if (falseKnight != null) falseKnight.dispose();
        if (lasers != null) lasers.clear();
        LaserHazard.disposeSharedAssets();
        if (platformTexture != null) platformTexture.dispose();
        if (pressurePlateTexture != null) pressurePlateTexture.dispose();
        ScreenCapture.dispose();
    }
}
