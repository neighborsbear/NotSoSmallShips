package com.neighborsbear.shipwright.client;

import com.talhanation.smallships.client.model.ShipModel;
import com.talhanation.smallships.client.renderer.entity.ShipRenderer;
import com.talhanation.smallships.world.entity.ship.Ship;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.vehicle.Boat;

import java.util.List;
import java.util.Map;

/** Small Ships에는 빈 모델을 넘기고 선체는 직접 그리는 배 */
abstract class OwnHullRenderer<T extends Ship> extends ShipRenderer<T> {
    OwnHullRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0;
    }

    @Override
    protected ShipModel<T> createBoatModel(EntityRendererProvider.Context context, Boat.Type type) {
        return new EmptyModel<>();
    }

    private static final class EmptyModel<T extends Ship> extends ShipModel<T> {
        private final ModelPart root = new ModelPart(List.of(), Map.of());

        @Override
        public ModelPart root() {
            return root;
        }

        @Override
        public void setupAnim(T entity, float a, float b, float c, float d, float e) {
        }
    }
}
