package com.neighborsbear.shipwright.client;

import com.neighborsbear.shipwright.ship.HullDesign;

import java.util.IdentityHashMap;
import java.util.Map;

final class Meshes {
    private static final Map<HullDesign, HullMesh> CACHE = new IdentityHashMap<>();

    static HullMesh get(HullDesign design) {
        return CACHE.computeIfAbsent(design, HullMesh::new);
    }

    private Meshes() {
    }
}
