package tech.idct.clipra.smoke

import android.util.Log
import java.io.File
import java.util.Locale

/**
 * What a run measured, one `key<TAB>value` line each, in smoke.tsv beside the test videos.
 * The last line is `end`, so the script knows when to read the rest.
 */
class SmokeReport(folder: File) {
    private val file = File(folder, "smoke.tsv").apply { writeText("") }

    fun put(key: String, value: Double) = put(key, "%.1f".format(Locale.ROOT, value))

    fun put(key: String, value: String) {
        val line = "$key\t${value.replace('\n', ' ')}"
        file.appendText(line + "\n")
        Log.i(TAG, line)
    }

    fun end(how: String) = put("end", how)

    companion object {
        const val TAG = "CosmosSmoke"
    }
}

/** The middle of [values]; NaN when there are none. */
fun median(values: List<Double>): Double =
    if (values.isEmpty()) Double.NaN else values.sorted()[values.size / 2]

/** The value 95 % of [values] stay under; NaN when there are none. */
fun p95(values: List<Double>): Double =
    if (values.isEmpty()) Double.NaN else values.sorted()[((values.size - 1) * 0.95).toInt()]
