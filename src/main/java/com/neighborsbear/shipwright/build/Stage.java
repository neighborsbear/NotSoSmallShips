package com.neighborsbear.shipwright.build;

import net.minecraft.network.chat.Component;

/** 배를 짓는 순서. 앞 단계가 끝나야 다음 단계로 넘어간다. */
public enum Stage {
    /** 용골: 배의 등뼈 */
    KEEL(0.10F),
    /** 늑골: 배의 갈비뼈 */
    FRAME(0.20F),
    /** 외판: 물이 새지 않게 겉을 두른다 */
    PLANKING(0.30F),
    /** 갑판과 난간 */
    DECK(0.20F),
    /** 돛대와 활대 */
    MAST(0.10F),
    /** 밧줄과 돛 */
    RIGGING(0.10F);

    /** 전체 작업량 가운데 이 단계가 차지하는 몫 */
    public final float workShare;

    Stage(float workShare) {
        this.workShare = workShare;
    }

    public Component title() {
        return Component.translatable("stage.shipwright." + name().toLowerCase(java.util.Locale.ROOT));
    }

    public static Stage byIndex(int index) {
        return values()[Math.clamp(index, 0, values().length - 1)];
    }
}
