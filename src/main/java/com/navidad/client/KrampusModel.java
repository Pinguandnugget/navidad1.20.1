package com.navidad.client;

import com.navidad.Krampus;
import net.minecraft.util.Mth;

/** Modelo de Krampus: elige la animacion segun lo que este haciendo en el servidor. */
public class KrampusModel extends ElfModel<Krampus> {
    private float walk, walkTime, flinch;

    public KrampusModel() {
        super("krampus");
    }

    /** Quieto, para dibujarlo sin una entidad (presentacion del elfo). */
    void idle(float seconds) {
        base = anims.get("idle");
        baseTime = seconds;
        overlay = null;
        walk = 0;
        flinch = -1;
        headX = 0;
        headY = 0;
    }

    @Override
    public void setupAnim(Krampus e, float swing, float amount, float age, float yaw, float pitch) {
        float partial = age - e.tickCount;
        overlay = null;
        walk = 0;
        flinch = -1;
        headX = 0;
        headY = 0;
        if (e.deathTime > 0) {
            base = anims.get("death");
            baseTime = (e.deathTime + partial) / 20F;
            return;
        }
        if (e.action() == Krampus.INTRO) {
            // quieto hasta el susto; despues ruge con los brazos abiertos
            float since = e.actionAge() + partial - Krampus.SCARE_AT;
            base = anims.get(since < 0 ? "idle" : "summon");
            baseTime = since < 0 ? age / 20F : since / 20F;
            return;
        }
        String name = switch (e.action()) {
            case Krampus.CHARGE -> "charge_staff";
            case Krampus.GRAB -> "grab_eat";
            case Krampus.BITE -> "hold_mouth";
            case Krampus.DASH -> "dash";
            case Krampus.SUMMON -> "summon";
            case Krampus.CLAW -> "attack_claw";
            case Krampus.STAFF -> "attack_staff";
            default -> null;
        };
        if (name != null) {
            base = anims.get(name);
            baseTime = Math.max(0, e.actionAge() + partial) / 20F;
            return;
        }
        base = anims.get("idle");
        baseTime = age / 20F;
        walk = Mth.clamp(amount * 2.5F, 0, 1);
        walkTime = swing / 16F;
        if (e.hurtTime > 0) flinch = (10 - e.hurtTime + partial) / 20F;
        headX = -Mth.clamp(pitch, -20, 20);
        headY = -Mth.clamp(yaw, -35, 35);
    }

    @Override
    protected float[] pose(String bone, String channel) {
        float[] v = super.pose(bone, channel);
        // mezcla suave entre estar quieto y caminar
        if (walk > 0) {
            float[] w = sample(anims.get("walk"), walkTime, bone, channel);
            if (w != null) {
                boolean angle = channel.equals("rotation");
                for (int i = 0; i < 3; i++) {
                    float d = w[i] - v[i];
                    v[i] += walk * (angle ? Mth.wrapDegrees(d) : d);
                }
            }
        }
        // al recibir un golpe solo se sacuden el torso y la cabeza
        if (flinch >= 0 && channel.equals("rotation")
                && (bone.equals("body") || bone.equals("head") || bone.equals("jaw"))) {
            float[] now = sample(anims.get("hurt"), flinch, bone, channel);
            float[] start = sample(anims.get("hurt"), 0, bone, channel);
            if (now != null && start != null) {
                for (int i = 0; i < 3; i++) v[i] += now[i] - start[i];
            }
        }
        return v;
    }

    @Override
    protected boolean glows(String bone) {
        return bone.startsWith("fx_") && !bone.startsWith("fx_smoke");
    }
}
