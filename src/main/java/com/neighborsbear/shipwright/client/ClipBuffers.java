package com.neighborsbear.shipwright.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/** 정해진 높이 위를 잘라 내고 그린다. 다른 모드의 배 모델도 아래에서부터 지어지는 것처럼 보인다. */
final class ClipBuffers implements MultiBufferSource {
    private final MultiBufferSource parent;
    private final float maxY;

    ClipBuffers(MultiBufferSource parent, float maxY) {
        this.parent = parent;
        this.maxY = maxY;
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        return new Clip(parent.getBuffer(type), maxY);
    }

    private static final class Vertex {
        float x, y, z, u, v, nx, ny, nz;
        int r = 255, g = 255, b = 255, a = 255, u1, v1 = 10, u2, v2;

        Vertex mix(Vertex o, float t) {
            Vertex m = new Vertex();
            m.x = x + (o.x - x) * t;
            m.y = y + (o.y - y) * t;
            m.z = z + (o.z - z) * t;
            m.u = u + (o.u - u) * t;
            m.v = v + (o.v - v) * t;
            m.nx = nx;
            m.ny = ny;
            m.nz = nz;
            m.r = r;
            m.g = g;
            m.b = b;
            m.a = a;
            m.u1 = u1;
            m.v1 = v1;
            m.u2 = u2;
            m.v2 = v2;
            return m;
        }
    }

    private static final class Clip implements VertexConsumer {
        private final VertexConsumer out;
        private final float maxY;
        private final Vertex[] quad = new Vertex[4];
        private int count;

        Clip(VertexConsumer out, float maxY) {
            this.out = out;
            this.maxY = maxY;
        }

        private Vertex now() {
            return quad[count - 1];
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (count == 4) count = 0;
            Vertex vertex = new Vertex();
            vertex.x = x;
            vertex.y = y;
            vertex.z = z;
            quad[count++] = vertex;
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            now().r = r;
            now().g = g;
            now().b = b;
            now().a = a;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            now().u = u;
            now().v = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            now().u1 = u;
            now().v1 = v;
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            now().u2 = u;
            now().v2 = v;
            return this;
        }

        /** 법선이 꼭짓점의 마지막 값이다. 네 번째 꼭짓점까지 모이면 잘라서 내보낸다. */
        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            now().nx = x;
            now().ny = y;
            now().nz = z;
            if (count == 4) flush();
            return this;
        }

        private void flush() {
            Vertex[] kept = new Vertex[6];
            int n = 0;
            for (int i = 0; i < 4; i++) {
                Vertex a = quad[i], b = quad[(i + 1) % 4];
                if (a.y <= maxY) kept[n++] = a;
                if (a.y <= maxY != b.y <= maxY) kept[n++] = a.mix(b, (maxY - a.y) / (b.y - a.y));
            }
            // 3~5각형을 사각형 두 장까지로 나눈다. 남는 꼭짓점은 겹쳐서 채운다.
            if (n < 3) return;
            put(kept[0]);
            put(kept[1]);
            put(kept[2]);
            put(kept[Math.min(3, n - 1)]);
            if (n == 5) {
                put(kept[0]);
                put(kept[3]);
                put(kept[4]);
                put(kept[4]);
            }
        }

        private void put(Vertex w) {
            out.addVertex(w.x, w.y, w.z).setColor(w.r, w.g, w.b, w.a).setUv(w.u, w.v).setUv1(w.u1, w.v1).setUv2(w.u2, w.v2).setNormal(w.nx, w.ny, w.nz);
        }
    }
}
