package com.vigia.cuaderno

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

data class Note(val id: Long, val title: String, val body: String, val stamp: String)
data class Task(val id: Long, val text: String, val done: Boolean)
data class Gear(val id: Long, val name: String, val quantity: Int)

class Store(context: Context) : SQLiteOpenHelper(context, "vigia.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE notes(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT NOT NULL,body TEXT NOT NULL,stamp TEXT NOT NULL)")
        db.execSQL("CREATE TABLE tasks(id INTEGER PRIMARY KEY AUTOINCREMENT,text TEXT NOT NULL,done INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE gear(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,quantity INTEGER NOT NULL DEFAULT 1)")
        db.execSQL("CREATE INDEX notes_stamp_idx ON notes(stamp)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) { }

    fun addNote(title: String, body: String) {
        val v = ContentValues().apply { put("title", title); put("body", body); put("stamp", System.currentTimeMillis().toString()) }
        writableDatabase.insertOrThrow("notes", null, v)
    }
    fun notes(): List<Note> {
        val out = mutableListOf<Note>()
        readableDatabase.rawQuery("SELECT id,title,body,stamp FROM notes ORDER BY id DESC", null).use { c ->
            while (c.moveToNext()) out += Note(c.getLong(0), c.getString(1), c.getString(2), c.getString(3))
        }
        return out
    }
    fun deleteNote(id: Long) { writableDatabase.delete("notes", "id=?", arrayOf(id.toString())) }

    fun addTask(text: String) { writableDatabase.insertOrThrow("tasks", null, ContentValues().apply { put("text", text); put("done", 0) }) }
    fun tasks(): List<Task> {
        val out = mutableListOf<Task>()
        readableDatabase.rawQuery("SELECT id,text,done FROM tasks ORDER BY done,id DESC", null).use { c ->
            while (c.moveToNext()) out += Task(c.getLong(0), c.getString(1), c.getInt(2) == 1)
        }
        return out
    }
    fun toggleTask(id: Long, done: Boolean) { writableDatabase.update("tasks", ContentValues().apply { put("done", if (done) 1 else 0) }, "id=?", arrayOf(id.toString())) }
    fun deleteTask(id: Long) { writableDatabase.delete("tasks", "id=?", arrayOf(id.toString())) }

    fun addGear(name: String, quantity: Int) {
        val v = ContentValues().apply { put("name", name); put("quantity", quantity.coerceAtLeast(1)) }
        writableDatabase.insertOrThrow("gear", null, v)
    }
    fun gear(): List<Gear> {
        val out = mutableListOf<Gear>()
        readableDatabase.rawQuery("SELECT id,name,quantity FROM gear ORDER BY name COLLATE NOCASE", null).use { c ->
            while (c.moveToNext()) out += Gear(c.getLong(0), c.getString(1), c.getInt(2))
        }
        return out
    }
    fun setGearQuantity(id: Long, quantity: Int) {
        if (quantity <= 0) deleteGear(id)
        else writableDatabase.update("gear", ContentValues().apply { put("quantity", quantity) }, "id=?", arrayOf(id.toString()))
    }
    fun deleteGear(id: Long) { writableDatabase.delete("gear", "id=?", arrayOf(id.toString())) }

    fun exportJson(): String {
        val root = JSONObject()
        root.put("format", "vigia-backup")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        val noteArray = JSONArray()
        notes().forEach { noteArray.put(JSONObject().put("title", it.title).put("body", it.body).put("stamp", it.stamp)) }
        val taskArray = JSONArray()
        tasks().forEach { taskArray.put(JSONObject().put("text", it.text).put("done", it.done)) }
        val gearArray = JSONArray()
        gear().forEach { gearArray.put(JSONObject().put("name", it.name).put("quantity", it.quantity)) }
        root.put("notes", noteArray)
        root.put("tasks", taskArray)
        root.put("gear", gearArray)
        return root.toString(2)
    }

    // Restore is transactional: malformed files never leave a half-imported database.
    // Existing local data is replaced only after the user confirms the import.
    fun importJson(raw: String) {
        val root = JSONObject(raw)
        require(root.optString("format") == "vigia-backup") { "El archivo no es un respaldo de VIGÍA." }
        require(root.optInt("version") == 1) { "La versión del respaldo no es compatible." }
        val noteArray = root.optJSONArray("notes") ?: JSONArray()
        val taskArray = root.optJSONArray("tasks") ?: JSONArray()
        val gearArray = root.optJSONArray("gear") ?: JSONArray()
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("notes", null, null)
            db.delete("tasks", null, null)
            db.delete("gear", null, null)
            for (i in 0 until noteArray.length()) {
                val item = noteArray.getJSONObject(i)
                val title = item.getString("title").trim()
                val body = item.getString("body").trim()
                if (title.isNotEmpty() && body.isNotEmpty()) {
                    db.insertOrThrow("notes", null, ContentValues().apply {
                        put("title", title); put("body", body)
                        put("stamp", item.optString("stamp", System.currentTimeMillis().toString()))
                    })
                }
            }
            for (i in 0 until taskArray.length()) {
                val item = taskArray.getJSONObject(i)
                val value = item.getString("text").trim()
                if (value.isNotEmpty()) db.insertOrThrow("tasks", null, ContentValues().apply {
                    put("text", value); put("done", if (item.optBoolean("done")) 1 else 0)
                })
            }
            for (i in 0 until gearArray.length()) {
                val item = gearArray.getJSONObject(i)
                val name = item.getString("name").trim()
                if (name.isNotEmpty()) db.insertOrThrow("gear", null, ContentValues().apply {
                    put("name", name); put("quantity", item.optInt("quantity", 1).coerceAtLeast(1))
                })
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}
