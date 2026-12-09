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
internal data class CachedNotice(val body: JSONObject, val savedAt: Long, val etag: String = "")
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
  CachedNotice(body, obj.getLong("savedAt"), obj.optString("etag"))
 }.getOrNull()
 @Synchronized private fun save(key: String, body: JSONObject, etag: String) {
  val target = AtomicFile(file(key))
  val stream = target.startWrite()
  try {
   stream.write(JSONObject().put("savedAt", System.currentTimeMillis()).put("body", body).put("etag",etag).toString().toByteArray(Charsets.UTF_8))
   target.finishWrite(stream)
  } catch (e: Exception) { target.failWrite(stream); throw e }
  dir.listFiles()?.filter { it.name.matches(Regex("[0-9a-f]{64}")) }?.sortedByDescending { it.lastModified() }?.drop(80)?.forEach { AtomicFile(it).delete() }
 }
 fun fetch(key: String): JSONObject {
  val prior = cached(key)
  var failure: Exception? = null
  for (attempt in 0..2) {
   try { return request(key, prior) }
   catch (e: MissingNotice) { throw e }
   catch (e: Exception) {
    failure=e
    if(e is java.net.ProtocolException || e is PermanentFailure || Thread.currentThread().isInterrupted) throw e
    if(attempt<2) Thread.sleep(kotlin.random.Random.nextLong(500L, 1200L) * (1L shl attempt))
   }
  }
  throw failure ?: IOException("Request failed")
 }
 private class PermanentFailure(message: String): IOException(message)
 private fun request(key: String, prior: CachedNotice?): JSONObject {
  val connection = URL(BuildConfig.BASE_URL + "/api/public-notices" + key).openConnection() as HttpURLConnection
  connection.connectTimeout = 12000
  connection.readTimeout = 15000
  connection.instanceFollowRedirects = false
  connection.setRequestProperty("Accept", "application/json")
  connection.useCaches = false
  prior?.etag?.takeIf { it.isNotBlank() }?.let { connection.setRequestProperty("If-None-Match", it) }
  try {
   val status = connection.responseCode
   if (status == 404) { synchronized(this) { AtomicFile(file(key)).delete() }; throw MissingNotice() }
   if (status == 304 && prior != null) { runCatching { save(key, prior.body, prior.etag) }; return prior.body }
   if (status in 400..499 && status != 429) throw PermanentFailure("HTTP $status")
   if (status != 200) throw IOException("HTTP $status")
   val bytes = connection.inputStream.use { input ->
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) { val n = input.read(buffer); if (n == -1) break; if (out.size() + n > 4_000_000) throw IOException("Response too large"); out.write(buffer, 0, n) }
    out.toByteArray()
   }
   val body = JSONObject(String(bytes, Charsets.UTF_8))
   require(body.optInt("version") == 1)
   runCatching { save(key, body, connection.getHeaderField("ETag") ?: "") }
   return body
  } finally { connection.disconnect() }
 }
}
