package iq.qawanin.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * يحمّل القوانين الحقيقية المضمّنة من assets/laws/<id>.json فقط. قانون غائب/ناقص/تالف لا يُسقط
 * التطبيق؛ يبقى خارج الخريطة فيظهر «النص قيد الإعداد».
 */
object LawRepository {

    suspend fun loadAll(context: Context): Map<String, Law> =
        withContext(Dispatchers.IO) {
            val result = LinkedHashMap<String, Law>()
            for (meta in LawCatalog.all) {
                val law = readLaw(context, "laws/${meta.id}.json")
                if (law != null && law.id == meta.id) {
                    law.allArticles // Resolve the list and validate it on the IO dispatcher.
                    law.isIncomplete
                    result[meta.id] = law
                }
            }
            result
        }

    private fun readLaw(context: Context, assetPath: String): Law? {
        val json =
            try {
                context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
            } catch (e: Exception) {
                return null
            }
        return parseLaw(json)
    }
}
