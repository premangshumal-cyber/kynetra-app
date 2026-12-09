package `in`.kynetra.app

import android.content.Context
import android.util.AtomicFile
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

internal class MissingNotice : IOException("This notice is no longer available.")
internal data class CachedNotice(val body: JSONObject, val savedAt: Long)
internal class NoticeStore(context: Context) {
 private val dir = File(context.cacheDir, "public-notices-v1").apply { mkdirs() }
 private fun file(key: String): File {
  val hash = MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }
  return File(dir, hash)
 }
 @Synchronized fun cached(key: String): CachedNotice? = runCatching {
  val obj = JSONObject(String(AtomicFile(file(key)).readFully(), Charsets.UTF_8))
  val body = obj.getJSONObject("body")
  require(body.optInt("version") == 1)
  CachedNotice(body, obj.getLong("savedAt"))
 }.getOrNull()
 @Synchronized private fun save(key: String, body: JSONObject) {
  val target = AtomicFile(file(key))
  val stream = target.startWrite()
  try {
   stream.write(JSONObject().put("savedAt", System.currentTimeMillis()).put("body", body).toString().toByteArray(Charsets.UTF_8))
   target.finishWrite(stream)
  } catch (e: Exception) { target.failWrite(stream); throw e }
  dir.listFiles()?.filter { it.name.matches(Regex("[0-9a-f]{64}")) }?.sortedByDescending { it.lastModified() }?.drop(80)?.forEach { AtomicFile(it).delete() }
 }
 fun fetch(key: String): JSONObject {
  val connection = URL(BuildConfig.BASE_URL + "/api/public-notices" + key).openConnection() as HttpURLConnection
  connection.connectTimeout = 12000
  connection.readTimeout = 15000
  connection.instanceFollowRedirects = false
  connection.setRequestProperty("Accept", "application/json")
  connection.useCaches = false
  try {
   val status = connection.responseCode
   if (status == 404) { synchronized(this) { AtomicFile(file(key)).delete() }; throw MissingNotice() }
   if (status != 200) throw IOException("HTTP $status")
   val bytes = connection.inputStream.use { input ->
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) { val n = input.read(buffer); if (n == -1) break; if (out.size() + n > 4_000_000) throw IOException("Response too large"); out.write(buffer, 0, n) }
    out.toByteArray()
   }
   val body = JSONObject(String(bytes, Charsets.UTF_8))
   require(body.optInt("version") == 1)
   runCatching { save(key, body) }
   return body
  } finally { connection.disconnect() }
 }
}
