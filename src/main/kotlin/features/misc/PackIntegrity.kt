/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package dev.ashtonite365.apex.features.misc

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile

object PackIntegrity {

	data class Report(val recovered: List<String>, val missing: List<String>, val vanilla: List<String> = emptyList())

	private val IMPORT = Regex("#moj_import\\s*<([^>]+)>")
	private const val MAX_PASSES = 4

	fun resolve(id: String, kind: String, ext: String = ""): String? {
		val ns = id.substringBefore(':', "minecraft")
		var path = if (':' in id) id.substringAfter(':') else id
		if (ext.isNotEmpty() && !path.endsWith(ext)) path += ext
		val rel = "assets/${ns}/${kind}/${path}"
		return if (ns.isNotEmpty() && path.isNotEmpty() && HypixelPackCache.safeEntry(rel)) rel else null
	}

	fun referenced(root: Path): Set<String> {
		val out = sortedSetOf<String>()
		val files = Files.walk(root).use { s -> s.filter { Files.isRegularFile(it) }.map { root.relativize(it).toString().replace('\\', '/') }.toList() }
		for (rel in files) {
			val file = root.resolve(rel)
			when {
				rel.endsWith(".json") -> runCatching { JsonParser.parseString(Files.readString(file)) }.getOrNull()?.let { json ->
					val isFont = rel.split('/').let { it.size > 3 && it[0] == "assets" && it[2] == "font" }
					if (isFont) fontRefs(json, out)
					textureRefs(json, out)
				}
				rel.endsWith(".vsh") || rel.endsWith(".fsh") || rel.endsWith(".glsl") -> {
					val ns = rel.split('/').getOrNull(1) ?: "minecraft"
					for (m in IMPORT.findAll(Files.readString(file))) {
						val id = m.groupValues[1].trim()
						out += resolve(if (':' in id) id else "${ns}:${id}", "shaders/include") ?: id
					}
				}
			}
		}
		return out
	}

	private fun fontRefs(json: JsonElement, out: MutableSet<String>) {
		val providers = (json as? JsonObject)?.getAsJsonArray("providers") ?: return
		for (p in providers) {
			val o = p as? JsonObject ?: continue
			val file = o.get("file")?.takeIf { it.isJsonPrimitive }?.asString
			when (o.get("type")?.takeIf { it.isJsonPrimitive }?.asString) {
				"bitmap" -> if (file != null) out += resolve(file, "textures") ?: file
				"ttf" -> if (file != null) out += resolve(file, "font") ?: file
				"reference" -> o.get("id")?.takeIf { it.isJsonPrimitive }?.asString?.let { out += resolve(it, "font", ".json") ?: it }
				"legacy_unicode" -> o.get("template")?.takeIf { it.isJsonPrimitive }?.asString?.let { out += resolve(it, "textures") ?: it }
			}
		}
	}

	private fun textureRefs(json: JsonElement, out: MutableSet<String>) {
		when {
			json.isJsonObject -> for ((k, v) in json.asJsonObject.entrySet()) {
				if (k == "texture" && v.isJsonPrimitive && v.asJsonPrimitive.isString) out += resolve(v.asString, "textures", ".png") ?: v.asString
				else textureRefs(v, out)
			}
			json.isJsonArray -> json.asJsonArray.forEach { textureRefs(it, out) }
		}
	}

	fun verify(root: Path, zip: Path?): Report {
		val recovered = mutableListOf<String>()
		val vanilla = sortedSetOf<String>()
		var missing = listOf<String>()
		var opened: ZipFile? = null
		try {
			repeat(MAX_PASSES) {
				missing = referenced(root).filter { it !in vanilla && (!it.startsWith("assets/") || !Files.isRegularFile(root.resolve(it))) }
				if (missing.isEmpty()) return Report(recovered, emptyList(), vanilla.toList())
				if (zip == null || !Files.isRegularFile(zip)) return Report(recovered, missing, vanilla.toList())
				val z = opened ?: ZipFile(zip.toFile()).also { opened = it }
				var progress = false
				val still = mutableListOf<String>()
				for (rel in missing) {
					val entry = if (HypixelPackCache.safeEntry(rel)) z.getEntry(rel)?.takeIf { !it.isDirectory } else null
					val target = root.resolve(rel).normalize()
					if (entry != null && target.startsWith(root)) {
						HypixelPackCache.atomicWrite(target, z.getInputStream(entry).use { it.readAllBytes() })
						recovered += rel; progress = true
					} else if (rel.startsWith("assets/minecraft/")) vanilla += rel
					else still += rel
				}
				missing = still
				if (!progress) return Report(recovered, still, vanilla.toList())
			}
		} finally { opened?.close() }
		return Report(recovered, missing, vanilla.toList())
	}
}

class PackIncomplete(val report: PackIntegrity.Report) : java.io.IOException(
	"downloaded pack is missing ${report.missing.size} file(s) its fonts/shaders reference: " +
		report.missing.take(6).joinToString(", ") + if (report.missing.size > 6) ", ..." else ""
)
