package com.kartv;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Juego de karts original, vista desde arriba, hasta 4 jugadores en el mismo teclado. */
public class KartScreen extends Screen {
    private enum State { MENU, COUNT, RACE, DONE }

    private static final int[][] KEYS = {
            {GLFW.GLFW_KEY_W, GLFW.GLFW_KEY_S, GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_D},
            {GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT},
            {GLFW.GLFW_KEY_I, GLFW.GLFW_KEY_K, GLFW.GLFW_KEY_J, GLFW.GLFW_KEY_L},
            {GLFW.GLFW_KEY_T, GLFW.GLFW_KEY_G, GLFW.GLFW_KEY_F, GLFW.GLFW_KEY_H}};
    private static final String[] KEYTXT = {"W A S D", "Flechas", "I J K L", "T F G H"};
    private static final int[] COLORS = {0xFFE53935, 0xFF1E88E5, 0xFFFDD835, 0xFF43A047};
    private static final String[] NAMES = {"Rojo", "Azul", "Amarillo", "Verde"};

    private static final float W = 400, H = 260, CX = 200, CY = 130;
    private static final float OA = 180, OB = 110, IA = 100, IB = 40;
    private static final int LAPS = 3;

    private State state = State.MENU;
    private int players = 2;
    private float countdown;
    private long last = System.currentTimeMillis();
    private float raceTime;
    private int winner = -1;

    private final float[] x = new float[4], y = new float[4], ang = new float[4], spd = new float[4];
    private final float[] cum = new float[4], lastA = new float[4];
    private final boolean[] done = new boolean[4];
    private final float[] finishT = new float[4];

    public KartScreen() { super(Component.literal("Kart TV")); }

    @Override public boolean isPauseScreen() { return false; }

    private void startRace() {
        for (int i = 0; i < 4; i++) {
            x[i] = 325 + (i % 2) * 28;
            y[i] = 138 + (i / 2) * 16;
            ang[i] = 0; spd[i] = 0; cum[i] = 0; done[i] = false; finishT[i] = 0;
            lastA[i] = (float) Math.atan2(y[i] - CY, x[i] - CX);
        }
        winner = -1; raceTime = 0; countdown = 3.99f; state = State.COUNT;
    }

    private boolean down(int key) {
        return InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), key);
    }

    private boolean onTrack(float px, float py) {
        float dx = px - CX, dy = py - CY;
        boolean inOuter = (dx * dx) / (OA * OA) + (dy * dy) / (OB * OB) <= 1f;
        boolean inInner = (dx * dx) / (IA * IA) + (dy * dy) / (IB * IB) < 1f;
        return inOuter && !inInner;
    }

    private void update(float dt) {
        if (state == State.COUNT) {
            countdown -= dt;
            if (countdown <= 0) state = State.RACE;
            return;
        }
        if (state != State.RACE) return;
        raceTime += dt;
        for (int i = 0; i < players; i++) {
            if (done[i]) { spd[i] *= 0.97f; }
            else {
                boolean up = down(KEYS[i][0]), back = down(KEYS[i][1]);
                boolean left = down(KEYS[i][2]), right = down(KEYS[i][3]);
                float max = onTrack(x[i], y[i]) ? 110f : 35f;
                if (up) spd[i] += 130f * dt;
                else if (back) spd[i] -= 130f * dt;
                else spd[i] -= Math.signum(spd[i]) * Math.min(Math.abs(spd[i]), 50f * dt);
                if (spd[i] > max) spd[i] = Math.max(max, spd[i] - 200f * dt);
                if (spd[i] < -40f) spd[i] = -40f;
                float turn = 2.6f * dt * Math.max(-1f, Math.min(1f, spd[i] / 60f));
                if (left) ang[i] -= turn;
                if (right) ang[i] += turn;
            }
            float nx = x[i] + (float) Math.sin(ang[i]) * spd[i] * dt;
            float ny = y[i] - (float) Math.cos(ang[i]) * spd[i] * dt;
            if (nx > 4 && nx < W - 4 && ny > 4 && ny < H - 4) { x[i] = nx; y[i] = ny; } else spd[i] *= -0.3f;

            float a = (float) Math.atan2(y[i] - CY, x[i] - CX);
            float d = a - lastA[i];
            while (d > Math.PI) d -= 2 * Math.PI;
            while (d < -Math.PI) d += 2 * Math.PI;
            cum[i] += d; lastA[i] = a;
            if (!done[i] && -cum[i] >= LAPS * 2 * Math.PI) {
                done[i] = true; finishT[i] = raceTime;
                if (winner < 0) { winner = i; state = State.DONE; }
            }
        }
    }

    private int lap(int i) { return Math.min(LAPS, Math.max(0, (int) Math.floor(-cum[i] / (2 * Math.PI))) + 1); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        long now = System.currentTimeMillis();
        float dt = Math.min(0.05f, (now - last) / 1000f);
        last = now;
        update(dt);

        g.fill(0, 0, width, height, 0xFF101010);
        float s = Math.min((width - 20) / W, (height - 20) / H);
        float ox = (width - W * s) / 2f, oy = (height - H * s) / 2f;

        g.pose().pushPose();
        g.pose().translate(ox, oy, 0);
        g.pose().scale(s, s, 1f);
        g.fill(0, 0, (int) W, (int) H, 0xFF2E7D32);
        for (int row = 0; row < (int) H; row++) {
            float dy = row + 0.5f - CY;
            float fo = 1f - (dy * dy) / (OB * OB);
            if (fo <= 0) continue;
            float xo = OA * (float) Math.sqrt(fo);
            g.fill((int) (CX - xo), row, (int) (CX + xo), row + 1, 0xFF555555);
            float fi = 1f - (dy * dy) / (IB * IB);
            if (fi > 0) {
                float xi = IA * (float) Math.sqrt(fi);
                g.fill((int) (CX - xi), row, (int) (CX + xi), row + 1, 0xFF2E7D32);
            }
        }
        // línea de largada
        for (int k = 0; k < 7; k++) g.fill((int) (CX + IA) + k * 10 + (k % 2 == 0 ? 0 : 0), (int) CY - 1, (int) (CX + IA) + k * 10 + 5, (int) CY + 1, 0xFFFFFFFF);
        for (int i = 0; i < players; i++) {
            int px = (int) x[i], py = (int) y[i];
            g.fill(px - 4, py - 4, px + 4, py + 4, COLORS[i]);
            int nx = px + Math.round((float) Math.sin(ang[i]) * 6), ny = py - Math.round((float) Math.cos(ang[i]) * 6);
            g.fill(nx - 1, ny - 1, nx + 2, ny + 2, 0xFFFFFFFF);
        }
        g.pose().popPose();

        if (state == State.MENU) {
            g.drawCenteredString(font, "KART TV", width / 2, height / 2 - 50, 0xFFFFFF);
            g.drawCenteredString(font, "Jugadores: " + players + "  (teclas 1-4 para cambiar)", width / 2, height / 2 - 30, 0xFFFF55);
            for (int i = 0; i < players; i++)
                g.drawCenteredString(font, NAMES[i] + ": " + KEYTXT[i], width / 2, height / 2 - 10 + i * 12, COLORS[i] & 0xFFFFFF);
            g.drawCenteredString(font, "ENTER para empezar - ESC para salir", width / 2, height / 2 + 50, 0xAAAAAA);
        } else {
            for (int i = 0; i < players; i++) {
                String t = NAMES[i] + " vuelta " + lap(i) + "/" + LAPS + (done[i] ? " (fin)" : "");
                g.drawString(font, t, 8 + (i % 2) * (width / 2), 8 + (i / 2) * 11, COLORS[i] & 0xFFFFFF);
            }
        }
        if (state == State.COUNT)
            g.drawCenteredString(font, String.valueOf((int) Math.ceil(countdown)), width / 2, height / 2 - 4, 0xFFFFFF);
        if (state == State.DONE) {
            g.drawCenteredString(font, "¡Ganó " + NAMES[winner] + "! (" + String.format("%.1f", finishT[winner]) + " s)", width / 2, height / 2 - 10, 0xFFFF55);
            g.drawCenteredString(font, "ENTER para volver al menú", width / 2, height / 2 + 4, 0xAAAAAA);
        }
    }

    @Override
    public boolean keyPressed(int key, int sc, int mod) {
        if (state == State.MENU) {
            if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_4) { players = key - GLFW.GLFW_KEY_1 + 1; return true; }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) { startRace(); return true; }
        } else if (state == State.DONE && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            state = State.MENU; return true;
        }
        return super.keyPressed(key, sc, mod);
    }
}
