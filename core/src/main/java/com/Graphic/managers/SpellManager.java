package com.Graphic.managers;

import com.Graphic.models.SolidBlock;
import com.Graphic.managers.CharmManager;
import com.Graphic.models.spells.Damageable;
import com.Graphic.models.spells.Fireball;
import com.Graphic.models.spells.Scream;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Polygon;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;


public class SpellManager {

    private final TextureAtlas ballAtlas;
    private final TextureAtlas screamAtlas;

    private final Array<Fireball> fireballs = new Array<>();
    private final Array<Scream> screams = new Array<>();

    public interface ImpactListener {
        void fireballHit(float x, float y, boolean towardRight, boolean voidHeart);
        void fireballWall(float x, float y, boolean towardRight, boolean voidHeart);
        void screamHit(float x, float y, boolean voidHeart);
    }
    private ImpactListener impactListener;
    public void setImpactListener(ImpactListener l) { impactListener = l; }

    public SpellManager() {
        ballAtlas   = new TextureAtlas(Gdx.files.internal("sprites/spells/Ball.atlas"));
        screamAtlas = new TextureAtlas(Gdx.files.internal("sprites/spells/Scream.atlas"));
    }

    public void spawnFireball(float x, float y, boolean facingRight, boolean voidHeartActive) {
        fireballs.add(new Fireball(ballAtlas, x, y, facingRight, voidHeartActive));
    }

    public void spawnScream(float x, float y, boolean voidHeartActive) {
        screams.add(new Scream(screamAtlas, x, y, voidHeartActive));
    }


    public void update(float delta, Array<SolidBlock> solidBlocks, Array<? extends Damageable> targets) {
        updateFireballs(delta, solidBlocks, targets);
        updateScreams(delta, targets);
    }

    private void updateFireballs(float delta, Array<SolidBlock> solidBlocks, Array<? extends Damageable> targets) {
        for (int i = fireballs.size - 1; i >= 0; i--) {
            Fireball fb = fireballs.get(i);
            fb.update(delta);

            if (fb.getPhase() == Fireball.Phase.TRAVELING) {
                boolean blocked = false;
                if (solidBlocks != null) {
                    for (SolidBlock b : solidBlocks) {
                        if (b.isDeadly) continue;
                        if (fb.getHitbox().overlaps(b.bounds)) {
                            blocked = true;
                            break;
                        }
                    }
                }

                if (blocked) {
                    fb.hitWall();
                    if (impactListener != null) {
                        Rectangle h = fb.getHitbox();
                        impactListener.fireballWall(fb.isFacingRight() ? h.x + h.width : h.x,
                            h.y + h.height / 2f, fb.isFacingRight(), fb.isVoidHeartActive());
                    }
                } else if (targets != null) {
                    for (Damageable target : targets) {
                        if (fb.hasHit(target)) continue;
                        Rectangle tb = target.getBounds();
                        if (tb != null && fb.getHitbox().overlaps(tb)) {
                            boolean fromRight = isFromRight(fb.getHitbox().x + fb.getHitbox().width / 2f, target);
                            target.takeDamage(fb.getDamage() * CharmManager.damageMultiplier(), fromRight);
                            fb.registerHit(target);
                            if (impactListener != null) {
                                float hx = MathUtils.clamp(fb.getHitbox().x + fb.getHitbox().width / 2f, tb.x, tb.x + tb.width);
                                float hy = MathUtils.clamp(fb.getHitbox().y + fb.getHitbox().height / 2f, tb.y, tb.y + tb.height);
                                impactListener.fireballHit(hx, hy, fb.isFacingRight(), fb.isVoidHeartActive());
                            }
                        }
                    }
                }
            }

            if (fb.isFinished()) fireballs.removeIndex(i);
        }
    }

    private void updateScreams(float delta, Array<? extends Damageable> targets) {
        for (int i = screams.size - 1; i >= 0; i--) {
            Scream sc = screams.get(i);
            sc.update(delta);

            if (sc.isHitboxActive() && targets != null) {
                for (Damageable target : targets) {
                    if (sc.hasHit(target)) continue;
                    Rectangle tb = target.getBounds();
                    if (tb != null && overlaps(sc.getHitboxPolygon(), tb)) {
                        boolean fromRight = isFromRight(sc.getPosition().x, target);
                        target.takeDamage(sc.getDamage() * CharmManager.damageMultiplier(), fromRight);
                        sc.registerHit(target);
                        if (impactListener != null)
                            impactListener.screamHit(tb.x + tb.width / 2f, tb.y + tb.height / 2f, sc.isVoidHeartActive());
                    }
                }
            }

            if (sc.isFinished()) screams.removeIndex(i);
        }
    }

    private static boolean isFromRight(float sourceX, Damageable target) {
        float targetCenterX = target.getBounds().x + target.getBounds().width / 2f;
        return sourceX > targetCenterX;
    }

    private static boolean overlaps(Polygon triangle, Rectangle rect) {
        if (!triangle.getBoundingRectangle().overlaps(rect)) return false;

        Polygon rectPoly = new Polygon(new float[] {
            rect.x, rect.y,
            rect.x + rect.width, rect.y,
            rect.x + rect.width, rect.y + rect.height,
            rect.x, rect.y + rect.height
        });
        return Intersector.overlapConvexPolygons(triangle, rectPoly);
    }

    public void render(SpriteBatch batch) {
        for (Fireball fb : fireballs) fb.render(batch);
        for (Scream sc : screams) sc.render(batch);
    }

    public Array<Fireball> getFireballs() { return fireballs; }
    public Array<Scream> getScreams() { return screams; }

    public void dispose() {
        ballAtlas.dispose();
        screamAtlas.dispose();
    }
}
