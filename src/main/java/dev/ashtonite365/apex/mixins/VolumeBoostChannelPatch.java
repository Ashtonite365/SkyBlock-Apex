/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package dev.ashtonite365.apex.mixins;

import com.mojang.blaze3d.audio.Channel;
import dev.ashtonite365.apex.features.misc.MiscExtras;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import org.lwjgl.openal.AL10;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Channel.class)
public class VolumeBoostChannelPatch {
	@Shadow @Final private int source;

	@ModifyVariable(method = "setVolume", at = @At("HEAD"), argsOnly = true)
	private float onSetVolume(float volume) {
		float safe = MiscExtras.safeGain(volume);
		AL10.alSourcef(this.source, AL10.AL_MAX_GAIN, Math.max(1f, safe));
		return safe;
	}
}
