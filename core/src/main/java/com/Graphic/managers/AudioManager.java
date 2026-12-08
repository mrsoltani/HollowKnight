package com.Graphic.managers;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.math.MathUtils;

import java.util.HashMap;
import java.util.Map;

public class AudioManager {

    private static final String PREFS_NAME = "audio_settings";
    private static final String LANCER_SFX = "audio/sfx/enemies/winged lancer/";
    private static Preferences prefs;


    private static float   masterVolume = 0.75f;
    private static boolean musicEnabled = true;
    private static boolean sfxEnabled   = true;
    private static float   musicVolume  = 0.2f;


    private static final Map<String, Sound> sounds   = new HashMap<>();
    private static final Map<String, Music> musicMap = new HashMap<>();


    private static Music  currentMusic;
    private static String currentMusicKey = "";


    private static boolean isFading     = false;
    private static float   fadeTimer    = 0f;
    private static final float OUT_DIP_TIME  = 8.0f;
    private static final float OUT_DIP_LEVEL = 0.20f;
    private static final float OUT_TAIL_TIME = 12.0f;
    private static final float FADE_IN_DELAY = 1.8f;
    private static final float FADE_IN_TIME  = 8.0f;
    private static final java.util.Map<String, Float> QUICK_ENTRY = java.util.Map.of("false knight", 1.0f, "warden", 1.5f);
    private static final java.util.Map<String, Float> QUICK_EXIT = java.util.Map.of("warden", 2.0f);
    private static float fadeInDelay = FADE_IN_DELAY, fadeInTime = FADE_IN_TIME;
    private static final Map<Music, float[]> outState = new HashMap<>();
    private static final java.util.List<Music> fadingOuts = new java.util.ArrayList<>();
    private static final Map<Music, Float> musicLevel = new HashMap<>();
    private static Music   fadingInMusic;
    private static String  pendingMusicKey = "";


    private static class ChannelState {
        Sound sound;
        long id;
    }
    private static final Map<String, ChannelState> channels = new HashMap<>();
    private static boolean bossEventsSubscribed = false;
    private static int lastLancerVoice;
    private static int lastLancerSwing;
    private static int lancerChargesUntilLongCall = 6;





    public static void init() {
        prefs        = Gdx.app.getPreferences(PREFS_NAME);
        masterVolume = prefs.getFloat("masterVolume", 0.75f);
        musicEnabled = prefs.getBoolean("musicEnabled", true);
        sfxEnabled   = prefs.getBoolean("sfxEnabled", true);

        loadAllAssets();
        subscribeToPlayerEvents();
        subscribeToAreaEvents();
    }

    private static void loadAllAssets() {
        loadMusic("menu",                 "audio/music/Menu.mp3");
        loadMusic("false knight",         "audio/music/Boss.mp3");
        loadMusic("forgotten crossroads", "audio/music/Forgotten Crossroads.mp3");
        loadMusic("forgotten crossroads 2", "audio/music/Forgotten Crossroads 2.mp3");
        loadMusic("secret room",          "audio/music/Secret Room.mp3");
        loadMusic("warden",               "audio/music/Galien.mp3");
        for (String k : CROSSROADS_TRACKS) {
            Music m = musicMap.get(k);
            if (m == null) continue;
            m.setLooping(false);
            m.setOnCompletionListener(done -> onCrossroadsTrackEnded(k));
        }
        loadMusic("crystal peak",         "audio/music/Crystal Peak.mp3");
        loadMusic("end screen",         "audio/music/Sealed Vessel.mp3");


        loadSFX("ui_hover",       "audio/sfx/ui/Ui Change Selection.mp3");
        loadSFX("ui_select",      "audio/sfx/ui/Ui Button Confirm.mp3");
        loadSFX("ui_confirm",     "audio/sfx/ui/Ui Button Confirm.mp3");
        loadSFX("ui_save",        "audio/sfx/ui/Ui Save.mp3");



        loadSFX("hero_walk",        "audio/sfx/player/Hero Walk Footsteps Stone.mp3");
        loadSFX("hero_run",         "audio/sfx/player/Hero Run Footsteps Stone.mp3");
        loadSFX("hero_jump",        "audio/sfx/player/Hero Jump.mp3");
        loadSFX("hero_wings",       "audio/sfx/player/Hero Wings.mp3");
        loadSFX("hero_land_soft",   "audio/sfx/player/Hero Land Soft.mp3");
        loadSFX("hero_land_hard",   "audio/sfx/player/Hero Land Hard.mp3");
        loadSFX("hero_dash",        "audio/sfx/player/Hero Dash.mp3");
        loadSFX("hero_shade_dash_1","audio/sfx/player/Hero Shade Dash 1.mp3");
        loadSFX("hero_shade_dash_2","audio/sfx/player/Hero Shade Dash 2.mp3");
        loadSFX("hero_wall_jump",   "audio/sfx/player/Hero Wall Jump.mp3");
        loadSFX("hero_wall_slide",  "audio/sfx/player/Hero Wall Slide.mp3");


        loadSFX("hero_slash",       "audio/sfx/player/Hero Slash.mp3");
        loadSFX("hero_slash_alt",   "audio/sfx/player/Hero SlashAlt.mp3");
        loadSFX("hero_down_slash",  "audio/sfx/player/Hero Down Slash.mp3");


        loadSFX("sword_hit_wall_1", "audio/sfx/player/sword hit window 1.mp3");
        loadSFX("sword_hit_wall_2", "audio/sfx/player/sword hit window 2.mp3");
        loadSFX("sword_hit_wall_3", "audio/sfx/player/sword hit window 3.mp3");
        loadSFX("sword_hit_wall_4", "audio/sfx/player/sword hit window 4.mp3");


        loadSFX("hero_fireball",    "audio/sfx/player/Hero Fireball.mp3");
        loadSFX("hero_scream",      "audio/sfx/player/Hero Scream Spell.mp3");
        loadSFX("hero_heal",        "audio/sfx/player/Focus Health Heal.mp3");


        loadSFX("hero_damage_1",    "audio/sfx/player/Hero Damage Less Harsh.mp3");
        loadSFX("hero_damage_2",    "audio/sfx/player/Hero Damage.mp3");
        loadSFX("hero_death_main",  "audio/sfx/player/Hero Death V2.mp3");
        loadSFX("hero_death_detail","audio/sfx/player/Hero Death Extra Details.mp3");


        loadSFX("soul_1",    "audio/sfx/player/Soul Pickup 1.mp3");
        loadSFX("soul_2",    "audio/sfx/player/Soul Pickup 2.mp3");
        loadSFX("soul_3",       "audio/sfx/player/Soul Pickup 3.mp3");
        loadSFX("soul_4",       "audio/sfx/player/Soul Pickup 4.mp3");


        loadSFX("zote_grunt_1",     "audio/sfx/zote/Zote 01.mp3");
        loadSFX("zote_grunt_2",     "audio/sfx/zote/Zote 02.mp3");
        loadSFX("zote_grunt_3",     "audio/sfx/zote/Zote 03.mp3");
        loadSFX("zote_grunt_4",     "audio/sfx/zote/Zote 04.mp3");
        loadSFX("zote_grunt_5",     "audio/sfx/zote/Zote 05.mp3");
        loadSFX("zote_roar",        "audio/sfx/zote/Zote Battle Roar.mp3");
        loadSFX("zote_run_loop",    "audio/sfx/zote/Zote Runloop 02.mp3");
        loadSFX("zote_fall_air",    "audio/sfx/zote/Zote Battle Fall 01.mp3");
        loadSFX("zote_land_floor",  "audio/sfx/zote/Zote Land.mp3");
        loadSFX("zote_get_up",      "audio/sfx/zote/Zote Get Up.mp3");
        loadSFX("zote_impact_tonk", "audio/sfx/zote/Zote Tonk.mp3");

        loadSFX("wall_break_hit_1", "audio/sfx/area/Breakable Wall Hit 1.mp3");
        loadSFX("wall_break_hit_2", "audio/sfx/area/Breakable Wall Hit 2.mp3");
        loadSFX("wall_break_death", "audio/sfx/area/Breakable Wall Death.mp3");

        loadSFX("charm_pickup",     "audio/sfx/area/Dream Orb Pickup.mp3");
        loadSFX("charm_pickup_2",   "audio/sfx/area/Dream Enter Pt 2.mp3");


        loadSFX("stalactite_break",  "audio/sfx/area/Stalactite Break.mp3");
        loadSFX("stalactite_impact", "audio/sfx/area/Stalactite Impact.mp3");
        loadSFX("stalactite_death",  "audio/sfx/area/Stalactite Death.mp3");


        loadSFX("enemy_hit", "audio/sfx/enemies/Enemy Damage.mp3");
        loadSFX("enemy_death", "audio/sfx/enemies/Enemy Death Sword.mp3");
        loadSFX("enemy_ground_step", "audio/sfx/player/Hero Walk Footsteps Stone.mp3");
        loadSFX("crystal_break_1", "audio/sfx/enemies/Crystal Break 1.mp3");
        loadSFX("crystal_break_2", "audio/sfx/enemies/Crystal Break 2.mp3");
        loadSFX("mosquito_attack", "audio/sfx/enemies/crystal hunter/Crystal Flyer Shoot.mp3");
        loadSFX("crystal_laser_prepare", "audio/sfx/enemies/Mines Pink Laser Prepare.mp3");
        loadSFX("crystal_laser_loop", "audio/sfx/enemies/Mines Pink Laser Loop.mp3");
        loadSFX("cave_hopper_windup", "audio/sfx/enemies/Cave Hopper Windup.wav");
        loadSFX("ceiling_skitterer_windup", "audio/sfx/enemies/Ceiling Skitterer Windup.wav");
        loadSFX("winged_lancer_windup", LANCER_SFX + "ruin_flying_sentry_prepare.wav");
        loadSFX("winged_lancer_startle", LANCER_SFX + "Ruins_Flying_Sentry_startle_01.wav");
        loadSFX("winged_lancer_death_1", LANCER_SFX + "Ruins_Flying_Sentry_death_01.wav");
        loadSFX("winged_lancer_death_2", LANCER_SFX + "Ruins_Flying_Sentry_death_02.wav");
        for (int take = 1; take <= 4; take++) {
            loadSFX("winged_lancer_voice_" + take, LANCER_SFX + "Ruins_Flying_Sentry_attack_0" + take + ".wav");
        }
        for (int take = 1; take <= 3; take++) {
            loadSFX("winged_lancer_swing_" + take, LANCER_SFX + "ruin_sentry_sword_" + take + ".wav");
        }


        loadSFX("fk_attack_1", "audio/sfx/false knight/False Knight Attack New 01.mp3");
        loadSFX("fk_attack_2", "audio/sfx/false knight/False Knight Attack New 02.mp3");
        loadSFX("fk_attack_3", "audio/sfx/false knight/False Knight Attack New 03.mp3");
        loadSFX("fk_attack_4", "audio/sfx/false knight/False Knight Attack New 04.mp3");
        loadSFX("fk_attack_5", "audio/sfx/false knight/False Knight Attack New 05.mp3");
        loadSFX("fk_ceiling_break",     "audio/sfx/false knight/False Knight Ceiling Break.mp3");
        loadSFX("fk_damage_armour",     "audio/sfx/false knight/False Knight Damage Armour.mp3");
        loadSFX("fk_damage_armour_final","audio/sfx/false knight/False Knight Damage Armour Final.mp3");
        loadSFX("fk_head_damage_2",     "audio/sfx/false knight/False Knight Head Damage 2.mp3");
        loadSFX("fk_jump",              "audio/sfx/false knight/False Knight Jump.mp3");
        loadSFX("fk_land_first",        "audio/sfx/false knight/False Knight Land 1st Time.mp3");
        loadSFX("fk_land",              "audio/sfx/false knight/False Knight Land.mp3");
        loadSFX("fk_roll",              "audio/sfx/false knight/False Knight Roll.mp3");
        loadSFX("fk_strike_ground",     "audio/sfx/false knight/False Knight Strike Ground.mp3");
        loadSFX("fk_swing",             "audio/sfx/false knight/False Knight Swing.mp3");
        loadSFX("fk_death",             "audio/sfx/false knight/Fknight Death.mp3");
        loadSFX("fk_hit_1",             "audio/sfx/false knight/Fknight Hit 01.mp3");
        loadSFX("fk_hit_2",             "audio/sfx/false knight/Fknight Hit 02.mp3");
        loadSFX("fk_rage",              "audio/sfx/false knight/Fknight Rage.mp3");

        loadSFX("warden_battle_cry", "audio/sfx/drifting warden/Galien_battle_cry.wav");
        loadSFX("warden_attack_1",   "audio/sfx/drifting warden/Galien_attack_01.wav");
        loadSFX("warden_attack_2",   "audio/sfx/drifting warden/Galien_attack_02.wav");
        loadSFX("warden_attack_3",   "audio/sfx/drifting warden/Galien_attack_03.wav");
        loadSFX("warden_attack_4",   "audio/sfx/drifting warden/Galien_attack_04.wav");
        loadSFX("warden_death",      "audio/sfx/drifting warden/Galien_death.wav");
        loadSFX("warden_gather",     "audio/sfx/drifting warden/warden_gather.wav");
        loadSFX("warden_shatter",    "audio/sfx/drifting warden/warden_shatter.wav");
        loadSFX("quote_card_hit",    "audio/sfx/ui/quote_card_hit.wav");


        loadSFX("puzzle_challenge_start",              "audio/sfx/area/Button.mp3");
        loadSFX("puzzle_challenge_solved",              "audio/sfx/area/Success.mp3");

    }

    private static void subscribeToAreaEvents() {

        EventBus.subscribe(EventBus.Event.ENTER_MENU, e -> fadeToMusic("menu"));
        EventBus.subscribe(EventBus.Event.ENTER_CROSSROADS, e -> {
            if ("CROSSROADS_04".equals(e)) fadeToMusic("secret room");
            else playCrossroads();
        });
        EventBus.subscribe(EventBus.Event.ENTER_CRYSTAL_PEAK, e -> fadeToMusic("crystal peak"));
        EventBus.subscribe(EventBus.Event.ENTER_BOSS, e -> fadeToMusic("warden".equals(e) ? "warden" : "false knight"));
        EventBus.subscribe(EventBus.Event.ENTER_END, e -> fadeToMusic("end screen"));

    }

    private static void subscribeToPlayerEvents() {
        EventBus.subscribe(EventBus.Event.MENU_NAVIGATE, e -> playSFX("ui_hover"));
        EventBus.subscribe(EventBus.Event.MENU_SELECT,   e -> playSFX("ui_select"));

        EventBus.subscribe(EventBus.Event.PLAYER_WALK, e -> playChannelSFX("footsteps", 0.9f, 1.1f, 0.45f, "hero_walk"));
        EventBus.subscribe(EventBus.Event.PLAYER_RUN, e -> loopChannelSFX("footsteps", 0.45f, "hero_run"));
        EventBus.subscribe(EventBus.Event.PLAYER_STOP_WALK, e -> stopChannel("footsteps"));
        EventBus.subscribe(EventBus.Event.PLAYER_JUMP,        e -> playSFX("hero_jump"));
        EventBus.subscribe(EventBus.Event.PLAYER_DOUBLE_JUMP, e -> playSFX("hero_wings"));
        EventBus.subscribe(EventBus.Event.PLAYER_LAND_SOFT,   e -> playSFX("hero_land_soft"));
        EventBus.subscribe(EventBus.Event.PLAYER_LAND_HARD,   e -> playSFX("hero_land_hard"));
        EventBus.subscribe(EventBus.Event.PLAYER_WALL_JUMP,   e -> playSFX("hero_wall_jump"));

        EventBus.subscribe(EventBus.Event.PLAYER_WALL_SLIDE,  e -> playChannelSFX("wall_slide", 0.95f, 1.05f, 0.5f, "hero_wall_slide"));

        EventBus.subscribe(EventBus.Event.PLAYER_DASH,         e -> playSFX("hero_dash"));
        EventBus.subscribe(EventBus.Event.PLAYER_SHADOW_DASH,  e -> playRandomSFX("hero_shade_dash_1", "hero_shade_dash_2"));

        EventBus.subscribe(EventBus.Event.PLAYER_ATTACK,       e -> playPitchedSFX(0.9f, 1.1f, "hero_slash"));
        EventBus.subscribe(EventBus.Event.PLAYER_ATTACK_ALT,   e -> playPitchedSFX(0.9f, 1.1f, "hero_slash_alt"));
        EventBus.subscribe(EventBus.Event.PLAYER_DOWN_SLASH,   e -> playPitchedSFX(0.9f, 1.1f, "hero_down_slash"));
        EventBus.subscribe(EventBus.Event.PLAYER_UP_SLASH,     e -> playPitchedSFX(1.0f, 1.2f, "hero_down_slash"));

        EventBus.subscribe(EventBus.Event.PLAYER_HIT_WALL,     e -> playRandomSFX("sword_hit_wall_1", "sword_hit_wall_2", "sword_hit_wall_3", "sword_hit_wall_4"));


        EventBus.subscribe(EventBus.Event.PLAYER_FIREBALL,     e -> playSFX("hero_fireball"));
        EventBus.subscribe(EventBus.Event.PLAYER_SCREAM_SPELL, e -> playSFX("hero_scream"));
        EventBus.subscribe(EventBus.Event.PLAYER_HEAL,         e -> playSFX("hero_heal"));


        EventBus.subscribe(EventBus.Event.PLAYER_DAMAGED,      e -> playRandomSFX("hero_damage_1", "hero_damage_2"));
        EventBus.subscribe(EventBus.Event.PLAYER_DEATH,        e -> playLayeredSFX("hero_death_main", "hero_death_detail"));

        EventBus.subscribe(EventBus.Event.ENEMY_HIT, e -> playSFX("enemy_hit"));
        EventBus.subscribe(EventBus.Event.ENEMY_KILLED, e -> playEnemyDeath(e));
        EventBus.subscribe(EventBus.Event.ENEMY_MOSQUITO_ATTACK,
            e -> playPitchedSFX(0.96f, 1.04f, 0.5f, "mosquito_attack"));
        EventBus.subscribe(EventBus.Event.ENEMY_GROUND_STEP, AudioManager::playEnemyGroundStep);
        EventBus.subscribe(EventBus.Event.ENEMY_CRYSTAL_LASER_CHARGE,
            e -> playSFX("crystal_laser_prepare", 0.85f));
        EventBus.subscribe(EventBus.Event.ENEMY_CRYSTAL_LASER_START,
            e -> playChannelSFX("crystal_laser", 0.98f, 1.02f, 0.75f, "crystal_laser_loop"));
        EventBus.subscribe(EventBus.Event.ENEMY_CRYSTAL_LASER_STOP,
            e -> stopChannel("crystal_laser"));
        EventBus.subscribe(EventBus.Event.CAVE_HOPPER_WINDUP, e -> playSFX("cave_hopper_windup", 0.75f));
        EventBus.subscribe(EventBus.Event.CEILING_SKITTERER_WINDUP,
            e -> playPitchedSFX(0.96f, 1.06f, 0.55f, "ceiling_skitterer_windup"));
        EventBus.subscribe(EventBus.Event.WINGED_LANCER_WINDUP, e -> {
            float pitch = Boolean.TRUE.equals(e) ? 0.91f : 1.04f;
            playPitchedSFX(pitch - 0.035f, pitch + 0.035f, 0.72f, "winged_lancer_windup");
        });
        EventBus.subscribe(EventBus.Event.WINGED_LANCER_OPENING_WINDUP, e -> {
            lancerChargesUntilLongCall = 6;
            playSFX("winged_lancer_startle");
        });
        EventBus.subscribe(EventBus.Event.WINGED_LANCER_CHARGE, e -> playLancerCharge(Boolean.TRUE.equals(e)));
        EventBus.subscribe(EventBus.Event.WINGED_LANCER_OPENING_CHARGE,
            e -> playLancerSwing(Boolean.TRUE.equals(e)));
        EventBus.subscribe(EventBus.Event.PLAYER_SOUL_GAIN, e -> playRandomSFX("soul_1", "soul_2", "soul_3", "soul_4"));

        EventBus.subscribe(EventBus.Event.PUZZLE_CHALLENGE_START,e -> playSFX("puzzle_challenge_start"));

        EventBus.subscribe(EventBus.Event.PUZZLE_SOLVED,e -> playSFX("puzzle_challenge_solved"));


    }

    private static void playLancerCharge(boolean dive) {
        if (!sfxEnabled) return;
        if (--lancerChargesUntilLongCall == 0) {
            playPitchedSFX(0.98f, 1.02f, 0.72f, "winged_lancer_voice_1");
            lancerChargesUntilLongCall = MathUtils.random(6, 10);
        } else {
            lastLancerVoice = (lastLancerVoice + MathUtils.random(1, 2)) % 3;
            float voiceGain = MathUtils.random(0.50f, 0.63f);
            playPitchedSFX(0.96f, 1.04f, voiceGain, "winged_lancer_voice_" + (lastLancerVoice + 2));
        }
        playLancerSwing(dive);
    }

    private static void playLancerSwing(boolean dive) {
        if (!sfxEnabled) return;
        lastLancerSwing = (lastLancerSwing + MathUtils.random(1, 2)) % 3;
        float swingPitch = dive ? 0.94f : 1.04f;
        playPitchedSFX(swingPitch - 0.04f, swingPitch + 0.04f, 0.7f,
            "winged_lancer_swing_" + (lastLancerSwing + 1));
    }

    private static void playEnemyDeath(Object data) {
        String type = data == null ? "" : data.toString().toLowerCase();
        switch (type) {
            case "wingedlancer":
                playSFX(MathUtils.randomBoolean() ? "winged_lancer_death_1" : "winged_lancer_death_2", 0.75f);
                break;
            case "crystalcrawler":
            case "crystalguardian":
                playRandomSFX("crystal_break_1", "crystal_break_2");
                break;
            default:
                playSFX("enemy_death");
                break;
        }
    }

    private static void playEnemyGroundStep(Object data) {
        String type = data == null ? "" : data.toString().toLowerCase();
        if ("huskhornhead".equals(type)) {
            playChannelSFX("enemy_steps", 0.82f, 0.92f, 0.16f, "enemy_ground_step");
        } else if ("crystalguardian".equals(type) || "crystalcrawler".equals(type)) {
            playChannelSFX("enemy_steps", 1.05f, 1.16f, 0.12f, "enemy_ground_step");
        }
    }

    public static void stopEnemyChannels() {
        stopChannel("crystal_laser");
    }

    public static void subscribeToBossEvents() {
        if (bossEventsSubscribed) return;
        bossEventsSubscribed = true;
        EventBus.subscribe(EventBus.Event.FALSE_KNIGHT_ATTACK_WINDUP,
            e -> playRandomSFX("fk_attack_1", "fk_attack_2", "fk_attack_3", "fk_attack_4", "fk_attack_5"));
        EventBus.subscribe(EventBus.Event.FALSE_KNIGHT_CHARGE_SWING, e -> playSFX("fk_swing"));

        EventBus.subscribe(EventBus.Event.FALSE_KNIGHT_JUMP_TAKEOFF, e -> playSFX("fk_jump"));
        EventBus.subscribe(EventBus.Event.FALSE_KNIGHT_LAND_FIRST,   e -> playSFX("fk_land_first"));
        EventBus.subscribe(EventBus.Event.FALSE_KNIGHT_JUMP_LAND,    e -> playSFX("fk_land"));
        EventBus.subscribe(EventBus.Event.FALSE_KNIGHT_SLAM_IMPACT,  e -> playSFX("fk_strike_ground"));

        EventBus.subscribe(EventBus.Event.FALSE_KNIGHT_CEILING_BREAK, e -> playSFX("fk_ceiling_break"));

        EventBus.subscribe(EventBus.Event.FALSE_KNIGHT_HIT,
            e -> playRandomSFX("fk_damage_armour", "fk_hit_1", "fk_hit_2"));
        EventBus.subscribe(EventBus.Event.FALSE_KNIGHT_HIT_PHASE2,
            e -> playRandomSFX("fk_damage_armour_final", "fk_head_damage_2", "fk_hit_1", "fk_hit_2"));

        EventBus.subscribe(EventBus.Event.FALSE_KNIGHT_STUN_RECOVER, e -> playSFX("fk_roll"));
        EventBus.subscribe(EventBus.Event.FALSE_KNIGHT_RAGE,         e -> playSFX("fk_rage"));

        EventBus.subscribe(EventBus.Event.FALSE_KNIGHT_DEATH, e -> playSFX("fk_death"));

        EventBus.subscribe(EventBus.Event.WARDEN_BATTLE_CRY, e -> playSFX("warden_battle_cry"));
        EventBus.subscribe(EventBus.Event.WARDEN_ATTACK,
            e -> playRandomSFX("warden_attack_1", "warden_attack_2", "warden_attack_3", "warden_attack_4"));
        EventBus.subscribe(EventBus.Event.WARDEN_DEATH, e -> playSFX("warden_death"));
    }





    public static void playSFX(String name) {
        playSFXInternal(name, 1.0f, 1.0f, null);
    }

    public static void playSFX(String name, float volumeScale) {
        playSFXInternal(name, 1.0f, volumeScale, null);
    }

    public static void playPitchedSFX(float minPitch, float maxPitch, String name) {
        playSFXInternal(name, MathUtils.random(minPitch, maxPitch), 1.0f, null);
    }

    public static void playPitchedSFX(float minPitch, float maxPitch, float volumeScale, String name) {
        playSFXInternal(name, MathUtils.random(minPitch, maxPitch), volumeScale, null);
    }

    public static void playLayeredSFX(String... names) {
        if (!sfxEnabled || names == null) return;
        for (String name : names) {
            playSFXInternal(name, 1.0f, 1.0f, null);
        }
    }

    public static void playRandomSFX(String... names) {
        if (names.length == 0) return;
        String chosenName = names[MathUtils.random(names.length - 1)];
        playSFXInternal(chosenName, 1.0f, 1.0f, null);
    }

    public static void playChannelSFX(String channel, float minPitch, float maxPitch, float volumeScale, String name) {
        playSFXInternal(name, MathUtils.random(minPitch, maxPitch), volumeScale, channel);
    }

    private static void playSFXInternal(String name, float pitch, float volumeScale, String channel) {
        if (!sfxEnabled) return;
        Sound s = sounds.get(name);
        if (s == null) {
            Gdx.app.error("AudioManager", "SFX asset not found: " + name);
            return;
        }

        if (channel != null) {
            ChannelState prev = channels.get(channel);
            if (prev != null) {
                prev.sound.stop(prev.id);
            }
        }

        long id = s.play(masterVolume * volumeScale, pitch, 0f);

        if (channel != null) {
            ChannelState state = new ChannelState();
            state.sound = s;
            state.id = id;
            channels.put(channel, state);
        }
    }

    public static void loopChannelSFX(String channel, float volumeScale, String name) {
        if (!sfxEnabled) return;
        Sound s = sounds.get(name);
        if (s == null) return;
        ChannelState prev = channels.get(channel);
        if (prev != null) {
            if (prev.sound == s) return;
            prev.sound.stop(prev.id);
        }
        ChannelState st = new ChannelState();
        st.sound = s;
        st.id = s.loop(masterVolume * volumeScale, 1f, 0f);
        channels.put(channel, st);
    }

    public static void stopChannel(String channel) {
        ChannelState prev = channels.get(channel);
        if (prev != null) {
            prev.sound.stop(prev.id);
            channels.remove(channel);
        }
    }

    public static void playMusic(String name) {
        if (keyMatchesCurrent(name) && !isFading) return;


        if (fadingInMusic != null) fadingInMusic.stop();
        for (Music m : fadingOuts) m.stop();
        fadingOuts.clear();
        musicLevel.clear();
        outState.clear();
        if (isFading) clearFades();
        if (currentMusic != null) currentMusic.stop();

        currentMusic = musicMap.get(name);
        currentMusicKey = name;

        if (currentMusic != null && musicEnabled) {
            currentMusic.setVolume(masterVolume * musicVolume);
            currentMusic.play();
        } else if (currentMusic == null) {
            Gdx.app.error("AudioManager", "Music asset not found: " + name);
        }
    }

    public static void fadeToMusic(String name) {
        if (keyMatchesCurrent(name) && !isFading) return;
        if (pendingMusicKey.equals(name) && isFading) return;

        Music nextTrack = musicMap.get(name);
        if (nextTrack == null) {
            Gdx.app.error("AudioManager", "Music asset not found: " + name);
            return;
        }

        if (isFading && fadingInMusic != null && fadingInMusic != nextTrack && !fadingOuts.contains(fadingInMusic))
            fadingOuts.add(fadingInMusic);
        if (currentMusic != null && currentMusic != nextTrack && currentMusic.isPlaying() && !fadingOuts.contains(currentMusic))
            fadingOuts.add(currentMusic);
        Float quick = QUICK_ENTRY.get(name);
        fadeInDelay = quick != null ? 0f : FADE_IN_DELAY;
        fadeInTime  = quick != null ? quick : FADE_IN_TIME;
        float outSpeed = quick != null ? (OUT_DIP_TIME + OUT_TAIL_TIME) / quick : 1f;
        for (Music m : fadingOuts) {
            float[] st = outState.get(m);
            float speed = outSpeed;
            for (java.util.Map.Entry<String, Float> e : QUICK_EXIT.entrySet())
                if (musicMap.get(e.getKey()) == m) speed = Math.max(speed, (OUT_DIP_TIME + OUT_TAIL_TIME) / e.getValue());
            if (st == null) outState.put(m, new float[] { 0f, gain(level(m)), speed });
            else if (speed > st[2]) {
                float now = st[1] * outCurve(st[0]);
                st[0] = 0f; st[1] = now; st[2] = speed;
            }
        }
        if (fadingOuts.remove(nextTrack)) {
            float[] st = outState.remove(nextTrack);
            if (st != null) musicLevel.put(nextTrack, levelForGain(st[1] * outCurve(st[0])));
        }

        pendingMusicKey = name;
        isFading = true;
        fadeTimer = 0f;
        fadingInMusic = nextTrack;

        if (musicEnabled && !nextTrack.isPlaying()) {
            musicLevel.put(nextTrack, 0f);
            nextTrack.setVolume(0f);
            nextTrack.play();
        }
    }

    public static void update(float delta) {
        float maxVol = masterVolume * musicVolume;

        for (int i = fadingOuts.size() - 1; i >= 0; i--) {
            Music m = fadingOuts.get(i);
            float[] st = outState.get(m);
            if (st == null) { st = new float[] { 0f, gain(level(m)), 1f }; outState.put(m, st); }
            st[0] += delta * st[2];
            float g = st[1] * outCurve(st[0]);
            if (st[0] >= OUT_DIP_TIME + OUT_TAIL_TIME) {
                m.stop();
                fadingOuts.remove(i);
                musicLevel.remove(m);
                outState.remove(m);
            } else {
                m.setVolume(maxVol * g);
            }
        }

        if (!isFading) return;
        fadeTimer += delta;
        if (fadingInMusic != null && musicEnabled) {
            if (fadeTimer < fadeInDelay && !fadingOuts.isEmpty()) return;
            float v = Math.min(1f, level(fadingInMusic) + delta / fadeInTime);
            musicLevel.put(fadingInMusic, v);
            fadingInMusic.setVolume(maxVol * gain(v));
            if (v < 1f) return;
        }
        currentMusic = fadingInMusic;
        currentMusicKey = pendingMusicKey;
        clearFades();
    }

    private static float gain(float level) {
        float s = level * level * (3f - 2f * level);
        return s * s;
    }

    private static float outCurve(float t) {
        if (t < OUT_DIP_TIME) {
            float k = t / OUT_DIP_TIME;
            k = k * k * (3f - 2f * k);
            return MathUtils.lerp(1f, OUT_DIP_LEVEL, k);
        }
        float k = Math.min(1f, (t - OUT_DIP_TIME) / OUT_TAIL_TIME);
        k = k * k * (3f - 2f * k);
        return MathUtils.lerp(OUT_DIP_LEVEL, 0f, k);
    }

    private static float levelForGain(float g) {
        float lo = 0f, hi = 1f;
        for (int i = 0; i < 20; i++) {
            float mid = (lo + hi) / 2f;
            if (gain(mid) < g) lo = mid; else hi = mid;
        }
        return (lo + hi) / 2f;
    }

    private static float level(Music m) {
        Float v = musicLevel.get(m);
        return v == null ? 1f : v;
    }

    private static void clearFades() {
        fadingInMusic = null;
        pendingMusicKey = "";
        isFading = false;
        fadeTimer = 0f;
    }

    public static void stopMusic() {
        if (currentMusic != null) currentMusic.stop();
        if (fadingInMusic != null) fadingInMusic.stop();
        for (Music m : fadingOuts) m.stop();
        fadingOuts.clear();
        musicLevel.clear();
        outState.clear();

        currentMusicKey = "";
        clearFades();
    }


    private static final String[] CROSSROADS_TRACKS = { "forgotten crossroads", "forgotten crossroads 2" };

    private static void playCrossroads() {
        for (String k : CROSSROADS_TRACKS) {
            if (isFading ? k.equals(pendingMusicKey) : k.equals(currentMusicKey)) return;
        }
        fadeToMusic(CROSSROADS_TRACKS[MathUtils.random(CROSSROADS_TRACKS.length - 1)]);
    }

    private static void onCrossroadsTrackEnded(String key) {
        if (!key.equals(currentMusicKey) || isFading) return;
        String next = key;
        if (MathUtils.random() < 0.65f) next = key.equals(CROSSROADS_TRACKS[0]) ? CROSSROADS_TRACKS[1] : CROSSROADS_TRACKS[0];
        currentMusicKey = "";
        currentMusic = null;
        fadeToMusic(next);
    }

    private static boolean keyMatchesCurrent(String incomingKey) {
        return incomingKey != null && incomingKey.equals(currentMusicKey);
    }

    public static void loadSFX(String name, String path) {
        try {
            if (Gdx.files.internal(path).exists()) {
                sounds.put(name, Gdx.audio.newSound(Gdx.files.internal(path)));
            } else {
                Gdx.app.error("AudioManager", "Missing file on disk: " + path);
            }
        } catch (Exception e) {
            Gdx.app.error("AudioManager", "Exception loading SFX: " + path);
        }
    }

    public static void loadMusic(String name, String path) {
        try {
            if (Gdx.files.internal(path).exists()) {
                Music m = Gdx.audio.newMusic(Gdx.files.internal(path));
                m.setLooping(true);

                m.setVolume(masterVolume * musicVolume);
                musicMap.put(name, m);
            } else {
                Gdx.app.error("AudioManager", "Missing file on disk: " + path);
            }
        } catch (Exception e) {
            Gdx.app.error("AudioManager", "Exception loading music: " + path);
        }
    }

    public static void setMasterVolume(float v) {
        masterVolume = Math.max(0f, Math.min(1f, v));
        updateActiveVolumes();
        save();
    }

    public static void setMusicVolume(float v) {
        musicVolume = Math.max(0f, Math.min(1f, v));
        updateActiveVolumes();
    }

    private static void updateActiveVolumes() {

        if (!isFading && currentMusic != null) {
            currentMusic.setVolume(masterVolume * musicVolume);
        }

    }

    public static void setMusicEnabled(boolean enabled) {
        musicEnabled = enabled;
        if (currentMusic != null) {
            if (enabled) currentMusic.play();
            else         currentMusic.pause();
        }


        if (!enabled && isFading) {
            if (fadingInMusic != null) fadingInMusic.pause();
            for (Music m : fadingOuts) m.stop();
            fadingOuts.clear();
            outState.clear();
        }
        save();
    }

    public static void setSFXEnabled(boolean enabled) {
        sfxEnabled = enabled;
        if (!enabled) stopEnemyChannels();
        save();
    }

    public static void resetDefaults() {
        setMasterVolume(0.75f);
        setMusicEnabled(true);
        setSFXEnabled(true);
    }

    public static float   getMasterVolume()  { return masterVolume;  }
    public static boolean isMusicEnabled()   { return musicEnabled;  }
    public static boolean isSFXEnabled()     { return sfxEnabled;    }

    private static void save() {
        if (prefs == null) return;
        prefs.putFloat("masterVolume", masterVolume);
        prefs.putBoolean("musicEnabled", musicEnabled);
        prefs.putBoolean("sfxEnabled", sfxEnabled);
        prefs.flush();
    }

    public static void dispose() {
        stopEnemyChannels();
        sounds.values().forEach(Sound::dispose);
        musicMap.values().forEach(Music::dispose);
        sounds.clear();
        musicMap.clear();
        channels.clear();
        currentMusic = null;
        currentMusicKey = "";
        clearFades();
        bossEventsSubscribed = false;
    }
}
