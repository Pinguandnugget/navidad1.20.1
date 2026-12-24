package com.navidad.client;

import java.util.Random;

/**
 * La escena 3D del regalo de avisos. No usa clases de Minecraft: solo genera caras (quads) con
 * posicion, textura y color, y NoticeHud las dibuja.
 *
 * Coordenadas: (0,0) = centro de la pantalla, x a la derecha, y hacia abajo, z hacia el jugador.
 */
final class NoticeScene {
    // tiempos en ticks (20 = 1 s). OPEN cae en el golpe final del redoble.
    static final int ARRIVE = 30, OPEN = 85, PAPER_UP = 108, TREMBLE = 138, BOOM = 167, END = 205;

    /** NORMAL y ADD se pintan encima de lo anterior; SOLID y SHINE respetan la profundidad. */
    enum Mode { NORMAL, ADD, SOLID, SHINE }

    interface Sink {
        /** 4 esquinas: xyz (12), uv (8), rgba (16). */
        void quad(String texture, Mode mode, float[] xyz, float[] uv, float[] rgba);
    }

    private static final float FOCAL = 330;
    private static final float[] LIGHT = normalize(-0.45F, -0.72F, 0.53F);
    private static final float[] HALF = normalize(LIGHT[0], LIGHT[1], LIGHT[2] + 1);
    private static final float[] FULL_UV = {0, 0, 1, 0, 1, 1, 0, 1};

    private final Sink sink;
    private float centerX, centerY; // punto de fuga

    NoticeScene(Sink sink) {
        this.sink = sink;
    }

    // ------------------------------------------------------------------ escena
    void draw(float t, int paperColor, float halfWidth) {
        float run = clamp(t / ARRIVE);
        float x = (halfWidth + 70) * (float) Math.pow(1 - run, 1.5);
        float hop = t < ARRIVE ? Math.abs(sin(t * 0.52F)) * 15 * (1 - run * 0.6F) : 0;
        float opened = ease((t - OPEN) / (PAPER_UP - OPEN));
        float ground = 34 + 40 * opened;
        float gone = 1 - clamp((t - BOOM - 10) / 22F);
        float appear = clamp(t / 20F) * gone;
        centerX = x;
        centerY = ground - 30;

        // --- brillo de fondo ---
        int glow = t < OPEN ? 0xFFC23C : paperColor;
        float flash = t >= OPEN ? Math.max(0, 1 - (t - OPEN) / 12F) : 0;
        float glowY = ground - 36 - 46 * opened - hop;
        sprite("brillo", Mode.ADD, x, glowY, 220 + 14 * sin(t * 0.3F) + 120 * flash, 0, glow, 0.7F * appear);
        sprite("rayos", Mode.ADD, x, glowY, 240 + 80 * opened, t * 1.3F, glow, 0.5F * appear);
        sprite("rayos", Mode.ADD, x, glowY, 190, -t * 0.9F, 0xFFF3C0, 0.28F * appear);
        if (flash > 0) sprite("brillo", Mode.ADD, 0, glowY, 320, 0, 0xFFFFFF, flash);

        // --- sombra en el suelo ---
        float shadow = 1 - hop / 30F;
        flat("brillo", Mode.NORMAL, x + 4, ground + 17, 116 * shadow, 36 * shadow, 0x000000, 0.75F * shadow * gone * clamp(t / 6F));

        // --- polvo de nieve al correr ---
        if (t < ARRIVE + 8) {
            for (int i = 0; i < 9; i++) {
                float life = (t * 0.11F + i / 9F) % 1F;
                float a = (1 - life) * clamp((ARRIVE + 8 - t) / 10F);
                sprite("brillo", Mode.NORMAL, x + 30 + life * 66, ground + 6 - life * (6 + i % 4 * 6), 8 + life * 16, 0, 0xEAF6FF, a);
            }
        }

        gift(t, x, ground - hop, hop, gone);
        if (t >= OPEN && t < BOOM) paper(t, paperColor, ground);

        // --- destellos alrededor ---
        for (int i = 0; i < 14; i++) {
            float life = (t * 0.035F + i * 0.37F) % 1F;
            float angle = i * 2.4F + t * 0.01F;
            float radius = 58 + (i % 4) * 14;
            float a = sin(life * (float) Math.PI);
            sprite("destello", Mode.ADD, x + cos(angle) * radius, glowY + sin(angle) * radius * 0.8F,
                    6 + 10 * a, t * 2, 0xFFF6D0, a * appear);
        }
        if (t >= OPEN && t < OPEN + 24) burst(t - OPEN, 0, ground - 56, 30, 0xFFE37A, 1);
        if (t >= BOOM) explosion(t - BOOM, paperColor);
    }

    // ------------------------------------------------------------------ regalo
    private void gift(float t, float x, float y, float hop, float alpha) {
        if (alpha <= 0) return;
        // hacia donde mira: corre de lado y al llegar gira hacia el jugador
        float turn = ease((t - ARRIVE + 8) / 20F);
        float yaw = lerp(turn, -62, 33) + (t > ARRIVE + 14 && t < OPEN ? sin(t * 0.11F) * 9 : 0);
        float tilt = 0;
        if (t < ARRIVE - 6) tilt = -11;
        else if (t < ARRIVE + 10) tilt = -11 * cos((t - ARRIVE + 6) * 0.39F) * (1 - (t - ARRIVE + 6) / 16F);
        if (t >= ARRIVE + 8 && t < OPEN) { // se menea, cada vez mas fuerte
            float k = (t - ARRIVE - 8) / (OPEN - ARRIVE - 8);
            tilt += sin(t * 1.25F) * (3 + 9 * k) * (0.55F + 0.45F * sin(t * 0.32F));
        }
        float squash = 0;
        if (t < ARRIVE) squash = Math.max(0, 1 - hop / 5F) * 0.09F;
        else if (t < ARRIVE + 10) squash = sin((t - ARRIVE) * 0.63F) * 0.12F * (1 - (t - ARRIVE) / 10F);
        else if (t >= OPEN && t < OPEN + 12) squash = sin((t - OPEN) * 0.52F) * 0.16F * (1 - (t - OPEN) / 12F);

        M root = new M().move(x, y, 0).rx(-24).rz(tilt);
        M base = root.copy().ry(yaw).scale(1 + squash, 1 - squash, 1 + squash);

        // botitas
        float step = t < ARRIVE ? sin(t * 1.05F) : 0;
        for (int side = -1; side <= 1; side += 2) {
            M foot = base.copy().move(side * 17, 9 - Math.max(0, step * side) * 9, 9 + step * side * 13);
            box(foot, -9, -6, -11, 9, 8, 17, "bota", "bota", "bota", 0xFFFFFF, alpha, 0.25F);
            box(foot, -9.6F, -9, -11.6F, 9.6F, -5, 9, "blanco", "blanco", "blanco", 0xF4F4F4, alpha, 0);
        }

        // cuerpo: paredes por fuera, y por dentro cuando ya esta abierto
        walls(base, -30, -52, -30, 30, -2, 30, "lado", alpha, false);
        face(base, "lado", alpha, 0xFFFFFF, 0.2F, false, -30, -2, 30, 30, -2, 30, 30, -2, -30, -30, -2, -30);
        if (t >= OPEN) {
            walls(base, -27.5F, -52, -27.5F, 27.5F, -5, 27.5F, "dentro", alpha, true);
            face(base, "dentro", alpha, 0x909090, 0, false, -28, -5, -28, 28, -5, -28, 28, -5, 28, -28, -5, 28);
            float[][] rim = {{-30, -30, 30, -27.5F}, {-30, 27.5F, 30, 30}, {-30, -27.5F, -27.5F, 27.5F}, {27.5F, -27.5F, 30, 27.5F}};
            for (float[] r : rim) {
                face(base, "cinta", alpha, 0xFFFFFF, 0.3F, false, r[0], -52, r[1], r[2], -52, r[1], r[2], -52, r[3], r[0], -52, r[3]);
            }
        }

        // tapa: puesta, o volando al abrirse
        if (t < OPEN) {
            float shake = t > OPEN - 18 ? (t - OPEN + 18) / 18F : 0;
            M lid = base.copy().move(0, -52 - Math.abs(sin(t * 1.6F)) * 7 * shake, 0).rz(sin(t * 2.3F) * 5 * shake);
            lid(lid, alpha);
        } else if (t < OPEN + 26) {
            float k = t - OPEN;
            M lid = new M().move(x + k * 3.4F, y - 62 - k * 8 + k * k * 0.23F, 20 + k * 2).rx(-24 - k * 13).rz(k * 11).ry(yaw + k * 16);
            lid(lid, alpha * (1 - clamp((k - 14) / 12F)));
        }
    }

    private void lid(M m, float alpha) {
        String[] sides = {"borde", "borde", "borde", "borde"};
        for (int i = 0; i < 4; i++) {
            M s = m.copy().ry(i * 90);
            face(s, sides[i], alpha, 0xFFFFFF, 0.25F, true, -33, -12, 33, 33, -12, 33, 33, 3, 33, -33, 3, 33);
        }
        face(m, "arriba", alpha, 0xFFFFFF, 0.25F, true, -33, -12, -33, 33, -12, -33, 33, -12, 33, -33, -12, 33);
        face(m, "dentro", alpha, 0xFFFFFF, 0, true, -33, 3, 33, 33, 3, 33, 33, 3, -33, -33, 3, -33);
        // lazo: dos aros de cinta, dos puntas y el nudo
        M bow = m.copy().move(0, -13, 0);
        for (int side = -1; side <= 1; side += 2) {
            loop(bow.copy().ry(side * 16), side, alpha);
            M tail = bow.copy().ry(side < 0 ? 215 : -35);
            face(tail, "cinta", alpha, 0xE8E8E8, 0.3F, false, 3, -0.5F, -4, 27, 0.3F, -7, 23, 0.3F, 0, 27, 0.3F, 7);
        }
        box(bow, -6, -10, -7, 6, 0, 7, "cinta", "cinta", "cinta", 0xFFFFFF, alpha, 0.5F);
    }

    private void loop(M m, int side, float alpha) {
        int n = 18;
        float[][] a = new float[n + 1][], b = new float[n + 1][];
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, angle = u * 2 * (float) Math.PI, h = sin(angle / 2);
            float px = side * (3 + 25 * h), py = -5 - sin(angle) * 10 - h * 9, w = 4 + 6 * h;
            a[i] = new float[]{px, py, -w};
            b[i] = new float[]{px, py, w};
        }
        for (int i = 0; i < n; i++) {
            face(m, "cinta", alpha, 0xFFFFFF, 0.55F, false, a[i][0], a[i][1], a[i][2], a[i + 1][0], a[i + 1][1], a[i + 1][2],
                    b[i + 1][0], b[i + 1][1], b[i + 1][2], b[i][0], b[i][1], b[i][2]);
        }
    }

    private void walls(M m, float x0, float y0, float z0, float x1, float y1, float z1, String tex, float alpha, boolean inside) {
        float half = (x1 - x0) / 2;
        for (int i = 0; i < 4; i++) {
            M s = m.copy().ry(i * 90);
            if (inside) { // cada pared se ve desde el interior
                face(s, tex, alpha, 0xC8C8C8, 0, true, -half, y0, -half, half, y0, -half, half, y1, -half, -half, y1, -half);
            } else {
                face(s, tex, alpha, 0xFFFFFF, 0.22F, true, -half, y0, half, half, y0, half, half, y1, half, -half, y1, half);
            }
        }
    }

    private void box(M m, float x0, float y0, float z0, float x1, float y1, float z1, String side, String top, String bottom,
                     int rgb, float alpha, float shine) {
        face(m, side, alpha, rgb, shine, true, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        face(m, side, alpha, rgb, shine, true, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0);
        face(m, side, alpha, rgb, shine, true, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1);
        face(m, side, alpha, rgb, shine, true, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        face(m, top, alpha, rgb, shine, true, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        face(m, bottom, alpha, rgb, shine, true, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
    }

    // ------------------------------------------------------------------ hoja
    private void paper(float t, int color, float ground) {
        float k = (t - OPEN) / (PAPER_UP - OPEN);
        float rise = ease(k);
        float shake = clamp((t - TREMBLE) / (BOOM - TREMBLE));
        float scale = lerp(rise, 0.42F, 1) + shake * shake * 0.14F;
        float x = sin(t * 7.3F) * 4.5F * shake;
        float y = lerp(rise, ground - 24, -22) - sin(clamp(k) * (float) Math.PI) * 22
                + sin(t * 0.18F) * 2.5F * (1 - shake) + cos(t * 9.1F) * 3.5F * shake;
        float spin = (1 - ease(k * 0.9F)) * -360; // sale dando una vuelta
        M m = new M().move(x, y, lerp(rise, 0, 46))
                .rx(lerp(rise, -24, -5) + sin(t * 0.13F) * 4)
                .ry(spin + sin(t * 0.1F) * 17 * (1 - shake) + sin(t * 4.1F) * 12 * shake)
                .rz(sin(t * 0.14F) * 2.5F + sin(t * 5.7F) * 7 * shake)
                .scale(scale, scale, scale);
        int cols = 8, rows = 10;
        for (int i = 0; i < cols; i++) {
            for (int j = 0; j < rows; j++) {
                float[] xyz = new float[12], uv = new float[8], rgba = new float[16];
                int[][] corners = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
                for (int c = 0; c < 4; c++) {
                    float u = (i + corners[c][0]) / (float) cols, v = (j + corners[c][1]) / (float) rows;
                    float[] at = sheet(m, u, v, t, shake);
                    float[] du = sheet(m, u + 0.02F, v, t, shake), dv = sheet(m, u, v + 0.02F, t, shake);
                    float ax = du[0] - at[0], ay = du[1] - at[1], az = du[2] - at[2];
                    float bx = dv[0] - at[0], by = dv[1] - at[1], bz = dv[2] - at[2];
                    float[] n = normalize(ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx);
                    if (n[2] < 0) n = new float[]{-n[0], -n[1], -n[2]}; // se ve igual por los dos lados
                    float diffuse = Math.max(0, n[0] * LIGHT[0] + n[1] * LIGHT[1] + n[2] * LIGHT[2]);
                    float light = Math.min(1, 0.62F + 0.55F * diffuse);
                    float f = FOCAL / (FOCAL - at[2]);
                    xyz[c * 3] = x + (at[0] - x) * f;
                    xyz[c * 3 + 1] = y + (at[1] - y) * f;
                    xyz[c * 3 + 2] = at[2];
                    uv[c * 2] = u;
                    uv[c * 2 + 1] = v;
                    System.arraycopy(solid(scale(color, light), 1), 0, rgba, c * 4, 4);
                }
                sink.quad("hoja", Mode.SOLID, xyz, uv, rgba);
            }
        }
        if (shake > 0) { // parpadea antes de explotar
            float blink = 0.5F + 0.5F * sin(shake * shake * 40);
            sprite("brillo", Mode.ADD, x, y, 160 + 90 * shake, 0, 0xFFFFFF, shake * blink * 0.8F);
        }
    }

    /** Punto de la hoja (u, v de 0 a 1): se curva y aletea. */
    private float[] sheet(M m, float u, float v, float t, float shake) {
        float bend = -(u - 0.5F) * (u - 0.5F) * 34 + sin(v * 3.6F + t * 0.22F) * 3.5F
                + sin(u * 5 + v * 4 + t * 2.1F) * 3 * shake;
        float[] out = new float[3];
        m.apply((u - 0.5F) * 74, (v - 0.5F) * 96, bend + 6, out, 0);
        return out;
    }

    // ------------------------------------------------------------------ explosion
    private void explosion(float k, int color) {
        float fade = clamp(1 - k / 34F);
        sprite("brillo", Mode.ADD, 0, -22, 90 + k * 34, 0, 0xFFFFFF, Math.max(0, 1 - k / 9F));
        sprite("brillo", Mode.ADD, 0, -22, 130 + k * 16, 0, color, Math.max(0, 1 - k / 18F));
        burst(k, 0, -22, 36, color, 1.7F);
        centerX = 0;
        centerY = -22;
        Random random = new Random(1224);
        float drag = (1 - (float) Math.pow(0.88, k)) / 0.12F;
        for (int i = 0; i < 70; i++) { // trocitos de papel girando en 3D
            float angle = random.nextFloat() * 2 * (float) Math.PI, speed = 2 + random.nextFloat() * 7;
            float depth = random.nextFloat() * 8 - 3, w = 2 + random.nextFloat() * 4, h = 2 + random.nextFloat() * 3;
            float r1 = random.nextFloat() * 360, r2 = random.nextFloat() * 30 - 15;
            M m = new M().move(cos(angle) * speed * drag, -22 + sin(angle) * speed * drag + k * k * 0.09F, depth * drag)
                    .rz(r1 + k * r2).rx(r1 + k * 19).ry(k * r2 * 2);
            face(m, "blanco", fade, i % 3 == 0 ? 0xFFFFFF : color, 0.3F, false, -w, -h, 0, w, -h, 0, w, h, 0, -w, h, 0);
        }
    }

    private void burst(float k, float x, float y, int count, int rgb, float power) {
        float drag = (1 - (float) Math.pow(0.86, k)) / 0.14F;
        for (int i = 0; i < count; i++) {
            float angle = i * 2.39996F, speed = (2.5F + (i % 5)) * power;
            sprite("destello", Mode.ADD, x + cos(angle) * speed * drag, y + sin(angle) * speed * drag + k * k * 0.05F,
                    9 + i % 3 * 4, k * 9, i % 2 == 0 ? 0xFFFFFF : rgb, Math.max(0, 1 - k / 22F));
        }
    }

    // ------------------------------------------------------------------ piezas basicas
    /** Cara 3D de cuatro esquinas. Si "cull" es true, no se dibuja cuando mira hacia atras. */
    private void face(M m, String tex, float alpha, int rgb, float shine, boolean cull, float... xyz) {
        emit(m, tex, rgb, alpha, shine, cull, xyz, FULL_UV);
    }

    private void emit(M m, String tex, int rgb, float alpha, float shine, boolean cull, float[] local, float[] uv) {
        if (alpha <= 0.01F) return;
        float[] p = new float[12];
        for (int c = 0; c < 4; c++) m.apply(local[c * 3], local[c * 3 + 1], local[c * 3 + 2], p, c * 3);
        // normal a partir de las diagonales
        float ax = p[6] - p[0], ay = p[7] - p[1], az = p[8] - p[2];
        float bx = p[9] - p[3], by = p[10] - p[4], bz = p[11] - p[5];
        float[] n = normalize(ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx);
        float viewX = centerX - (p[0] + p[6]) / 2, viewY = centerY - (p[1] + p[7]) / 2, viewZ = FOCAL - (p[2] + p[8]) / 2;
        if (n[0] * viewX + n[1] * viewY + n[2] * viewZ < 0) {
            if (cull) return;
            n = new float[]{-n[0], -n[1], -n[2]}; // cara de doble lado
        }
        float diffuse = Math.max(0, n[0] * LIGHT[0] + n[1] * LIGHT[1] + n[2] * LIGHT[2]);
        float light = Math.min(1, 0.46F + 0.68F * diffuse);
        float spec = shine * (float) Math.pow(Math.max(0, n[0] * HALF[0] + n[1] * HALF[1] + n[2] * HALF[2]), 18);
        for (int c = 0; c < 4; c++) { // perspectiva
            float f = FOCAL / (FOCAL - p[c * 3 + 2]);
            p[c * 3] = centerX + (p[c * 3] - centerX) * f;
            p[c * 3 + 1] = centerY + (p[c * 3 + 1] - centerY) * f;
        }
        sink.quad(tex, Mode.SOLID, p, uv, solid(scale(rgb, light), alpha));
        if (spec > 0.02F) sink.quad("blanco", Mode.SHINE, p, FULL_UV, solid(0xFFF4DC, Math.min(1, spec) * alpha));
    }

    /** Imagen plana mirando al jugador, de "w" x "h", sin girar. */
    private void flat(String tex, Mode mode, float x, float y, float w, float h, int rgb, float alpha) {
        if (alpha <= 0.01F) return;
        float[] p = {x - w / 2, y - h / 2, 0, x + w / 2, y - h / 2, 0, x + w / 2, y + h / 2, 0, x - w / 2, y + h / 2, 0};
        sink.quad(tex, mode, p, FULL_UV, solid(rgb, Math.min(1, alpha)));
    }

    private void sprite(String tex, Mode mode, float x, float y, float size, float degrees, int rgb, float alpha) {
        if (alpha <= 0.01F) return;
        float c = cos(degrees * (float) Math.PI / 180) * size / 2, s = sin(degrees * (float) Math.PI / 180) * size / 2;
        float[] p = {x - c + s, y - s - c, 0, x + c + s, y + s - c, 0, x + c - s, y + s + c, 0, x - c - s, y - s + c, 0};
        sink.quad(tex, mode, p, FULL_UV, solid(rgb, Math.min(1, alpha)));
    }

    private static float[] solid(int rgb, float alpha) {
        float[] out = new float[16];
        for (int c = 0; c < 4; c++) {
            out[c * 4] = (rgb >> 16 & 255) / 255F;
            out[c * 4 + 1] = (rgb >> 8 & 255) / 255F;
            out[c * 4 + 2] = (rgb & 255) / 255F;
            out[c * 4 + 3] = alpha;
        }
        return out;
    }

    private static int scale(int rgb, float k) {
        return (int) ((rgb >> 16 & 255) * k) << 16 | (int) ((rgb >> 8 & 255) * k) << 8 | (int) ((rgb & 255) * k);
    }

    // ------------------------------------------------------------------ matematicas
    /** Matriz 3x4 muy pequeña: las operaciones se aplican en el orden en que se escriben. */
    private static final class M {
        private final float[] m = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0};

        M copy() {
            M out = new M();
            System.arraycopy(m, 0, out.m, 0, 12);
            return out;
        }

        M move(float x, float y, float z) {
            for (int r = 0; r < 12; r += 4) m[r + 3] += m[r] * x + m[r + 1] * y + m[r + 2] * z;
            return this;
        }

        M scale(float x, float y, float z) {
            for (int r = 0; r < 12; r += 4) {
                m[r] *= x;
                m[r + 1] *= y;
                m[r + 2] *= z;
            }
            return this;
        }

        private M turn(int i, int j, float degrees) {
            float c = cos(degrees * (float) Math.PI / 180), s = sin(degrees * (float) Math.PI / 180);
            for (int r = 0; r < 12; r += 4) {
                float a = m[r + i], b = m[r + j];
                m[r + i] = a * c + b * s;
                m[r + j] = b * c - a * s;
            }
            return this;
        }

        M rx(float d) {
            return turn(1, 2, d);
        }

        M ry(float d) {
            return turn(2, 0, d);
        }

        M rz(float d) {
            return turn(0, 1, d);
        }

        void apply(float x, float y, float z, float[] out, int at) {
            for (int r = 0; r < 3; r++) out[at + r] = m[r * 4] * x + m[r * 4 + 1] * y + m[r * 4 + 2] * z + m[r * 4 + 3];
        }
    }

    private static float[] normalize(float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        return l < 1e-6F ? new float[]{0, 0, 1} : new float[]{x / l, y / l, z / l};
    }

    private static float sin(float v) {
        return (float) Math.sin(v);
    }

    private static float cos(float v) {
        return (float) Math.cos(v);
    }

    private static float clamp(float v) {
        return v < 0 ? 0 : v > 1 ? 1 : v;
    }

    private static float lerp(float k, float a, float b) {
        return a + (b - a) * k;
    }

    private static float ease(float v) {
        float k = 1 - clamp(v);
        return 1 - k * k * k;
    }
}
