// SPDX-License-Identifier: GPL-3.0-or-later
package dev.ashtonite365.apex.events

import org.apache.commons.lang3.reflect.TypeUtils
import dev.ashtonite365.apex.Apex
import dev.ashtonite365.apex.hooks.HookRegistry
import dev.ashtonite365.apex.features.debug.ApexWorkTimer
import dev.ashtonite365.apex.util.Faults
import dev.ashtonite365.apex.util.Client

open class ApexEventBus<T : ApexEvent> {

	val eventType = TypeUtils.getTypeArguments(this.javaClass, ApexEventBus::class.java)!!.values.single()

	data class Handler<T>(val invocation: (T) -> Unit, val receivesCancelled: Boolean,
		var knownErrors: MutableSet<Class<*>> = mutableSetOf(), val label: String)

	@Volatile
	private var current: Array<Handler<T>?> = NONE.unsafeCast()

	private val hookId: Int = (eventType as? Class<*>)?.let { HookRegistry.hookForEvent(it) } ?: -1

	val handlers: List<Handler<T>> get() = current.map { it!! }

	val hasHandlers: Boolean get() = current.isNotEmpty()

	init { allEventBuses += this }

	fun subscribe(label: String, handle: (T) -> Unit): Handler<T> = subscribe(false, label, handle)

	fun subscribe(receivesCancelled: Boolean, label: String, handle: (T) -> Unit): Handler<T> =
		resubscribe(Handler(handle, receivesCancelled, label = label))

	@Synchronized
	fun resubscribe(handler: Handler<T>): Handler<T> {
		val now = current
		if (now.none { it === handler }) {
			current = now.copyOf(now.size + 1).also { it[now.size] = handler }
			if (hookId >= 0) HookRegistry.acquire(hookId, moduleOf(handler))
		}
		return handler
	}

	@Synchronized
	fun unsubscribe(handler: Handler<T>): Boolean {
		val now = current
		val at = now.indexOfFirst { it === handler }
		if (at < 0) return false
		current = if (now.size == 1) NONE.unsafeCast() else arrayOfNulls<Handler<T>>(now.size - 1).also { next ->
			System.arraycopy(now, 0, next, 0, at)
			System.arraycopy(now, at + 1, next, at, now.size - at - 1)
		}
		if (hookId >= 0) HookRegistry.release(hookId, moduleOf(handler))
		return true
	}

	fun publish(event: T): T {
		val snapshot = current
		val n = snapshot.size
		if (n == 0) return event

		if (ApexWorkTimer.armed) return publishTimed(snapshot, n, event)
		if (event is ApexEvent.Cancellable) return publishVetoable(snapshot, n, event)
		var i = 0
		while (i < n) {
			val listener = snapshot[i++]!!
			try {
				listener.invocation(event)
			} catch (problem: Exception) {
				report(listener, event, problem)
			}
		}
		return event
	}

	private fun publishVetoable(snapshot: Array<Handler<T>?>, n: Int, event: T): T {
		val vetoable = event as ApexEvent.Cancellable
		var i = 0
		while (i < n) {
			val listener = snapshot[i++]!!
			if (!listener.receivesCancelled && vetoable.cancelled) continue
			try {
				listener.invocation(event)
			} catch (problem: Exception) {
				report(listener, event, problem)
			}
		}
		return event
	}

	private fun publishTimed(snapshot: Array<Handler<T>?>, n: Int, event: T): T {
		val vetoable = event as? ApexEvent.Cancellable
		var i = 0
		while (i < n) {
			val listener = snapshot[i++]!!
			if (vetoable != null && !listener.receivesCancelled && vetoable.cancelled) continue
			try {
				timed(listener, event)
			} catch (problem: Exception) {
				report(listener, event, problem)
			}
		}
		return event
	}

	private fun timed(listener: Handler<T>, event: T) {
		val start = System.nanoTime()
		try {
			listener.invocation(event)
		} finally {
			ApexWorkTimer.add(listener.label, System.nanoTime() - start)
		}
	}

	private fun report(listener: Handler<T>, event: T, problem: Exception) {
		if (listener.knownErrors.add(problem.javaClass) || Apex.DEBUG)
			Faults.reportFault("Event listener $listener failed while handling $event", problem)
	}

	fun publishSync(event: T): Unit = Client.onClientThread { publish(event) }

	companion object Registry {

		private fun moduleOf(handler: Handler<*>): String = handler.label.substringBefore(':')

		private val NONE = arrayOfNulls<Handler<*>>(0)

		@Suppress("UNCHECKED_CAST")
		private fun <X> Array<Handler<*>?>.unsafeCast(): Array<Handler<X>?> = this as Array<Handler<X>?>

		val allEventBuses: MutableList<ApexEventBus<*>> = ArrayList()
	}
}
