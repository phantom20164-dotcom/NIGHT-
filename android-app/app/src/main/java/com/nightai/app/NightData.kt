package com.nightai.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.Normalizer

/** Saara data ek JSON file mein: baatcheet, seekhe hue jawab, yaad ki gayi baatein. */
object NightData {
    private const val FILE = "night_data.json"
    private const val MAX_LOG = 2000
    private const val MAX_PAIRS = 3000

    private var root: JSONObject = JSONObject()
    private var loaded = false
    private var file: File? = null

    @Synchronized
    fun init(context: Context) {
        if (loaded) return
        file = File(context.applicationContext.filesDir, FILE)
        root = try {
            val f = file!!
            if (f.exists()) JSONObject(f.readText()) else JSONObject()
        } catch (e: Exception) {
            JSONObject()
        }
        ensure()
        loaded = true
    }

    private fun ensure() {
        if (!root.has("version")) root.put("version", 1)
        if (!root.has("facts")) root.put("facts", JSONObject())
        if (!root.has("pairs")) root.put("pairs", JSONArray())
        if (!root.has("actions")) root.put("actions", JSONObject())
        if (!root.has("log")) root.put("log", JSONArray())
    }

    private fun save() {
        try { file?.writeText(root.toString()) } catch (e: Exception) { }
    }

    // ---------- text saaf karna aur milana ----------

    fun norm(s: String): String {
        var x = Normalizer.normalize(s, Normalizer.Form.NFD).lowercase()
        x = x.replace("\u093C", "")
        x = x.replace(Regex("[^\\p{L}\\p{M}\\p{N}\\s]"), " ")
        return x.replace(Regex("\\s+"), " ").trim()
    }

    /** t (norm kiya hua text) mein koi bhi shabd hai ya nahin. Chhote angrezi shabd poore shabd ki tarah milte hain. */
    fun has(t: String, vararg keys: String): Boolean {
        val words = t.split(" ")
        for (k in keys) {
            val nk = norm(k)
            if (nk.isEmpty()) continue
            val shortAscii = nk.length <= 3 && nk.all { it in 'a'..'z' }
            if (shortAscii) {
                if (words.contains(nk)) return true
            } else if (t.contains(nk)) return true
        }
        return false
    }

    private fun tokens(s: String): Set<String> = s.split(" ").filter { it.isNotBlank() }.toSet()

    private fun jaccard(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val inter = a.intersect(b).size.toDouble()
        val union = a.union(b).size.toDouble()
        return inter / union
    }

    // ---------- yaad ki gayi baatein ----------

    @Synchronized
    fun setFact(key: String, value: String) {
        root.getJSONObject("facts").put(key, value)
        save()
    }

    @Synchronized
    fun getFact(key: String): String? {
        val f = root.getJSONObject("facts")
        return if (f.has(key)) f.getString(key) else null
    }

    // ---------- seekhe hue app-kaam ----------

    @Synchronized
    fun setAction(phrase: String, target: String) {
        val p = norm(phrase)
        if (p.isEmpty()) return
        root.getJSONObject("actions").put(p, target)
        save()
    }

    @Synchronized
    fun getAction(phrase: String): String? {
        val a = root.getJSONObject("actions")
        return if (a.has(phrase)) a.getString(phrase) else null
    }

    // ---------- seekhe hue sawal-jawab ----------

    @Synchronized
    fun addPair(question: String, answer: String) {
        val nq = norm(question)
        if (nq.isEmpty() || answer.isBlank()) return
        addPairInternal(nq, answer.trim(), 1)
        save()
    }

    private fun addPairInternal(nq: String, answer: String, count: Int) {
        val arr = root.getJSONArray("pairs")
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.getString("q") == nq) {
                o.put("a", answer)
                o.put("n", o.optInt("n", 0) + count)
                return
            }
        }
        val o = JSONObject()
        o.put("q", nq)
        o.put("a", answer)
        o.put("n", count)
        arr.put(o)
        while (arr.length() > MAX_PAIRS) arr.remove(0)
    }

    @Synchronized
    fun findPair(t: String): String? {
        val arr = root.getJSONArray("pairs")
        val ts = tokens(t)
        var best = -1
        var bestScore = 0.0
        for (i in 0 until arr.length()) {
            val q = arr.getJSONObject(i).getString("q")
            val s = if (q == t) 1.0 else jaccard(ts, tokens(q))
            if (s > bestScore) { bestScore = s; best = i }
        }
        if (best >= 0 && bestScore >= 0.6) {
            val o = arr.getJSONObject(best)
            o.put("n", o.optInt("n", 0) + 1)
            save()
            return o.getString("a")
        }
        return null
    }

    @Synchronized
    fun pairCount(): Int = root.getJSONArray("pairs").length()

    // ---------- baatcheet ka record ----------

    @Synchronized
    fun addLog(who: String, text: String) {
        val arr = root.getJSONArray("log")
        val o = JSONObject()
        o.put("t", System.currentTimeMillis())
        o.put("w", who)
        o.put("x", text)
        arr.put(o)
        while (arr.length() > MAX_LOG) arr.remove(0)
        save()
    }

    @Synchronized
    fun getLog(max: Int): List<Pair<String, String>> {
        val arr = root.getJSONArray("log")
        val out = ArrayList<Pair<String, String>>()
        val start = if (arr.length() > max) arr.length() - max else 0
        for (i in start until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(Pair(o.getString("w"), o.getString("x")))
        }
        return out
    }

    @Synchronized
    fun logCount(): Int = root.getJSONArray("log").length()

    // ---------- download / upload ----------

    @Synchronized
    fun exportJson(): String = root.toString(2)

    @Synchronized
    fun importJson(text: String): Boolean {
        return try {
            val inc = JSONObject(text)
            if (inc.optInt("version", 0) <= 0) return false

            val facts = inc.optJSONObject("facts")
            if (facts != null) {
                val it = facts.keys()
                while (it.hasNext()) {
                    val k = it.next()
                    root.getJSONObject("facts").put(k, facts.getString(k))
                }
            }

            val actions = inc.optJSONObject("actions")
            if (actions != null) {
                val it = actions.keys()
                while (it.hasNext()) {
                    val k = it.next()
                    root.getJSONObject("actions").put(k, actions.getString(k))
                }
            }

            val pairs = inc.optJSONArray("pairs")
            if (pairs != null) {
                for (i in 0 until pairs.length()) {
                    val o = pairs.getJSONObject(i)
                    addPairInternal(o.getString("q"), o.getString("a"), o.optInt("n", 1))
                }
            }

            val logIn = inc.optJSONArray("log")
            if (logIn != null) {
                val all = ArrayList<JSONObject>()
                val seen = HashSet<String>()
                val cur = root.getJSONArray("log")
                for (i in 0 until cur.length()) {
                    val o = cur.getJSONObject(i)
                    if (seen.add(o.getLong("t").toString() + o.getString("w") + o.getString("x"))) all.add(o)
                }
                for (i in 0 until logIn.length()) {
                    val o = logIn.getJSONObject(i)
                    if (seen.add(o.getLong("t").toString() + o.getString("w") + o.getString("x"))) all.add(o)
                }
                all.sortBy { it.getLong("t") }
                val start = if (all.size > MAX_LOG) all.size - MAX_LOG else 0
                val merged = JSONArray()
                for (i in start until all.size) merged.put(all[i])
                root.put("log", merged)
            }

            save()
            true
        } catch (e: Exception) {
            false
        }
    }
}
