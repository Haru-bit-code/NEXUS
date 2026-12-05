package dev.nexus.hub

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray

data class Item(val id: String, val thread: String, val title: String, val source: String, val channel: String, val decision: Decision, val time: Long)
data class Run(val time: Long, val status: String)
class Store private constructor(context: Context) : SQLiteOpenHelper(context, "nexus.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE inbox(mode TEXT,id TEXT,thread TEXT,title TEXT,source TEXT,channel TEXT,category TEXT,score INTEGER,at INTEGER,PRIMARY KEY(mode,id))")
        db.execSQL("CREATE TABLE runs(at INTEGER,status TEXT)")
    }
    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) = Unit
    fun insert(mode: String, item: Item): Boolean {
        val values = ContentValues().apply {
            put("mode", mode); put("id", item.id); put("thread", item.thread); put("title", item.title)
            put("source", item.source); put("channel", item.channel); put("category", item.decision.category)
            put("score", item.decision.score); put("at", item.time)
        }
        return writableDatabase.insertWithOnConflict("inbox", null, values, SQLiteDatabase.CONFLICT_IGNORE) != -1L
    }
    fun seed(context: Context) {
        val demo = JSONArray(context.assets.open("demo.json").bufferedReader().use { it.readText() })
        val rules = Rules.load(context)
        for (i in 0 until demo.length()) {
            val s = demo.getJSONObject(i)
            insert("demo", Item(s.getString("id"), s.getString("thread"), s.getString("title"), s.getString("sender"), s.getString("channel"),
                rules.decide(s.getString("title") + " " + s.getString("preview"), s.getBoolean("critical")),
                java.time.Instant.parse(s.getString("at")).toEpochMilli()))
        }
    }
    fun items(mode: String): List<Item> = readableDatabase.rawQuery(
        "SELECT id,thread,title,source,channel,category,score,at FROM inbox WHERE mode=? ORDER BY at DESC,id LIMIT 500", arrayOf(mode)
    ).use { c -> buildList {
        while (c.moveToNext()) add(Item(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4),Decision(c.getString(5),c.getInt(6)),c.getLong(7)))
    } }
    fun counts(): Map<String,Int> = readableDatabase.rawQuery(
        "SELECT category,count(*) FROM inbox WHERE mode='device' GROUP BY category",null
    ).use { c -> buildMap { while(c.moveToNext()) put(c.getString(0),c.getInt(1)) } }
    fun sweep() {
        writableDatabase.execSQL("DELETE FROM inbox WHERE mode='device' AND at < ?", arrayOf(System.currentTimeMillis()-7*86400000L))
        writableDatabase.execSQL("DELETE FROM runs WHERE rowid NOT IN (SELECT rowid FROM runs ORDER BY rowid DESC LIMIT 50)")
    }
    fun log(status: String) { writableDatabase.execSQL("INSERT INTO runs VALUES(?,?)",arrayOf(System.currentTimeMillis(),status)) }
    fun history(): List<Run> = readableDatabase.rawQuery("SELECT at,status FROM runs ORDER BY rowid DESC LIMIT 20",null).use { c ->
        buildList { while(c.moveToNext()) add(Run(c.getLong(0),c.getString(1))) }
    }
    companion object {
        @Volatile private var instance: Store? = null
        fun get(context: Context) = instance ?: synchronized(this) {
            instance ?: Store(context.applicationContext).also { instance = it }
        }
    }
}
