// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.init;

import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import org.spongepowered.asm.mixin.MixinEnvironment;

public final class AuditMixinsOnLaunch implements PreLaunchEntrypoint {
	@Override
	public void onPreLaunch() {
		if (!Boolean.getBoolean("apex.mixinAudit")) return;
		int exit;
		try {
			MixinEnvironment.getCurrentEnvironment().audit();
			System.out.println("APEX_MIXIN_AUDIT: OK");
			exit = 0;
		} catch (Throwable failure) {
			failure.printStackTrace();
			System.out.println("APEX_MIXIN_AUDIT: FAILED " + failure);
			exit = 1;
		}
		Runtime.getRuntime().halt(exit);
	}
}
