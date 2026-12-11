package dev.ashtonite365.apex.mixins.render.entitytints;

import dev.ashtonite365.apex.events.EntityRenderTintEvent;
import dev.ashtonite365.apex.util.render.TintOverlay;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityRenderState.class) public abstract class EntityRenderStateTint implements EntityRenderTintEvent.HasTintRenderState {
	@Unique int apexTint = -1;
	@Unique TintOverlay apexOverlay;
	@Unique boolean apexTinted;

	@Override public int getApexTint() { return apexTint; }

	@Override
	public void setApexTint(int argb) {
		apexTinted = true;
		apexTint = argb;
	}

	@Override public boolean getApexTintOn() { return apexTinted; }

	@Override public void setApexTintOn(boolean on) { apexTinted = on; }

	@Override public void apexClearTint() { apexOverlay = null; apexTinted = false; }

	@Override public @Nullable TintOverlay getApexOverlay() { return apexOverlay; }

	@Override public void setApexOverlay(@Nullable TintOverlay next) { apexOverlay = next; }
}
