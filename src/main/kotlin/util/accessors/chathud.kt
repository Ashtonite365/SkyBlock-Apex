// SPDX-License-Identifier: GPL-3.0-or-later

package dev.ashtonite365.apex.util.accessors

import net.minecraft.client.gui.components.ChatComponent
import net.minecraft.client.multiplayer.chat.GuiMessage
import dev.ashtonite365.apex.mixins.access.ChatComponentAccess

val ChatComponent.messages: MutableList<GuiMessage> get() = ChatComponentAccess::class.java.cast(this).apexAllMessages
