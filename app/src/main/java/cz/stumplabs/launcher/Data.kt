package cz.stumplabs.launcher

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.provider.CallLog
import android.provider.ContactsContract
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

val CZ: Locale = Locale("cs", "CZ")

data class Person(val name: String, val number: String, val photo: String?)

/** Zmeškané hovory od jednoho čísla. */
data class Missed(val person: Person, val lastTime: Long, val count: Int, val ids: List<Long>)

/** Nepřečtené zprávy od jednoho odesílatele. */
data class Unread(val person: Person, val address: String, val lastBody: String, val lastTime: Long, val count: Int, val ids: List<Long>)

data class Sms(val id: Long, val body: String, val time: Long, val unread: Boolean)

data class Battery(val percent: Int, val charging: Boolean)

object Prefs {
    private fun p(ctx: Context): SharedPreferences = ctx.getSharedPreferences("stump", Context.MODE_PRIVATE)

    fun lockEnabled(ctx: Context) = p(ctx).getBoolean("lock", true)
    fun setLockEnabled(ctx: Context, v: Boolean) = p(ctx).edit().putBoolean("lock", v).apply()
    fun jingle(ctx: Context) = p(ctx).getBoolean("jingle", true)
    fun setJingle(ctx: Context, v: Boolean) = p(ctx).edit().putBoolean("jingle", v).apply()
    fun textScale(ctx: Context) = p(ctx).getFloat("textScale", 0.9f)
    fun setTextScale(ctx: Context, v: Float) = p(ctx).edit().putFloat("textScale", v).apply()
    fun keepOnSec(ctx: Context) = p(ctx).getInt("keepOn", 60)
    fun setKeepOnSec(ctx: Context, v: Int) = p(ctx).edit().putInt("keepOn", v).apply()

    fun favorite(ctx: Context, slot: Int): Person? {
        val s = p(ctx).getString("fav$slot", null) ?: return null
        val parts = s.split("\u0001")
        if (parts.size < 2) return null
        return Person(parts[0], parts[1], parts.getOrNull(2)?.ifEmpty { null })
    }

    fun setFavorite(ctx: Context, slot: Int, person: Person?) {
        val e = p(ctx).edit()
        if (person == null) e.remove("fav$slot")
        else e.putString("fav$slot", person.name + "\u0001" + person.number + "\u0001" + (person.photo ?: ""))
        e.apply()
    }

    fun seen(ctx: Context, key: String): Set<String> = p(ctx).getStringSet(key, emptySet()) ?: emptySet()

    fun addSeen(ctx: Context, key: String, ids: List<Long>) {
        val s = HashSet(seen(ctx, key))
        ids.forEach { s.add(it.toString()) }
        // ať množina neroste donekonečna
        val trimmed = if (s.size > 400) s.sortedBy { it.toLongOrNull() ?: 0L }.takeLast(300).toSet() else s
        p(ctx).edit().putStringSet(key, trimmed).apply()
    }
}

object Data {
    private const val DAY = 24L * 60 * 60 * 1000

    fun has(ctx: Context, perm: String) = ctx.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED

    fun battery(ctx: Context): Battery {
        val i: Intent? = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) Math.round(level * 100f / scale) else 0
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        return Battery(pct, charging)
    }

    fun key(number: String): String {
        val d = number.filter { it.isDigit() }
        return if (d.length > 9) d.takeLast(9) else d
    }

    /** Najde jméno a fotku podle čísla v kontaktech. */
    fun lookup(ctx: Context, number: String, cached: String? = null): Person {
        if (number.isNotBlank() && has(ctx, Manifest.permission.READ_CONTACTS)) {
            try {
                val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
                ctx.contentResolver.query(
                    uri,
                    arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME, ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI),
                    null, null, null,
                )?.use { c ->
                    if (c.moveToFirst()) return Person(c.getString(0) ?: number, number, c.getString(1))
                }
            } catch (e: Exception) {
            }
        }
        val name: String = cached?.takeIf { it.isNotBlank() } ?: (if (number.isBlank()) "Neznámé číslo" else prettyNumber(number))
        return Person(name, number, null)
    }

    fun prettyNumber(n: String): String {
        val d = n.filter { it.isDigit() || it == '+' }
        if (d.length == 9) return d.substring(0, 3) + " " + d.substring(3, 6) + " " + d.substring(6)
        if (d.startsWith("+420") && d.length == 13) return "+420 " + d.substring(4, 7) + " " + d.substring(7, 10) + " " + d.substring(10)
        return n
    }

    fun missedCalls(ctx: Context): List<Missed> {
        if (!has(ctx, Manifest.permission.READ_CALL_LOG)) return emptyList()
        val seen = Prefs.seen(ctx, "seenCalls")
        val groups = LinkedHashMap<String, MutableList<Triple<Long, Long, Pair<String, String?>>>>()
        try {
            ctx.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls._ID, CallLog.Calls.NUMBER, CallLog.Calls.DATE, CallLog.Calls.CACHED_NAME),
                CallLog.Calls.TYPE + "=? AND " + CallLog.Calls.NEW + "=1 AND " + CallLog.Calls.DATE + ">?",
                arrayOf(CallLog.Calls.MISSED_TYPE.toString(), (System.currentTimeMillis() - 3 * DAY).toString()),
                CallLog.Calls.DATE + " DESC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    if (seen.contains(id.toString())) continue
                    val num = c.getString(1) ?: ""
                    val list = groups.getOrPut(key(num)) { ArrayList() }
                    list.add(Triple(id, c.getLong(2), Pair(num, c.getString(3))))
                }
            }
        } catch (e: Exception) {
            return emptyList()
        }
        return groups.values.map { l ->
            val first = l[0]
            Missed(lookup(ctx, first.third.first, first.third.second), first.second, l.size, l.map { it.first })
        }
    }

    fun unreadSms(ctx: Context): List<Unread> {
        if (!has(ctx, Manifest.permission.READ_SMS)) return emptyList()
        val seen = Prefs.seen(ctx, "seenSms")
        val groups = LinkedHashMap<String, MutableList<Array<Any>>>()
        try {
            ctx.contentResolver.query(
                Uri.parse("content://sms/inbox"),
                arrayOf("_id", "address", "body", "date"),
                "read=0 AND date>?",
                arrayOf((System.currentTimeMillis() - 7 * DAY).toString()),
                "date DESC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    if (seen.contains(id.toString())) continue
                    val addr = c.getString(1) ?: ""
                    groups.getOrPut(key(addr)) { ArrayList() }.add(arrayOf<Any>(id, addr, c.getString(2) ?: "", c.getLong(3)))
                }
            }
        } catch (e: Exception) {
            return emptyList()
        }
        return groups.values.map { l ->
            val f = l[0]
            val addr = f[1] as String
            Unread(lookup(ctx, addr), addr, f[2] as String, f[3] as Long, l.size, l.map { it[0] as Long })
        }
    }

    /** Poslední zprávy od jednoho odesílatele (nejnovější první). */
    fun messagesFrom(ctx: Context, address: String, limit: Int = 6): List<Sms> {
        if (!has(ctx, Manifest.permission.READ_SMS)) return emptyList()
        val out = ArrayList<Sms>()
        val k = key(address)
        try {
            ctx.contentResolver.query(
                Uri.parse("content://sms/inbox"),
                arrayOf("_id", "address", "body", "date", "read"),
                null, null, "date DESC",
            )?.use { c ->
                var scanned = 0
                while (c.moveToNext() && out.size < limit && scanned++ < 500) {
                    if (key(c.getString(1) ?: "") != k) continue
                    out.add(Sms(c.getLong(0), c.getString(2) ?: "", c.getLong(3), c.getInt(4) == 0))
                }
            }
        } catch (e: Exception) {
        }
        return out
    }

    fun unreadSmsCount(ctx: Context): Int = unreadSms(ctx).sumOf { it.count }

    // ---------- čas po česku ----------
    fun clock(t: Long = System.currentTimeMillis()): String = SimpleDateFormat("H:mm", CZ).format(t)

    fun dateLine(t: Long = System.currentTimeMillis()): String = SimpleDateFormat("EEEE d. MMMM", CZ).format(t)

    /** „dnes v 9:47“, „včera ve 20:40“, „pondělí ve 13:05“, „3. 12. v 9:00“ */
    fun whenText(t: Long): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = t
        val h = cal.get(Calendar.HOUR_OF_DAY)
        val prep = if (h in listOf(2, 3, 4, 12, 13, 14, 20, 21, 22, 23)) "ve" else "v"
        val time = clock(t)
        val today = Calendar.getInstance()
        val dayDiff = daysBetween(cal, today)
        return when {
            dayDiff == 0 -> "dnes $prep $time"
            dayDiff == 1 -> "včera $prep $time"
            dayDiff in 2..6 -> SimpleDateFormat("EEEE", CZ).format(t) + " $prep $time"
            else -> SimpleDateFormat("d. M.", CZ).format(t) + " $prep $time"
        }
    }

    private fun daysBetween(a: Calendar, b: Calendar): Int {
        val x = a.clone() as Calendar
        val y = b.clone() as Calendar
        for (c in listOf(x, y)) {
            c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        }
        return Math.round((y.timeInMillis - x.timeInMillis) / DAY.toDouble()).toInt()
    }

    fun calls(n: Int): String = when {
        n == 1 -> "1 hovor"
        n in 2..4 -> "$n hovory"
        else -> "$n hovorů"
    }

    fun messages(n: Int): String = when {
        n == 1 -> "1 zpráva"
        n in 2..4 -> "$n zprávy"
        else -> "$n zpráv"
    }
}
