package com.neighborsbear.shipwright.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.neighborsbear.shipwright.build.SiteLayout;
import com.neighborsbear.shipwright.build.Stage;
import com.neighborsbear.shipwright.ship.HullDesign;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * 설계도에서 만든 거대한 배의 모양. 반 블록 단위의 조각을 쌓아 만들고 바닐라 블록 무늬를 원래 크기로 입힌다.
 * 조각마다 어느 단계에서 언제 붙는지를 알고 있어서 건조 중인 모습도 같은 데이터로 그린다.
 */
public final class HullMesh {
    enum Mat { PLANKS, LOG, STRIPPED, DARK, GLASS, PORT, ROPE, SAIL }

    /** order는 그 단계 안에서 붙는 순서 0..1, sail은 돛의 몇 번째 단(0 = 돛이 아님, 5 = 접힌 돛) */
    record Quad(float[] xyz, float nx, float ny, float nz, float u0, float v0, float u1, float v1, Mat mat, Stage stage, float order, int sail) {}

    private static final int KEEL = 1, FRAME = 2, PLANK = 3, DECK = 4;
    private static final float S = 0.5F;

    /** 완성된 배: 가려진 면을 모두 뺐다 */
    public final List<Quad> finished;
    /** 건조 중인 배: 나중에 붙을 조각에 가려질 면도 들어 있다 */
    public final List<Quad> building;
    public final float top;

    private final HullDesign d;
    private final int nx, ny, nz;
    private final byte[] kind;
    private final byte[] mat;
    private final float baseY;

    public HullMesh(HullDesign design) {
        d = design;
        nx = Math.round(d.length / S) + 8;
        baseY = -d.draft - 1;
        ny = Math.round((d.sternDeck + 2 - baseY) / S) + 2;
        nz = Math.round(d.beam / S) + 4;
        if (nz % 2 != 0) throw new IllegalStateException("beam");
        kind = new byte[nx * ny * nz];
        mat = new byte[nx * ny * nz];
        fill();

        List<Quad> rig = new ArrayList<>();
        rigging(rig);
        finished = new ArrayList<>();
        building = new ArrayList<>();
        voxels(finished, false);
        voxels(building, true);
        finished.addAll(rig);
        building.addAll(rig);
        top = d.topOf(Stage.MAST);
    }

    private int at(int i, int j, int k) {
        return (i * ny + j) * nz + k;
    }

    private float vOf(int i) {
        return (i - nx / 2 + 0.5F) * S;
    }

    private float yOf(int j) {
        return baseY + (j + 0.5F) * S;
    }

    private float hOf(int k) {
        return (k - nz / 2 + 0.5F) * S;
    }

    private boolean inside(int i, int j, int k) {
        float v = vOf(i), y = yOf(j);
        if (y < -d.draft || y > d.deckAt(v) + 1) return false;
        float half = d.halfWidth(v, y);
        // 뱃머리 끝이 조각보다 얇아져도 이물대까지 이어지게 한다
        return half > 0 && Math.abs(hOf(k)) <= Math.max(half, S * 0.6F);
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
                    boolean deckLayer = !aboveDeck && y + S > deckHere;
                    float before = d.deckAt(vOf(i - 1)), after = d.deckAt(vOf(i + 1));
                    boolean bulkhead = y < deckHere && (y > before || y > after);
                    if (shell) {
                        Mat m = Mat.PLANKS;
                        if (y < 0) m = Mat.DARK;
                        else if (y < S || Math.abs(y - (d.deck - 0.25F)) < 0.2F) m = Mat.DARK;
                        else if (gunport(v, y)) m = Mat.PORT;
                        if (aboveDeck && y + S > deckHere + 1) m = Mat.STRIPPED;
                        // 고물 창문
                        if (i > 0 && !inside(i - 1, j, k) && v < -d.length / 2 + 1.5F && y > d.deck - 1.5F && y < d.sternDeck - 0.5F
                                && Math.floorMod(k, 4) < 2 && Math.abs(hOf(k)) < d.halfWidth(v, y) - 0.6F && ((int) Math.floor(y * 2)) % 3 != 0) m = Mat.GLASS;
                        set(i, j, k, aboveDeck ? DECK : PLANK, m);
                    } else if (deckLayer) {
                        set(i, j, k, DECK, Mat.PLANKS);
                    } else if (bulkhead) {
                        boolean door = Math.abs(hOf(k)) < 0.6F && y < d.deck + 2;
                        set(i, j, k, DECK, door ? Mat.DARK : Math.floorMod(k, 6) < 2 && y > d.deck + 0.9F && y < d.deck + 2 ? Mat.GLASS : Mat.STRIPPED);
                    } else if (!aboveDeck && i % 4 == 0 && y < d.deck - 0.4F) {
                        // 늑골: 외판 바로 안쪽
                        boolean nearShell = !inside(i, j, k + 2) || !inside(i, j, k - 2) || !inside(i, j - 2, k);
                        if (nearShell) set(i, j, k, FRAME, Mat.STRIPPED);
                    }
                }
            }
        }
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

    /** 갑판 아래 포문. 갑판 위의 포와 엇갈리게 한 줄로 늘어선다. */
    private boolean gunport(float v, float y) {
        if (y < d.deck - 1.5F || y > d.deck - 0.5F) return false;
        for (int g = 0; g + 1 < d.gunsPerSide; g++) {
            if (Math.abs(v - (d.gunV(g) + d.gunV(g + 1)) / 2) < 0.5F) return true;
        }
        return false;
    }

    private static Stage stageOf(int kind) {
        return switch (kind) {
            case KEEL -> Stage.KEEL;
            case FRAME -> Stage.FRAME;
            case PLANK -> Stage.PLANKING;
            default -> Stage.DECK;
        };
    }

    private float orderOf(int kind, int i, int j) {
        float along = Mth.clamp((vOf(i) + d.length / 2) / d.length, 0, 1);
        if (kind == PLANK) return Mth.clamp((yOf(j) + d.draft) / (d.deckAt(vOf(i)) + d.draft + 0.5F), 0, 0.99F);
        return along;
    }

    private static final int[][] DIRS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    private void voxels(List<Quad> out, boolean construction) {
        // 같은 면에서 한 블록(조각 2x2)이 모두 같으면 한 장으로 합친다
        for (int dir = 0; dir < 6; dir++) {
            int[] n = DIRS[dir];
            for (int i = 0; i < nx; i++) {
                for (int j = 0; j < ny; j++) {
                    for (int k = 0; k < nz; k++) {
                        if (!faceVisible(i, j, k, n, construction)) continue;
                        // 면 위의 두 축
                        int[] a = n[0] != 0 ? new int[]{0, 0, 1} : new int[]{1, 0, 0};
                        int[] b = n[1] != 0 ? new int[]{0, 0, 1} : new int[]{0, 1, 0};
                        int ca = a[0] * i + a[2] * k, cb = b[1] * j + b[2] * k;
                        boolean evenA = ca % 2 == 0, evenB = cb % 2 == 0;
                        int bi = i - (evenA ? 0 : a[0]) , bj = j - (evenB ? 0 : b[1]), bk = k - (evenA ? 0 : a[2]) - (evenB ? 0 : b[2]);
                        boolean whole = same(bi, bj, bk, a, b, n, construction);
                        if (whole && !(evenA && evenB)) continue;
                        emit(out, i, j, k, n, a, b, whole ? 2 : 1, evenA ? 0 : 0.5F, evenB ? 0 : 0.5F);
                    }
                }
            }
        }
    }

    private boolean same(int i, int j, int k, int[] a, int[] b, int[] n, boolean construction) {
        if (i < 0 || j < 0 || k < 0 || i + a[0] >= nx || j + b[1] >= ny || k + a[2] + b[2] >= nz) return false;
        int first = at(i, j, k);
        for (int p = 0; p < 2; p++) {
            for (int q = 0; q < 2; q++) {
                int x = i + a[0] * p, y = j + b[1] * q, z = k + a[2] * p + b[2] * q;
                int idx = at(x, y, z);
                if (kind[idx] != kind[first] || mat[idx] != mat[first] || !faceVisible(x, y, z, n, construction)) return false;
            }
        }
        return true;
    }

    private boolean faceVisible(int i, int j, int k, int[] n, boolean construction) {
        int self = kind[at(i, j, k)];
        if (self == 0 || !construction && self == FRAME) return false;
        int x = i + n[0], y = j + n[1], z = k + n[2];
        if (x < 0 || y < 0 || z < 0 || x >= nx || y >= ny || z >= nz) return true;
        int other = kind[at(x, y, z)];
        if (other == 0) {
            // 완성된 배에서 갑판 아래 빈 곳을 향한 면은 보이지 않는다
            return construction || !(inside(x, y, z) && yOf(y) < d.deckAt(vOf(x)) - 0.01F);
        }
        if (!construction) return other == FRAME && self != PLANK && self != DECK;
        return other > self;
    }

    private void emit(List<Quad> out, int i, int j, int k, int[] n, int[] a, int[] b, int size, float fa, float fb) {
        float x = vOf(i) - S / 2, y = yOf(j) - S / 2, z = hOf(k) - S / 2;
        float ox = x + (n[0] > 0 ? S : 0), oy = y + (n[1] > 0 ? S : 0), oz = z + (n[2] > 0 ? S : 0);
        float len = S * size;
        float[] p = new float[12];
        int[][] corners = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
        for (int c = 0; c < 4; c++) {
            float da = corners[c][0] * len, db = corners[c][1] * len;
            p[c * 3] = ox + a[0] * da;
            p[c * 3 + 1] = oy + b[1] * db;
            p[c * 3 + 2] = oz + a[2] * da + b[2] * db;
        }
        int index = at(i, j, k);
        float u0 = fa, v1 = 1 - fb;
        out.add(new Quad(p, n[0], n[1], n[2], u0, v1, u0 + len, v1 - len, Mat.values()[mat[index]], stageOf(kind[index]), orderOf(kind[index], i, j), 0));
    }

    /* ---------- 돛대, 활대, 돛, 밧줄 ---------- */

    private void rigging(List<Quad> out) {
        for (HullDesign.Mast mast : d.masts) {
            float base = d.deckAt(mast.v()) - 0.5F;
            float mid = Mth.lerp(0.6F, base, mast.top());
            box(out, mast.v() - 0.5F, base, -0.5F, mast.v() + 0.5F, mid, 0.5F, Mat.STRIPPED, Stage.MAST, 0, 0);
            box(out, mast.v() - 0.3F, mid, -0.3F, mast.v() + 0.3F, mast.top(), 0.3F, Mat.STRIPPED, Stage.MAST, 0.45F, 0);
            // 망루
            box(out, mast.v() - 1.2F, mid - 0.25F, -1.2F, mast.v() + 1.2F, mid, 1.2F, Mat.PLANKS, Stage.MAST, 0.5F, 0);
            for (int y = 0; y < mast.yardHeights().length; y++) {
                float height = mast.yardHeights()[y], half = mast.yardHalfWidths()[y];
                float x = mast.v() + 0.7F;
                box(out, x - 0.2F, height - 0.2F, -half, x + 0.2F, height + 0.2F, half, Mat.LOG, Stage.MAST, 0.6F + 0.15F * y, 0);
                float bottom = y == 0 ? d.deckAt(mast.v()) + 3.2F : mast.yardHeights()[y - 1] + 0.6F;
                sail(out, x + 0.25F, height - 0.2F, bottom, half - 0.4F, y);
            }
            shrouds(out, mast, mid);
        }
        // 이물 사장과 앞쪽 버팀줄
        HullDesign.Mast front = d.masts.get(0);
        float bow = d.length / 2, len = d.length * 0.17F;
        rope(out, bow - 2.5F, d.foreDeck + 0.3F, 0, bow + len, d.foreDeck + len * 0.45F, 0, 0.35F, Mat.STRIPPED, Stage.MAST, 0.85F);
        rope(out, bow + len - 0.5F, d.foreDeck + len * 0.43F, 0, front.v(), front.top() - 1, 0, 0.09F, Mat.ROPE, Stage.RIGGING, 0.1F);
        for (int m = 0; m + 1 < d.masts.size(); m++) {
            HullDesign.Mast a = d.masts.get(m), b = d.masts.get(m + 1);
            rope(out, a.v() - 0.5F, d.deckAt(a.v()) + 1, 0, b.v(), b.top() - 1.5F, 0, 0.09F, Mat.ROPE, Stage.RIGGING, 0.2F);
        }
    }

    private void shrouds(List<Quad> out, HullDesign.Mast mast, float mid) {
        float rail = d.deckAt(mast.v()) + 1, half = d.halfWidth(mast.v() - 1.5F, d.deck) - 0.2F;
        int count = d.beam > 10 ? 5 : 4;
        for (int side = -1; side <= 1; side += 2) {
            for (int r = 0; r < count; r++) {
                float foot = mast.v() - 0.4F - r * 0.75F;
                rope(out, foot, rail, side * half, mast.v() - 0.1F, mid, side * 0.9F, 0.08F, Mat.ROPE, Stage.RIGGING, 0.05F + 0.05F * r);
            }
            // 줄사다리의 가로줄
            for (float t = 0.08F; t < 0.92F; t += 0.9F / (mid - rail)) {
                float y = Mth.lerp(t, rail, mid), h = side * Mth.lerp(t, half, 0.9F);
                float from = Mth.lerp(t, mast.v() - 0.4F, mast.v() - 0.1F), to = Mth.lerp(t, mast.v() - 0.4F - (count - 1) * 0.75F, mast.v() - 0.1F);
                if (from - to > 0.3F) rope(out, from, y, h, to, y, h, 0.05F, Mat.ROPE, Stage.RIGGING, 0.3F);
            }
        }
    }

    /** 가로돛. 위에서부터 네 단으로 나눠 돛을 편 만큼만 보이고, 바람을 안은 것처럼 앞으로 부푼다. */
    private void sail(List<Quad> out, float x, float top, float bottom, float half, int tier) {
        int rows = Math.max(4, Math.round(top - bottom));
        float rowHeight = (top - bottom) / rows;
        int columns = Math.max(2, Math.round(half * 2));
        float columnWidth = half * 2 / columns;
        for (int r = 0; r < rows; r++) {
            int strip = 1 + r * 4 / rows;
            for (int c = 0; c < columns; c++) {
                float h0 = -half + c * columnWidth, h1 = h0 + columnWidth;
                float y0 = top - r * rowHeight, y1 = y0 - rowHeight;
                float[] p = {
                        x + belly(r / (float) rows, h0 / half, half), y0, h0,
                        x + belly(r / (float) rows, h1 / half, half), y0, h1,
                        x + belly((r + 1) / (float) rows, h1 / half, half), y1, h1,
                        x + belly((r + 1) / (float) rows, h0 / half, half), y1, h0};
                out.add(new Quad(p, 1, 0, 0, 0, 0, 1, 1, Mat.SAIL, Stage.RIGGING, 0.4F + 0.2F * tier + 0.3F * r / rows, strip));
            }
        }
        // 접은 돛
        box(out, x - 0.1F, top - 0.75F, -half, x + 0.55F, top - 0.05F, half, Mat.SAIL, Stage.RIGGING, 0.4F, 5);
    }

    private static float belly(float down, float side, float half) {
        return half * 0.28F * Mth.sin(down * Mth.PI * 0.85F) * (1 - side * side * 0.75F);
    }

    /** 무늬가 늘어나지 않게 한 블록씩 끊어 그리는 상자 */
    private static void box(List<Quad> out, float x0, float y0, float z0, float x1, float y1, float z1, Mat m, Stage stage, float order, int sail) {
        for (int[] n : DIRS) {
            float aFrom = n[0] != 0 ? z0 : x0, aTo = n[0] != 0 ? z1 : x1;
            float bFrom = n[1] != 0 ? z0 : y0, bTo = n[1] != 0 ? z1 : y1;
            for (float a = aFrom; a < aTo - 1.0E-3F; a += 1) {
                for (float b = bFrom; b < bTo - 1.0E-3F; b += 1) {
                    float a1 = Math.min(a + 1, aTo), b1 = Math.min(b + 1, bTo);
                    float[] p = new float[12];
                    float[][] corners = {{a, b}, {a1, b}, {a1, b1}, {a, b1}};
                    for (int c = 0; c < 4; c++) {
                        float ca = corners[c][0], cb = corners[c][1];
                        p[c * 3] = n[0] > 0 ? x1 : n[0] < 0 ? x0 : ca;
                        p[c * 3 + 1] = n[1] > 0 ? y1 : n[1] < 0 ? y0 : cb;
                        p[c * 3 + 2] = n[2] > 0 ? z1 : n[2] < 0 ? z0 : n[0] != 0 ? ca : cb;
                    }
                    float grow = stage == Stage.MAST && order < 0.5F ? (b - bFrom) / Math.max(1, bTo - bFrom) * 0.4F : 0;
                    out.add(new Quad(p, n[0], n[1], n[2], 0, 1, a1 - a, 1 - (b1 - b), m, stage, order + grow, sail));
                }
            }
        }
    }

    /** 두 점을 잇는 가는 네모 막대 */
    private static void rope(List<Quad> out, float ax, float ay, float az, float bx, float by, float bz, float thick, Mat m, Stage stage, float order) {
        float dx = bx - ax, dy = by - ay, dz = bz - az;
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        dx /= len;
        dy /= len;
        dz /= len;
        // 막대에 수직인 두 방향
        float px = -dy, py = dx, pz = 0;
        float pl = Mth.sqrt(px * px + py * py);
        if (pl < 1.0E-3F) {
            px = 0;
            py = 1;
        } else {
            px /= pl;
            py /= pl;
        }
        float qx = dy * pz - dz * py, qy = dz * px - dx * pz, qz = dx * py - dy * px;
        float t = thick / 2;
        for (float s = 0; s < len; s += 1) {
            float e = Math.min(s + 1, len);
            for (int f = 0; f < 4; f++) {
                // 네 모서리를 돌며 이웃한 두 모서리 사이의 면을 만든다
                float[] c1 = {f == 0 || f == 3 ? t : -t, f < 2 ? t : -t};
                int g = (f + 1) % 4;
                float[] c2 = {g == 0 || g == 3 ? t : -t, g < 2 ? t : -t};
                float[] p = {
                        ax + dx * s + px * c1[0] + qx * c1[1], ay + dy * s + py * c1[0] + qy * c1[1], az + dz * s + pz * c1[0] + qz * c1[1],
                        ax + dx * e + px * c1[0] + qx * c1[1], ay + dy * e + py * c1[0] + qy * c1[1], az + dz * e + pz * c1[0] + qz * c1[1],
                        ax + dx * e + px * c2[0] + qx * c2[1], ay + dy * e + py * c2[0] + qy * c2[1], az + dz * e + pz * c2[0] + qz * c2[1],
                        ax + dx * s + px * c2[0] + qx * c2[1], ay + dy * s + py * c2[0] + qy * c2[1], az + dz * s + pz * c2[0] + qz * c2[1]};
                float mx = (c1[0] + c2[0]) / thick, mq = (c1[1] + c2[1]) / thick;
                out.add(new Quad(p, px * mx + qx * mq, py * mx + qy * mq, pz * mx + qz * mq, 0, 0, Math.min(1, e - s), Math.min(1, thick), m, stage, order, 0));
            }
        }
    }

    /* ---------- 그리기 ---------- */

    /** 재질마다 쓸 무늬. 나무 종류와 돛 색에 따라 바뀐다. */
    /** hull과 paint는 외판의 무늬와 색. 칠하지 않았으면 판자 무늬와 흰색(-1)이다. */
    public record Skin(TextureAtlasSprite planks, TextureAtlasSprite log, TextureAtlasSprite stripped, TextureAtlasSprite dark, TextureAtlasSprite glass, TextureAtlasSprite port, TextureAtlasSprite rope, TextureAtlasSprite sail,
                       TextureAtlasSprite hull, int paint) {
        TextureAtlasSprite of(Mat m) {
            return switch (m) {
                case PLANKS -> planks;
                case LOG -> log;
                case STRIPPED -> stripped;
                case DARK -> dark;
                case GLASS -> glass;
                case PORT -> port;
                case ROPE -> rope;
                case SAIL -> sail;
            };
        }
    }

    /** @param sailState 0 = 접음, 1~4 = 편 정도, -1 = 돛 없음. torn이면 군데군데 찢긴다. */
    public void renderFinished(PoseStack.Pose pose, VertexConsumer out, Skin skin, int light, int sailState, boolean torn) {
        int n = 0;
        for (Quad q : finished) {
            n++;
            if (q.sail != 0) {
                if (sailState < 0 || (sailState == 0) != (q.sail == 5) || q.sail != 5 && q.sail > sailState) continue;
                if (torn && q.sail != 5 && (n * 7919) % 5 == 0) continue;
            }
            put(pose, out, q, skin, light);
        }
    }

    /** @param sites 지금 단계에서 자리마다 지어진 정도 */
    public void renderBuilding(PoseStack.Pose pose, VertexConsumer out, Skin skin, int light, int stage, float[] sites, SiteLayout layout) {
        boolean inOrder = stage == Stage.PLANKING.ordinal() || stage >= Stage.MAST.ordinal();
        for (Quad q : building) {
            int s = q.stage.ordinal();
            if (s > stage) continue;
            if (s == stage) {
                float v = (q.xyz[0] + q.xyz[6]) / 2, h = (q.xyz[2] + q.xyz[8]) / 2;
                // 외판은 아래에서 위로, 돛대와 돛은 정해진 순서로, 나머지는 앞뒤로 자란다
                if ((inOrder ? Math.min(q.order, 0.99F) : layout.along(v)) >= sites[layout.siteAt(q.stage, v, h)]) continue;
            }
            // 짓는 동안 돛은 접어 둔다
            if (q.sail != 0 && q.sail != 5) continue;
            put(pose, out, q, skin, light);
        }
    }

    private static void put(PoseStack.Pose pose, VertexConsumer out, Quad q, Skin skin, int light) {
        boolean painted = q.mat == Mat.PLANKS && q.stage == Stage.PLANKING;
        TextureAtlasSprite sprite = painted ? skin.hull : skin.of(q.mat);
        int color = painted ? skin.paint : -1;
        float[] p = q.xyz;
        for (int c = 0; c < 4; c++) {
            float u = c == 0 || c == 3 ? q.u0 : q.u1, v = c < 2 ? q.v0 : q.v1;
            out.addVertex(pose, p[c * 3], p[c * 3 + 1], p[c * 3 + 2]).setColor(color)
                    .setUv(sprite.getU(u), sprite.getV(v)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal(pose, q.nx, q.ny, q.nz);
        }
    }
}
