package com.idoe.mosaic.mixin;

import java.util.UUID;

import com.idoe.mosaic.EntityId;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import net.minecraft.client.renderer.entity.state.EntityRenderState;

@Mixin(EntityRenderState.class)
public class EntityRenderStateMixin implements EntityId {
	@Unique
	private UUID entityMosaic$id;

	@Override
	public UUID entityMosaic$id() {
		return entityMosaic$id;
	}

	@Override
	public void entityMosaic$setId(UUID id) {
		entityMosaic$id = id;
	}
}
