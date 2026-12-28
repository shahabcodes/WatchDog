package com.shahaabapps.core.ui.text

import java.io.File

/**
 * English text for plain unit tests, where there is no Android to read
 * `strings.xml`. It reads the same files the apps are built from, so a test
 * sees the words a person would. Never used on a phone: [AppText.install]
 * always runs first there.
 */
internal object JvmStrings {
    private val rClasses = listOf(
        "com.shahaabapps.watchdog.R\$string" to "parent-app",
        "com.shahaabapps.shield.R\$string" to "child-app",
        "com.shahaabapps.core.ui.R\$string" to "core/ui",
    )

    private val byId: Map<Int, String> by lazy {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .firstOrNull { File(it, "settings.gradle.kts").exists() }
        val out = HashMap<Int, String>()
        if (root != null) {
            for ((className, module) in rClasses) {
                val fields = runCatching { Class.forName(className).fields }.getOrNull() ?: continue
                val texts = parse(File(root, "$module/src/main/res/values"))
                for (field in fields) {
                    val text = texts[field.name] ?: continue
                    runCatching { out[field.getInt(null)] = text }
                }
            }
        }
        out
    }

    private val entry = Regex("<string name=\"([^\"]+)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL)

    private fun parse(dir: File): Map<String, String> =
        dir.listFiles { f -> f.extension == "xml" }.orEmpty().flatMap { file ->
            entry.findAll(file.readText()).map { it.groupValues[1] to unescape(it.groupValues[2]) }
        }.toMap()

    private fun unescape(raw: String): String {
        val text = raw.removeSurrounding("\"")
        val out = StringBuilder()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '\\' && i + 1 < text.length) {
                out.append(if (text[i + 1] == 'n') '\n' else text[i + 1])
                i += 2
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString().replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
    }

    @Suppress("SpreadOperator")
    fun get(id: Int, args: Array<out Any?>): String {
        val text = byId[id] ?: error("No text for string resource $id: is AppText.install missing?")
        return if (args.isEmpty()) text else String.format(text, *args.map { it.toString() }.toTypedArray())
    }
}
