package com.Graphic.managers;

import com.Graphic.models.AmbientParticle;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Array;

public class AmbientParticleSystem {
    private final Array<AmbientParticle> particles;
    private final TextureRegion particleTexture;
    private final int maxParticles;

    private float minScale;
    private float maxScale;
    private Array<com.Graphic.models.SolidBlock> solids;

    public void setSolids(Array<com.Graphic.models.SolidBlock> solids) { this.solids = solids; }

    private java.util.function.BiPredicate<Float, Float> occluder;
    public void setOccluder(java.util.function.BiPredicate<Float, Float> occluder) { this.occluder = occluder; }

    private boolean insideSolid(float x, float y) {
        if (solids == null) return false;
        for (int i = 0; i < solids.size; i++) {
            com.Graphic.models.SolidBlock b = solids.get(i);
            if (b != null && b.bounds != null && b.bounds.contains(x, y)) return true;
        }
        return false;
    }

    public AmbientParticleSystem(TextureRegion texture, int maxParticles, float minScale, float maxScale) {
        this.particleTexture = texture;
        this.maxParticles = maxParticles;
        this.minScale = minScale;
        this.maxScale = maxScale;
        this.particles = new Array<>(false, maxParticles);
    }


    public void populateRegion(float mapWidth, float mapHeight) {
        particles.clear();
        for (int i = 0; i < maxParticles; i++) {
            AmbientParticle p = new AmbientParticle();
            p.init(0, mapWidth, 0, mapHeight, minScale, maxScale);

            float artificialAge = com.badlogic.gdx.math.MathUtils.random(0f, 2f);
            p.update(artificialAge);
            if (!p.isDead()) {
                particles.add(p);
            }
        }
    }

    public void update(float delta, float mapWidth, float mapHeight) {

        for (int i = particles.size - 1; i >= 0; i--) {
            AmbientParticle p = particles.get(i);
            p.update(delta);
            if (p.isDead()) {
                particles.removeIndex(i);
            }
        }


        while (particles.size < maxParticles) {
            AmbientParticle p = new AmbientParticle();
            p.init(0, mapWidth, 0, mapHeight, minScale, maxScale);
            particles.add(p);
        }
    }

    public void draw(SpriteBatch batch) {
        for (int i = 0; i < particles.size; i++) {
            AmbientParticle p = particles.get(i);
            if (insideSolid(p.getX(), p.getY())) continue;
            if (occluder != null && occluder.test(p.getX(), p.getY())) continue;
            p.draw(batch, particleTexture);
        }

        batch.setColor(1f, 1f, 1f, 1f);
    }
}
