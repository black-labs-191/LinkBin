package com.blacklabs.linkbin.keyboard

import kotlin.math.abs
import kotlin.math.min

/**
 * Offline English dictionary: a bundled frequency-ordered word list plus the user's own
 * learned words. Powers the suggestion strip, autocorrect (edit distance) and glide typing
 * (path-letter subsequence matching). Everything runs on the phone; nothing is sent anywhere.
 */
object LinkKeysDictionary {
    // Most-common English first (frequency order matters for ranking).
    private val WORDS = (
        "the of and a to in is you that it he was for on are as with his they i at be this have from or one had by word but not what all were we when your can said there use an each which she do how their if will up other about out many then them these so some her would make like him into time has look two more write go see number no way could people my than first water been call who oil its now find long down day did get come made may part over new sound take only little work know place year live me back give most very after thing our just name good sentence man think say great where help through much before line right too mean old any same tell boy follow came want show also around form three small set put end does another well large must big even such because turn here why ask went men read need land different home us move try kind hand picture again change off play spell air away animal house point page letter mother answer found study still learn should world high every near add food between own below country plant last school father keep tree never start city earth eye light thought head under story saw left few while along might close something seem next hard open example begin life always those both paper together got group often run " +
        "hello hi thanks thank please sorry yes no okay ok bye good morning night today tomorrow yesterday love like happy birthday congratulations welcome great nice awesome amazing wonderful perfect beautiful friend family brother sister mother father son daughter husband wife baby home house room door window car phone message call text email photo video music song movie book story time day week month year hour minute second money price free buy sell shop market food eat drink water tea coffee breakfast lunch dinner hungry tired sleep wake work school college office meeting class exam result question answer problem help need want know think feel see hear speak talk listen read write send receive give take bring come go walk run sit stand wait stop start finish open close turn watch play sing dance laugh cry smile " +
        "i'm don't can't won't it's that's what's there's here's let's you're we're they're i've we've i'll you'll he'll she'll we'll they'll isn't aren't wasn't weren't hasn't haven't hadn't doesn't didn't wouldn't couldn't shouldn't " +
        "about above across after again against all almost alone along already also although always among another any anyone anything around ask asked away back become been before began behind below between book both bring brought build busy buy called came cannot care carry catch certain change children city class clear close cold come company complete contain course cover cut dark decide deep develop different done door down draw drive dry during each early earth easy eat edge enough english even every example face fact fall family far farm fast father feel feet few field figure fill final find fine fire first fish five follow food foot form found four free friend front full game give go good govern great green ground grow half hand happen happy hard have head hear heart heat heavy help here high him his hold home horse hot hour house however huge human hundred idea important inch include indicate interest invent island it job join joy jump just keep key kill kind king know land language large last late laugh law lay lead learn leave left less let letter life light like line list listen little live locate log lone long look lost lot love low machine made main make man many map mark match material matter may mean measure meet member mile milk mind minute miss modern molecule moment money month moon more morning most mother motion mount mouth move much multiply must name nation natural near necessary need neighbor never new next night no north note nothing notice noun now number object observe occur ocean of off offer office often oh oil old on once one only open operate opposite or organ original other our out over own oxygen page pair paper paragraph parent part particular party pass pattern people perhaps period person phrase pick picture piece pitch place plain plan plane planet play please plural poem point poor popular port pose position possible pound power practice prepare present press pretty print probable problem process produce product proper property protect prove pull push put quart question quick quiet quite quotient race radio rail rain raise ran range rather reach read ready real reason receive record red region remember repeat reply represent rest result rich ride right ring rise river road rock roll room rope rose round row rub rule run safe said sail same sand save saw say scale school science score sea search season seat second section segment select self sell send sense sent sentence separate serve set settle seven several shall shape share sharp she sheet shell shine ship shoe shop short should shout show side sight sign silent silver similar simple since sing sister sit six size skill skin sleep slip slow small smell smile snow so soft soil soldier solution solve some son song soon sound south space speak special speed spell spend spot spread spring square stand star state station stay steam steel step stick still stone stood stop store story straight strange stream street string strong student study subject substance success such sudden suffix sugar suggest suit summer sun supply surface symbol system table tail take talk tall teach team tell temperature ten term test than thank that the their them then there these they thick thin thing think third this those though thought thousand three through throw thus tie time tiny tire to together told tone too top total touch toward town track trade train travel tree triangle trip trouble truck true try tube turn two type under unit until up us use usual valley value various verb very view village visit voice vowel wait walk wall want war warm wash watch water wave way we wear weather week weight well went were west wet wheel when where which while white who whole whose why wide wife wild will win wind window wing winter wire wish with woman women wonder wood word work world would write written wrong yard year yellow yes yet you young your " +
        "allah assalamualaikum jazakallah mashallah inshallah alhamdulillah ramadan eid pakistan karachi lahore islamabad urdu hindi arabic " +
        "monday tuesday wednesday thursday friday saturday sunday january february march april may june july august september october november december " +
        "one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen twenty thirty forty fifty sixty seventy eighty ninety hundred thousand million billion " +
        "red blue green yellow orange purple pink brown black white gray grey gold silver " +
        "really very much many more most less least better best worse worst first last next early late soon now then today tonight tomorrow yesterday always never sometimes often usually already still just only even also too quite rather pretty almost nearly probably maybe perhaps certainly definitely actually basically literally seriously honestly finally recently currently immediately suddenly quickly slowly carefully easily hardly barely"
        ).split(' ').filter { it.isNotBlank() }.distinct()

    private val rank: Map<String, Int> = WORDS.withIndex().associate { it.value to it.index }

    fun contains(word: String, learned: Map<String, Int>): Boolean {
        val w = word.lowercase()
        return w in rank || w in learned
    }

    /** Suggestions for the word being typed: learned words first, then by frequency. */
    fun suggestions(prefix: String, learned: Map<String, Int>, limit: Int = 3): List<String> {
        val p = prefix.lowercase()
        if (p.isEmpty()) return emptyList()
        val learnedHits = learned.entries.filter { it.key.startsWith(p) && it.key != p }
            .sortedByDescending { it.value }.map { it.key }
        val dictHits = WORDS.filter { it.startsWith(p) && it != p }
        val exactFirst = if (contains(p, learned)) listOf(p) else emptyList()
        return (exactFirst + learnedHits + dictHits).distinct().take(limit)
    }

    /** Best autocorrect candidate, or null when the word looks fine / nothing is close. */
    fun correction(word: String, learned: Map<String, Int>): String? {
        val w = word.lowercase()
        if (w.length < 3 || contains(w, learned)) return null
        val maxDist = if (w.length <= 4) 1 else 2
        var best: String? = null
        var bestScore = Int.MAX_VALUE
        fun consider(cand: String, candRank: Int) {
            if (abs(cand.length - w.length) > maxDist) return
            val d = editDistance(w, cand, maxDist)
            if (d > maxDist) return
            // Prefer smaller distance, then same first letter, then more frequent word.
            val score = d * 100000 + (if (cand.firstOrNull() == w.firstOrNull()) 0 else 50000) + candRank
            if (score < bestScore) { bestScore = score; best = cand }
        }
        WORDS.forEachIndexed { i, cand -> consider(cand, i) }
        learned.keys.forEach { consider(it, -1000) }
        return best
    }

    fun editDistance(a: String, b: String, cap: Int = 2): Int {
        if (a == b) return 0
        val la = a.length; val lb = b.length
        if (abs(la - lb) > cap) return cap + 1
        var prev = IntArray(lb + 1) { it }
        var cur = IntArray(lb + 1)
        for (i in 1..la) {
            cur[0] = i
            var rowMin = cur[0]
            for (j in 1..lb) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = min(min(prev[j] + 1, cur[j - 1] + 1), prev[j - 1] + cost)
                // Adjacent transposition ("teh" -> "the") counts as one edit.
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    cur[j] = min(cur[j], prev[j - 2] + 1)
                }
                rowMin = min(rowMin, cur[j])
            }
            if (rowMin > cap) return cap + 1
            val t = prev; prev = cur; cur = t
        }
        return prev[lb]
    }

    /**
     * Glide typing: [path] is the sequence of distinct letters the finger passed over.
     * A candidate must start/end on the path's first/last letter and its letters must appear
     * in order along the path. Ranked by closeness of length, then frequency. This is a basic
     * matcher (no spatial model), which the settings screen says honestly.
     */
    fun glideMatch(path: String, learned: Map<String, Int>): String? {
        val p = path.lowercase()
        if (p.length < 3) return null
        var best: String? = null
        var bestScore = Int.MAX_VALUE
        fun consider(cand: String, candRank: Int) {
            if (cand.length < 3 || cand.first() != p.first() || cand.last() != p.last()) return
            if (!isSubsequence(cand, p)) return
            val score = abs(cand.length - p.length) * 100000 + candRank
            if (score < bestScore) { bestScore = score; best = cand }
        }
        WORDS.forEachIndexed { i, cand -> if ('\'' !in cand) consider(cand, i) }
        learned.keys.forEach { consider(it, -1000) }
        return best
    }

    private fun isSubsequence(needle: String, hay: String): Boolean {
        var i = 0
        for (c in hay) { if (i < needle.length && needle[i] == c) i++ }
        return i == needle.length
    }
}
