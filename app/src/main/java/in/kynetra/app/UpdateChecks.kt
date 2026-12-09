package `in`.kynetra.app

import android.content.Context
import androidx.work.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import kotlin.random.Random

internal data class UpdateInfo(val code:Int,val name:String,val minimum:Int,val url:String,val sha:String,val notes:String,val force:Boolean)
internal object UpdateChecks {
 private const val TTL=300_000L
 @Synchronized fun read(context:Context,force:Boolean=false):UpdateInfo {
  val p=context.getSharedPreferences("update_manifest",Context.MODE_PRIVATE)
  val now=System.currentTimeMillis()
  var raw=p.getString("body",null)
  if(force||raw==null||now-p.getLong("checked",0)>=TTL){
   val c=URL(BuildConfig.BASE_URL+"/version.json").openConnection() as HttpURLConnection
   c.connectTimeout=8000;c.readTimeout=8000;c.instanceFollowRedirects=false
   try {
    if(c.responseCode!=200)error("Update manifest unavailable")
    val bytes=c.inputStream.use{it.readNBytesCompat(65536)}
    raw=String(bytes,Charsets.UTF_8)
    parse(raw)
    p.edit().putString("body",raw).putLong("checked",now).apply()
   } finally {c.disconnect()}
  }
  return parse(requireNotNull(raw))
 }
 private fun java.io.InputStream.readNBytesCompat(limit:Int):ByteArray {
  val out=java.io.ByteArrayOutputStream();val b=ByteArray(4096)
  while(true){val n=read(b);if(n<0)break;require(out.size()+n<=limit);out.write(b,0,n)}
  return out.toByteArray()
 }
 private fun parse(raw:String):UpdateInfo {
  val j=JSONObject(raw);val code=j.getInt("latestVersionCode");val min=j.getInt("minSupportedVersionCode")
  require(code>=1 && min in 1..code)
  val url=j.optString("apkUrl");if(url.isNotEmpty()){val u=URL(url);require(u.protocol=="https"&&u.userInfo==null&&u.host in listOf("kynetra.in","github.com"))}
  val sha=j.optString("sha256");if(url.isNotEmpty())require(sha.matches(Regex("[a-fA-F0-9]{64}")))
  return UpdateInfo(code,j.getString("latestVersionName").take(80),min,url,sha,j.optString("releaseNotes").take(5000),j.optBoolean("forceUpdate",false))
 }
 fun schedule(context:Context){
  val constraints=Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
  val work=PeriodicWorkRequestBuilder<UpdateWorker>(12,TimeUnit.HOURS,2,TimeUnit.HOURS)
   .setConstraints(constraints).setInitialDelay(Random.nextLong(0,120),TimeUnit.MINUTES)
   .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,30,TimeUnit.SECONDS).build()
  WorkManager.getInstance(context).enqueueUniquePeriodicWork("kynetra-update-manifest",ExistingPeriodicWorkPolicy.KEEP,work)
 }
}
class UpdateWorker(context:Context,params:WorkerParameters):Worker(context,params){
 override fun doWork():Result=try {UpdateChecks.read(applicationContext,true);Result.success()}catch(e:Exception){if(runAttemptCount>=3)Result.failure()else Result.retry()}
}
