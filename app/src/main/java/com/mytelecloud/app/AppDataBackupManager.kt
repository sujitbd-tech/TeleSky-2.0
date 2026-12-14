package com.mytelecloud.app

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * Exports app-owned indexes and preferences only.
 * Telegram/TDLib authorization databases, PIN secrets and device credentials are
 * deliberately excluded; restoring a backup must never overwrite a Telegram session.
 */
object AppDataBackupManager {
    private const val FORMAT_VERSION = 1
    private val backedUpPreferenceFiles = listOf(
        "my_tele_cloud_file_cache",
        "my_tele_cloud_channels",
        "my_tele_cloud_storage",
        "my_tele_cloud_preferences",
        "my_tele_cloud_file_view",
        "my_tele_cloud_favorites",
        "my_tele_cloud_uploads",
        "my_tele_cloud_downloads"
    )

    fun export(context: Context, destination: Uri): String {
        val preferences = JSONObject()
        backedUpPreferenceFiles.forEach { fileName ->
            val values = context.getSharedPreferences(fileName, Context.MODE_PRIVATE).all
            val encodedValues = JSONObject()
            values.forEach { (key, value) ->
                encodedValues.put(key, encodeValue(value))
            }
            preferences.put(fileName, encodedValues)
        }

        val payload = JSONObject().apply {
            put("formatVersion", FORMAT_VERSION)
            put("createdAtMillis", System.currentTimeMillis())
            put("preferences", preferences)
        }.toString()
        val backup = JSONObject().apply {
            put("format", "my-tele-cloud-app-backup")
            put("payload", payload)
            put("sha256", sha256(payload.toByteArray(Charsets.UTF_8)))
        }.toString(2)

        context.contentResolver.openOutputStream(destination, "wt")?.bufferedWriter(Charsets.UTF_8)?.use {
            it.write(backup)
        } ?: throw IllegalStateException("Could not write the backup file.")
        return "Backup created and integrity verified."
    }

    fun restore(context: Context, source: Uri): String {
        val raw = context.contentResolver.openInputStream(source)?.bufferedReader(Charsets.UTF_8)?.use {
            it.readText()
        } ?: throw IllegalStateException("Could not read the selected backup file.")
        val root = JSONObject(raw)
        if (root.optString("format") != "my-tele-cloud-app-backup") {
            throw IllegalArgumentException("This is not a TeleSky backup.")
        }
        val payload = root.optString("payload")
        val expectedHash = root.optString("sha256")
        val actualHash = sha256(payload.toByteArray(Charsets.UTF_8))
        if (expectedHash.isBlank() || !MessageDigest.isEqual(
                expectedHash.toByteArray(Charsets.UTF_8),
                actualHash.toByteArray(Charsets.UTF_8)
            )) {
            throw IllegalArgumentException("Backup integrity check failed. No app data was changed.")
        }

        val data = JSONObject(payload)
        if (data.optInt("formatVersion") != FORMAT_VERSION) {
            throw IllegalArgumentException("This backup version is not supported.")
        }
        val preferences = data.optJSONObject("preferences")
            ?: throw IllegalArgumentException("Backup data is incomplete.")

        // Validate the complete backup before applying any preference changes.
        val staged = backedUpPreferenceFiles.associateWith { fileName ->
            preferences.optJSONObject(fileName)
                ?: throw IllegalArgumentException("Backup is missing required data: $fileName")
        }

        staged.forEach { (fileName, encodedValues) ->
            val editor = context.getSharedPreferences(fileName, Context.MODE_PRIVATE).edit().clear()
            val keys = encodedValues.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                decodeValue(encodedValues.getJSONObject(key), editor, key)
            }
            if (!editor.commit()) {
                throw IllegalStateException("Could not restore $fileName.")
            }
        }
        return "Backup restored. Telegram sign-in credentials were not changed."
    }

    private fun encodeValue(value: Any?): JSONObject = JSONObject().apply {
        when (value) {
            is String -> { put("type", "string"); put("value", value) }
            is Boolean -> { put("type", "boolean"); put("value", value) }
            is Int -> { put("type", "int"); put("value", value) }
            is Long -> { put("type", "long"); put("value", value) }
            is Float -> { put("type", "float"); put("value", value.toDouble()) }
            is Set<*> -> {
                put("type", "string_set")
                put("value", JSONArray().apply { value.filterIsInstance<String>().forEach { put(it) } })
            }
            else -> throw IllegalArgumentException("Unsupported backup preference value.")
        }
    }

    private fun decodeValue(encoded: JSONObject, editor: android.content.SharedPreferences.Editor, key: String) {
        when (encoded.optString("type")) {
            "string" -> editor.putString(key, encoded.getString("value"))
            "boolean" -> editor.putBoolean(key, encoded.getBoolean("value"))
            "int" -> editor.putInt(key, encoded.getInt("value"))
            "long" -> editor.putLong(key, encoded.getLong("value"))
            "float" -> editor.putFloat(key, encoded.getDouble("value").toFloat())
            "string_set" -> {
                val array = encoded.getJSONArray("value")
                val values = buildSet { for (index in 0 until array.length()) add(array.getString(index)) }
                editor.putStringSet(key, values)
            }
            else -> throw IllegalArgumentException("Backup contains an unsupported preference value.")
        }
    }

    private fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
