package com.neighborsbear.shipwright.ship;

import com.neighborsbear.shipwright.ship.HullDesign.Mast;

import java.util.List;

public final class Designs {
    /** 전열함: 길이 34, 폭 9. Small Ships 갤리온의 두 배가 넘는다. */
    public static final HullDesign LINE = new HullDesign(34, 9, 2.5F, 4.0F, 1.0F, 2.5F, 6, 8, 6, 2.0F, 1.0F, new float[]{6}, List.of(
            new Mast(10.0F, 22, new float[]{12.5F, 19}, new float[]{6.0F, 4.0F}),
            new Mast(0.5F, 26, new float[]{14.5F, 22.5F}, new float[]{7.0F, 5.0F}),
            new Mast(-12.0F, 19, new float[]{16.5F}, new float[]{4.5F})));

    /** 보물선: 길이 52, 폭 15. 여러 명이 함께 멀리 떠나는 가장 큰 배. */
    public static final HullDesign TREASURE = new HullDesign(52, 15, 3.5F, 4.5F, 1.5F, 3.0F, 9, 12, 9, 2.0F, 1.0F, new float[]{14.5F, 3}, List.of(
            new Mast(19.0F, 26, new float[]{15, 23}, new float[]{7.5F, 5.5F}),
            new Mast(8.0F, 34, new float[]{18, 30}, new float[]{10.0F, 7.0F}),
            new Mast(-4.5F, 36, new float[]{19, 32}, new float[]{10.5F, 7.5F}),
            new Mast(-18.0F, 27, new float[]{17, 24}, new float[]{7.0F, 5.0F})));

    private Designs() {
    }
}
