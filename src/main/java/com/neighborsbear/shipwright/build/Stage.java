package com.neighborsbear.shipwright.build;

import net.minecraft.network.chat.Component;

/** 배를 짓는 순서. 앞 단계가 끝나야 다음 단계로 넘어간다. */
public enum Stage {
    /** 용골: 배의 등뼈 */
    KEEL,
    /** 늑골: 배의 갈비뼈 */
    FRAME,
    /** 외판: 물이 새지 않게 겉을 두른다 */
    PLANKING,
    /** 갑판과 난간 */
    DECK,
    /** 돛대와 활대 */
    MAST,
    /** 밧줄과 돛 */
    RIGGING;

    public Component title() {
        return Component.translatable("stage.shipwright." + name().toLowerCase(java.util.Locale.ROOT));
    }

    public static Stage byIndex(int index) {
        return values()[Math.clamp(index, 0, values().length - 1)];
    }
}
