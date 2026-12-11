// SPDX-FileCopyrightText: 2026 Ashtonite365
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.keybindings;

import com.mojang.blaze3d.platform.InputConstants;

public final class KeyCodeGuard {
	public static final int SCANCODES = 512;

	private KeyCodeGuard() {}

	public static boolean inRange(int scancode) {
		return Integer.compareUnsigned(scancode - 1, SCANCODES - 1) < 0;
	}

	public static InputConstants.Key clean(InputConstants.Key key) {
		if (key == null) return InputConstants.UNKNOWN;
		int v = key.getValue();
		InputConstants.Type t = key.getType();
		boolean bad = t == InputConstants.Type.KEYBOARD ? !inRange(v) : t == InputConstants.Type.MOUSE && v < 0;
		return bad ? InputConstants.UNKNOWN : key;
	}
}
