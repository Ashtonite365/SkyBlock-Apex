// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.test

import org.junit.jupiter.api.Test
import org.spongepowered.asm.mixin.MixinEnvironment

class MixinAuditTest {
	@Test fun everyMixinApplies() {
		MixinEnvironment.getCurrentEnvironment().run {
			setOption(MixinEnvironment.Option.DEBUG_INJECTORS, true)
			audit()
		}
	}
}
