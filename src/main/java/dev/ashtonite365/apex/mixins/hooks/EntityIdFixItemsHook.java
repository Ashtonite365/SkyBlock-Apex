// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.mixins.hooks;

import com.mojang.datafixers.DataFix;
import com.mojang.datafixers.TypeRewriteRule;
import com.mojang.datafixers.schemas.Schema;
import com.mojang.datafixers.util.Pair;
import java.util.Map;
import net.minecraft.util.datafix.fixes.EntityIdFix;
import net.minecraft.util.datafix.fixes.References;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityIdFix.class)
public abstract class EntityIdFixItemsHook extends DataFix {
	@Shadow @Final private static Map<String, String> ID_MAP;

	protected EntityIdFixItemsHook(Schema output, boolean changesType) {
		super(output, changesType);
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	@Inject(method = "makeRule", at = @At("RETURN"), cancellable = true)
	private void apex$itemAwareRule(CallbackInfoReturnable<TypeRewriteRule> cir) {
		Schema in = getInputSchema(), out = getOutputSchema();
		TypeRewriteRule ids = fixTypeEverywhere("EntityIdFix", in.findChoiceType(References.ENTITY), out.findChoiceType(References.ENTITY),
			ops -> entry -> ((Pair) entry).mapFirst(id -> ID_MAP.getOrDefault(id, (String) id)));
		TypeRewriteRule stacks = convertUnchecked("Fix Type", in.getType(References.ITEM_STACK), out.getType(References.ITEM_STACK));
		cir.setReturnValue(TypeRewriteRule.seq(ids, stacks));
	}
}
