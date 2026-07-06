package com.astraclient.theme;

import net.minecraft.client.gui.DrawContext;

import java.util.Random;

public final class ZeeksBackground {
    private static final int MONEY_COUNT = 50;
    private static float[] moneyX = new float[MONEY_COUNT];
    private static float[] moneyY = new float[MONEY_COUNT];
    private static float[] moneySpeed = new float[MONEY_COUNT];
    private static int[] moneyW = new int[MONEY_COUNT];
    private static int[] moneyH = new int[MONEY_COUNT];
    private static boolean[] moneyGold = new boolean[MONEY_COUNT];
    private static boolean initialized;
    private static long lastTick;

    // Gun state
    private static long lastFireTime;
    private static float nextFireInterval;
    private static float recoilOffset;
    private static float slideOffset;
    private static float flashAlpha;

    // Bullet
    private static float bulletX, bulletY;
    private static float bulletVX, bulletVY;
    private static boolean bulletActive;

    // Shell
    private static float shellX, shellY;
    private static float shellVX, shellVY;
    private static float shellRot;
    private static boolean shellActive;

    private static final Random RNG = new Random();

    public static void init() {
        if (initialized) return;
        initialized = true;
        Random rng = new Random(42);
        for (int i = 0; i < MONEY_COUNT; i++) {
            resetMoney(i, 2000, 1500, rng);
        }
        lastTick = System.currentTimeMillis();
        lastFireTime = System.currentTimeMillis();
        nextFireInterval = 500 + RNG.nextFloat() * 500;
    }

    private static void resetMoney(int i, int canvasW, int canvasH, Random rng) {
        moneyX[i] = rng.nextFloat() * canvasW;
        moneyY[i] = -rng.nextFloat() * canvasH - 30;
        moneySpeed[i] = 60 + rng.nextFloat() * 80;
        moneyW[i] = 6 + rng.nextInt(14);
        moneyH[i] = 12 + rng.nextInt(10);
        moneyGold[i] = rng.nextBoolean();
    }

    public static void tick(int canvasW, int canvasH) {
        if (!initialized) return;
        long now = System.currentTimeMillis();
        float dt = Math.min((now - lastTick) / 1000f, 0.05f);
        lastTick = now;

        for (int i = 0; i < MONEY_COUNT; i++) {
            moneyY[i] += moneySpeed[i] * dt;
            if (moneyY[i] > canvasH + 50) {
                resetMoney(i, canvasW, canvasH, RNG);
            }
        }

        float elapsed = now - lastFireTime;
        if (elapsed >= nextFireInterval) {
            fire(canvasW, canvasH);
        }

        recoilOffset *= Math.max(0, 1 - 14f * dt);
        slideOffset *= Math.max(0, 1 - 8f * dt);
        flashAlpha *= Math.max(0, 1 - 20f * dt);

        if (bulletActive) {
            bulletX += bulletVX * dt;
            bulletY += bulletVY * dt;
            if (bulletX < 0 || bulletX > canvasW) {
                bulletVX *= -0.9f;
                bulletX = Math.max(0, Math.min(canvasW, bulletX));
            }
            if (bulletY < 0 || bulletY > canvasH) {
                bulletVY *= -0.9f;
                bulletY = Math.max(0, Math.min(canvasH, bulletY));
            }
            float speed = (float) Math.sqrt(bulletVX * bulletVX + bulletVY * bulletVY);
            if (speed < 30) bulletActive = false;
        }

        if (shellActive) {
            shellVY += 600 * dt;
            shellX += shellVX * dt;
            shellY += shellVY * dt;
            shellRot += 800 * dt;
            if (shellY > canvasH + 50 || shellX < -50 || shellX > canvasW + 50) {
                shellActive = false;
            }
        }
    }

    private static void fire(int canvasW, int canvasH) {
        long now = System.currentTimeMillis();
        lastFireTime = now;
        nextFireInterval = 400 + RNG.nextFloat() * 600;

        recoilOffset = 1f;
        slideOffset = 1f;
        flashAlpha = 1f;

        // Bullet from muzzle in bottom-left gun position
        float muzzleX = 120 - 5;
        float muzzleY = canvasH - 60 + 11;
        float angle = (float) Math.PI + (RNG.nextFloat() - 0.5f) * 0.8f;
        float speed = 400 + RNG.nextFloat() * 300;
        bulletX = muzzleX;
        bulletY = muzzleY;
        bulletVX = (float) Math.cos(angle) * speed;
        bulletVY = (float) Math.sin(angle) * speed;
        bulletActive = true;

        shellX = muzzleX + 35;
        shellY = muzzleY - 8;
        shellVX = 60 + RNG.nextFloat() * 40;
        shellVY = -200 - RNG.nextFloat() * 100;
        shellRot = 0;
        shellActive = true;
    }

    public static void render(DrawContext ctx, int canvasX, int canvasY, int canvasW, int canvasH) {
        if (!initialized) return;

        for (int i = 0; i < MONEY_COUNT; i++) {
            int mx = canvasX + (int) moneyX[i] % canvasW;
            int my = canvasY + (int) moneyY[i];
            if (my < canvasY - 40 || my > canvasY + canvasH + 40) continue;

            if (moneyGold[i]) {
                int bg = 0xFFCC8800;
                int fg = 0xFFEECC44;
                ctx.fill(mx, my, mx + moneyW[i], my + moneyH[i], bg);
                ctx.fill(mx + 1, my + 2, mx + moneyW[i] - 1, my + moneyH[i] - 2, fg);
            } else {
                int bg = 0xFF008844;
                int fg = 0xFF33DD88;
                ctx.fill(mx, my, mx + moneyW[i], my + moneyH[i], bg);
                ctx.fill(mx + 1, my + 2, mx + moneyW[i] - 1, my + moneyH[i] - 2, fg);
            }
        }

        // Bullet trail + bullet
        if (bulletActive) {
            int bx = canvasX + (int) bulletX;
            int by = canvasY + (int) bulletY;
            float spd = (float) Math.sqrt(bulletVX * bulletVX + bulletVY * bulletVY);
            int trailLen = Math.min(25, (int) (spd * 0.05f));
            float nx = bulletVX / spd;
            float ny = bulletVY / spd;
            for (int t = trailLen; t >= 0; t -= 3) {
                int tx = canvasX + (int) (bulletX - nx * t);
                int ty = canvasY + (int) (bulletY - ny * t);
                int aa = (int) ((1 - (float) t / trailLen) * 200);
                ctx.fill(tx, ty, tx + 3, ty + 3, (aa << 24) | 0xFFFFCC44);
            }
            ctx.fill(bx - 1, by - 1, bx + 2, by + 2, 0xFFFFFFAA);
        }

        // Shell casing
        if (shellActive) {
            int sx = canvasX + (int) shellX;
            int sy = canvasY + (int) shellY;
            ctx.fill(sx, sy, sx + 6, sy + 4, 0xFFCC9933);
            ctx.fill(sx + 1, sy + 1, sx + 5, sy + 3, 0xFFEECC66);
        }

        // Glock at bottom-left of panel
        int gx = canvasX + 25;
        int gy = canvasY + canvasH - 82;
        int recX = (int) (recoilOffset * 5);
        int recY = (int) (recoilOffset * -3);
        drawGlock(ctx, gx + recX, gy + recY);
    }

    private static void drawGlock(DrawContext ctx, int x, int y) {
        int dark = 0xFF1A1A1A;
        int mid = 0xFF252525;
        int light = 0xFF303030;
        int slideBack = (int) (slideOffset * 4);

        // Barrel — barely protrudes from slide (Glock signature)
        ctx.fill(x - 5, y + 9, x + 3, y + 15, mid);

        // Slide — boxy, straight, Glock-style
        ctx.fill(x - 2 + slideBack, y + 4, x + 30 + slideBack, y + 20, light);
        ctx.fill(x - 2, y + 4, x + 30, y + 5, dark);
        ctx.fill(x - 2, y + 19, x + 30, y + 20, dark);

        // Front serrations (angled lines on front of slide)
        if (slideBack < 2) {
            for (int i = 0; i < 4; i++) {
                int sx = x + 2 + i * 3;
                ctx.fill(sx, y + 6, sx + 1, y + 9, dark);
                ctx.fill(sx, y + 15, sx + 1, y + 18, dark);
            }
        }

        // Slide gap when cycled
        if (slideBack > 0) {
            ctx.fill(x - 2, y + 11, x - 2 + slideBack, y + 13, 0xFF111111);
        }

        // Lower frame
        ctx.fill(x + 4, y + 20, x + 28, y + 27, mid);

        // Glock-style trigger guard (larger, rounded)
        ctx.fill(x + 10, y + 27, x + 22, y + 40, dark);
        ctx.fill(x + 12, y + 27, x + 14, y + 38, 0xFF111111);
        ctx.fill(x + 22, y + 32, x + 24, y + 39, 0xFF111111);

        // Trigger
        ctx.fill(x + 16, y + 26, x + 19, y + 30, 0xFF444444);

        // Grip with Glock "hump" on backstrap
        ctx.fill(x + 4, y + 40, x + 26, y + 56, light);
        // Glock hump (backstrap curve)
        ctx.fill(x + 22, y + 38, x + 28, y + 48, light);
        ctx.fill(x + 24, y + 38, x + 28, y + 42, dark);
        // Backstrap angle
        ctx.fill(x + 26, y + 48, x + 28, y + 56, dark);

        // Stippling texture on grip
        for (int i = 0; i < 6; i++) {
            int dy = 42 + i * 3;
            if (dy > 54) break;
            ctx.fill(x + 8, y + dy, x + 10, y + dy + 1, dark);
            ctx.fill(x + 14, y + dy, x + 16, y + dy + 1, dark);
            ctx.fill(x + 20, y + dy, x + 22, y + dy + 1, dark);
        }

        // Magazine base
        ctx.fill(x + 4, y + 56, x + 26, y + 58, dark);
        ctx.fill(x + 4, y + 56, x + 26, y + 57, 0xFF444444);

        // Slide catch lever
        ctx.fill(x + 12, y + 18, x + 17, y + 21, 0xFF444444);
        ctx.fill(x + 14, y + 17, x + 16, y + 18, 0xFF444444);

        // Magazine release button
        ctx.fill(x + 26, y + 26, x + 30, y + 29, 0xFF444444);

        // Muzzle flash
        if (flashAlpha > 0.05f) {
            int a = (int) (flashAlpha * 200);
            int w = (int) (16 + flashAlpha * 10);
            int h = (int) (10 + flashAlpha * 6);
            int fy = y + 9;
            ctx.fill(x - 6 - w, fy - h / 3, x - 5 + (int)(flashAlpha * 2), fy + h / 3, (a << 24) | 0xFFFF6600);
            ctx.fill(x - 4 - (int)(w * 0.6f), fy - h / 5, x - 5 + (int)flashAlpha, fy + h / 5, (a << 24) | 0xFFFFFF44);
        }
    }

    public static void resetForNewCanvas() {
        initialized = false;
    }
}
