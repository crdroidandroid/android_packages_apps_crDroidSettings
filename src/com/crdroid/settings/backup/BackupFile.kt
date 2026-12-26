/*
 * SPDX-FileCopyrightText: crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.settings.backup

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener

/** Decides whether a stored value is one that this build could have written itself. */
fun interface ValueRule {
    fun accepts(value: String): Boolean
}

object ValueRules {

    val toggle = oneOf(listOf("0", "1"))

    /** Any ARGB color. */
    val color = ValueRule { it.isPlainInt() }

    fun oneOf(values: Collection<String>): ValueRule {
        val allowed = values.toSet()
        return ValueRule { it in allowed }
    }

    fun range(min: Int, max: Int) = ValueRule { it.isPlainInt() && it.toInt() in min..max }

    /** Blank, or a JSON array of distinct [ids]. */
    fun idArray(ids: Collection<String>) = ValueRule { value ->
        if (value.isEmpty()) return@ValueRule true
        try {
            val array = JSONTokener(value).readOnly() as? JSONArray ?: return@ValueRule false
            val found = (0 until array.length()).map { array.get(it) }
            found.all { it in ids } && found.distinct().size == found.size
        } catch (_: JSONException) {
            false
        }
    }

    /** Refuses "+1" and "01": they parse, but nothing in the app writes them. */
    private fun String.isPlainInt() = toIntOrNull()?.toString() == this
}

/** The format of an exported file. Knows nothing about which settings exist. */
object BackupFile {

    const val MAX_BYTES = 256 * 1024

    private const val TYPE = "crdroid_settings"
    private const val VERSION = 1

    private const val KEY_TYPE = "type"
    private const val KEY_VERSION = "version"
    private const val KEY_ROM = "rom"
    private const val KEY_CREATED = "created"
    private const val KEY_SETTINGS = "settings"

    class Content(
        /** crDroid version the file was made on, may be blank. */
        val rom: String,
        /** When the file was made, 0 if unknown. */
        val created: Long,
        /** Values by table and then key. */
        val settings: Map<String, Map<String, String>>,
    )

    class DamagedException(cause: Throwable? = null) : Exception("Not a valid settings file", cause)
    class TooNewException : Exception("Made by a newer version")

    fun write(content: Content): ByteArray {
        val settings = JSONObject()
        content.settings.forEach { (table, values) ->
            settings.put(table, JSONObject().apply { values.forEach { (k, v) -> put(k, v) } })
        }
        return JSONObject()
            .put(KEY_TYPE, TYPE)
            .put(KEY_VERSION, VERSION)
            .put(KEY_ROM, content.rom)
            .put(KEY_CREATED, content.created)
            .put(KEY_SETTINGS, settings)
            .toString(2)
            .toByteArray(Charsets.UTF_8)
    }

    /** Checks the structure of the whole file: either all of it is readable or none is used. */
    @Throws(DamagedException::class, TooNewException::class)
    fun read(bytes: ByteArray): Content {
        if (bytes.size > MAX_BYTES) throw DamagedException()
        try {
            // A strict decode, so binary files are refused
            val text = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString()
            val root = JSONTokener(text).readOnly() as? JSONObject ?: throw DamagedException()
            if (root.opt(KEY_TYPE) != TYPE) throw DamagedException()
            val version = root.opt(KEY_VERSION) as? Int ?: throw DamagedException()
            if (version < 1) throw DamagedException()
            if (version > VERSION) throw TooNewException()
            val tables = root.opt(KEY_SETTINGS) as? JSONObject ?: throw DamagedException()
            return Content(
                rom = root.opt(KEY_ROM) as? String ?: "",
                created = (root.opt(KEY_CREATED) as? Number)?.toLong() ?: 0,
                settings = tables.keys().asSequence().associateWith { table ->
                    val values = tables.opt(table) as? JSONObject ?: throw DamagedException()
                    values.keys().asSequence().associateWith { key ->
                        values.opt(key) as? String ?: throw DamagedException()
                    }
                },
            )
        } catch (e: CharacterCodingException) {
            throw DamagedException(e)
        } catch (e: JSONException) {
            throw DamagedException(e)
        } catch (e: StackOverflowError) {
            // The parser recurses into nested values
            throw DamagedException(e)
        }
    }
}

/** The one value in the text. Anything after it is an error. */
private fun JSONTokener.readOnly(): Any? {
    val value = nextValue()
    if (nextClean() != '\u0000') throw JSONException("Unexpected text after the value")
    return value
}
