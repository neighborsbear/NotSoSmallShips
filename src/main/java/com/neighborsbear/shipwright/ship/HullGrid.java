package com.neighborsbear.shipwright.ship;

import com.talhanation.smallships.world.entity.ship.Ship;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/**
 * 설계도를 반 블록 조각으로 채운 것. 화면에 그리는 조각과 사람이 부딪히는 조각이 같아서,
 * 보이는 벽과 바닥과 계단이 그대로 단단하고 선실은 정말로 비어 있다.
 */
public final class HullGrid {
    public enum Mat { PLANKS, LOG, STRIPPED, DARK, GLASS, PORT, ROPE, SAIL, LAMP }

    public static final int KEEL = 1, FRAME = 2, PLANK = 3, DECK = 4;
    /** 조각 하나의 크기 */
    public static final float S = 0.5F;

    public final int nx, ny, nz;
    public final byte[] kind, mat;
    private final HullDesign d;
    private final float baseY;

    HullGrid(HullDesign design) {
        d = design;
        nx = Math.round(d.length / S) + 8;
        baseY = -d.draft - 1;
        ny = Math.round((d.sternDeck + 2 - baseY) / S) + 2;
        nz = Math.round(d.beam / S) + 4;
        if (nz % 2 != 0) throw new IllegalStateException("beam");
        kind = new byte[nx * ny * nz];
        mat = new byte[nx * ny * nz];
        fill();
    }

    public int at(int i, int j, int k) {
        return (i * ny + j) * nz + k;
    }

    public float vOf(int i) {
        return (i - nx / 2 + 0.5F) * S;
    }

    public float yOf(int j) {
        return baseY + (j + 0.5F) * S;
    }

    public float hOf(int k) {
        return (k - nz / 2 + 0.5F) * S;
    }

    public boolean inside(int i, int j, int k) {
        float v = vOf(i), y = yOf(j);
        if (y < -d.draft || y > d.deckAt(v) + 1) return false;
        float half = d.halfWidth(v, y);
        // 뱃머리 끝이 조각보다 얇아져도 이물대까지 이어지게 한다
        return half > 0 && Math.abs(hOf(k)) <= Math.max(half, S * 0.6F);
    }

    /** 사람이 들어갈 수 있는 선실 안인지: 주갑판 아래 바닥 위, 또는 고물 갑판 아래 */
    public boolean room(int i, int j, int k) {
        float v = vOf(i), y = yOf(j);
        return y > d.floor && y < (v < -d.length / 2 + d.sternLength ? d.sternDeck : d.deck) && inside(i, j, k);
    }

    /** 배 안이지만 들어갈 수 없는 빈 곳: 선실 바닥 밑, 이물 갑판 밑의 틈 */
    public boolean sealed(int i, int j, int k) {
        return yOf(j) < d.deckAt(vOf(i)) && inside(i, j, k) && !room(i, j, k);
    }

    /** 몸이 막히는 조각인지. 선실 벽의 늑골은 걸리적거리지 않게 뺀다. */
    public boolean solid(int i, int j, int k) {
        if (i < 0 || j < 0 || k < 0 || i >= nx || j >= ny || k >= nz) return false;
        int here = kind[at(i, j, k)];
        return here != 0 && here != FRAME || sealed(i, j, k);
    }

    public boolean solidAt(double v, double y, double h) {
        return solid(column(v), row(y), side(h));
    }

    private int column(double v) {
        return Mth.floor(v / S) + nx / 2;
    }

    private int row(double y) {
        return Mth.floor((y - baseY) / S);
    }

    private int side(double h) {
        return Mth.floor(h / S) + nz / 2;
    }

    /** 그 높이에서 아래로 처음 닿는, 블록 하나를 놓을 만큼 평평하고 위가 빈 바닥. 없으면 NaN. */
    public float floorBelow(double v, double y, double h) {
        float found = Float.NaN;
        for (double dv = -0.3; dv < 0.4; dv += 0.6) {
            for (double dh = -0.3; dh < 0.4; dh += 0.6) {
                int j = row(y + 0.3);
                while (j >= 0 && !solid(column(v + dv), j, side(h + dh))) j--;
                float top = baseY + (j + 1) * S;
                if (j < 0 || !Float.isNaN(found) && found != top) return Float.NaN;
                if (solid(column(v + dv), j + 1, side(h + dh)) || solid(column(v + dv), j + 2, side(h + dh))) return Float.NaN;
                found = top;
            }
        }
        return found;
    }

    /** 이 상자와 닿을 수 있는 조각들을 세계 좌표의 상자로 준다. 세로로 이어진 조각은 하나로 합친다. */
    public void boxes(Ship ship, AABB area, Consumer<AABB> out) {
        double y0 = area.minY - ship.getY(), y1 = area.maxY - ship.getY();
        int low = Math.max(0, row(y0)), high = Math.min(ny - 1, row(y1));
        if (low > high) return;
        double reach = Math.max(area.getXsize(), area.getZsize()) * 0.71 + S;
        double angle = Math.toRadians(-ship.getYRot() - 90), sin = Math.sin(angle), cos = Math.cos(angle);
        double x = area.getCenter().x - ship.getX(), z = area.getCenter().z - ship.getZ();
        double v = x * cos - z * sin, h = x * sin + z * cos;
        int i0 = Math.max(0, column(v - reach)), i1 = Math.min(nx - 1, column(v + reach));
        int k0 = Math.max(0, side(h - reach)), k1 = Math.min(nz - 1, side(h + reach));
        // 조각끼리 틈이 없게 아주 조금 크게 잡는다
        double half = S / 2 + 0.01;
        for (int i = i0; i <= i1; i++) {
            for (int k = k0; k <= k1; k++) {
                double cx = ship.getX() + vOf(i) * cos + hOf(k) * sin, cz = ship.getZ() + hOf(k) * cos - vOf(i) * sin;
                if (cx + half <= area.minX || cx - half >= area.maxX || cz + half <= area.minZ || cz - half >= area.maxZ) continue;
                for (int j = low; j <= high; j++) {
                    if (!solid(i, j, k)) continue;
                    int top = j;
                    while (top < high && solid(i, top + 1, k)) top++;
                    out.accept(new AABB(cx - half, ship.getY() + baseY + j * S, cz - half, cx + half, ship.getY() + baseY + (top + 1) * S, cz + half));
                    j = top;
                }
            }
        }
    }

    /** 눈에서 뻗은 선이 처음 닿는 거리. 배 좌표로 받는다. 닿지 않으면 음수. */
    public double clip(Vec3 from, Vec3 way, double range) {
        for (double t = 0; t < range; t += 0.02) {
            double v = from.x + way.x * t, y = from.y + way.y * t, h = from.z + way.z * t;
            int i = column(v), j = row(y), k = side(h);
            if (i < 0 || j < 0 || k < 0 || i >= nx || j >= ny || k >= nz) continue;
            if (kind[at(i, j, k)] != 0 || sealed(i, j, k)) return t;
        }
        return -1;
    }

    private void set(int i, int j, int k, int kindValue, Mat m) {
        if (i < 0 || j < 0 || k < 0 || i >= nx || j >= ny || k >= nz) return;
        kind[at(i, j, k)] = (byte) kindValue;
        mat[at(i, j, k)] = (byte) m.ordinal();
    }

    private void fill() {
        for (int i = 1; i < nx - 1; i++) {
            float v = vOf(i), deckHere = d.deckAt(v);
            for (int j = 1; j < ny - 1; j++) {
                float y = yOf(j);
                for (int k = 1; k < nz - 1; k++) {
                    if (!inside(i, j, k)) continue;
                    // 바깥과 닿은 조각이 외판이다. 위쪽은 열려 있으므로 세지 않는다.
                    boolean shell = !inside(i - 1, j, k) || !inside(i + 1, j, k) || !inside(i, j, k - 1) || !inside(i, j, k + 1) || !inside(i, j - 1, k);
                    boolean aboveDeck = y > deckHere;
                    float before = d.deckAt(vOf(i - 1)), after = d.deckAt(vOf(i + 1));
                    boolean bulkhead = y < deckHere && (y > before || y > after);
                    // 선장실 문과, 계단이 닿는 곳의 난간은 비워 둔다
                    if (d.doorway(v, y, hOf(k)) || aboveDeck && d.onStairs(v, hOf(k), S)) continue;
                    if (shell) {
                        // 포문은 정말 뚫려 있고, 뱃전 문은 줄사다리로 오르내리는 길이다
                        if (y > 0 && gunport(v, y) || aboveDeck && Math.abs(v - d.gateV) < 0.8F) continue;
                        Mat m = Mat.PLANKS;
                        if (y < S || Math.abs(y - (d.deck - 0.25F)) < 0.2F) m = Mat.DARK;
                        if (aboveDeck && y + S > deckHere + 1) m = Mat.STRIPPED;
                        // 고물 창문
                        if (i > 0 && !inside(i - 1, j, k) && v < -d.length / 2 + 1.5F && y > d.deck - 1.5F && y < d.sternDeck - 0.5F
                                && Math.floorMod(k, 4) < 2 && Math.abs(hOf(k)) < d.halfWidth(v, y) - 0.6F && ((int) Math.floor(y * 2)) % 3 != 0) m = Mat.GLASS;
                        set(i, j, k, aboveDeck ? DECK : PLANK, m);
                    } else if (layer(y, deckHere) || layer(y, d.floor) || layer(y, d.deck)) {
                        if (y < d.floor || y > d.deck || !d.overHatch(v, hOf(k), 0)) set(i, j, k, DECK, Mat.PLANKS);
                    } else if (bulkhead) {
                        set(i, j, k, DECK, v < 0 && Math.floorMod(k, 6) < 2 && y > d.deck + 0.9F && y < d.deck + 2 ? Mat.GLASS : Mat.STRIPPED);
                    } else if (!aboveDeck && i % 4 == 0 && y < d.deck - 0.4F) {
                        // 늑골: 외판 바로 안쪽
                        boolean nearShell = !inside(i, j, k + 2) || !inside(i, j, k - 2) || !inside(i, j - 2, k);
                        if (nearShell && !gunport(v, y)) set(i, j, k, FRAME, Mat.STRIPPED);
                    }
                }
            }
        }
        stairs();
        // 용골과 이물대, 고물대, 키
        int c = nz / 2;
        for (int i = 1; i < nx - 1; i++) {
            float v = vOf(i);
            for (int j = 1; j < ny - 1; j++) {
                float y = yOf(j);
                boolean here = d.halfWidth(v, Math.max(y, -d.draft + 0.01F)) > 0 && y > -d.draft - 0.6F;
                boolean below = y < -d.draft && d.halfWidth(v, -d.draft + 0.01F) > 0;
                boolean stem = y >= -d.draft && y < d.foreDeck + 1 && v > 0 && d.halfWidth(v, y) <= 0 && d.halfWidth(v - 1.0F, y) > 0;
                boolean post = y >= -d.draft && y < d.deck && v < 0 && y < 1 && d.halfWidth(v, y) <= 0 && d.halfWidth(v + 1.0F, y) > 0;
                if (here && below || stem || post) {
                    set(i, j, c, KEEL, Mat.LOG);
                    set(i, j, c - 1, KEEL, Mat.LOG);
                }
            }
        }
    }

    /** 이 높이가 그 갑판의 널빤지 두께 안인지 */
    private static boolean layer(float y, float deck) {
        return y < deck && y + S > deck;
    }

    private void stairs() {
        float stern = -d.length / 2 + d.sternLength, fore = d.length / 2 - d.foreLength;
        for (int side = -1; side <= 1; side += 2) {
            float a = side * d.stairsFrom(), b = side * d.stairsTo();
            flight(stern + d.sternDeck - d.deck - S, -1, d.deck, d.sternDeck, Math.min(a, b), Math.max(a, b));
            flight(fore - (d.foreDeck - d.deck) + S, 1, d.deck, d.foreDeck, Math.min(a, b), Math.max(a, b));
        }
        for (float front : d.hatches) flight(front - (d.deck - d.floor) + S, 1, d.floor, d.deck, -HullDesign.HATCH_HALF, HullDesign.HATCH_HALF);
    }

    /** 반 블록씩 오르는 계단. 맨 윗단은 위 갑판이 대신한다. */
    private void flight(float start, int way, float base, float top, float h0, float h1) {
        int steps = Math.round((top - base) / S) - 1;
        for (int n = 0; n < steps; n++) {
            float v = start + way * (n + 0.5F) * S;
            for (float h = h0 + S / 2; h < h1; h += S) {
                for (int down = 0; down < 2 && down <= n; down++) set(column(v), row(base + (n - down + 0.5F) * S), side(h), DECK, down == 0 ? Mat.STRIPPED : Mat.DARK);
            }
        }
    }

    /** 갑판 아래 포문. 갑판 위의 포와 엇갈리게 한 줄로 늘어선다. 줄사다리 자리는 비운다. */
    private boolean gunport(float v, float y) {
        if (y < d.deck - 1.5F || y > d.deck - 0.5F || Math.abs(v - d.gateV) < 1) return false;
        for (int g = 0; g + 1 < d.gunsPerSide; g++) {
            if (Math.abs(v - (d.gunV(g) + d.gunV(g + 1)) / 2) < 0.5F) return true;
        }
        return false;
    }
}
