package `in`.kynetra.app

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Executor

/** Direct APK distribution only. No silent installation; require OS user confirmation. */
internal class UpdateInstaller(private val activity: MainActivity, private val executor: Executor) {
 private val prefs=activity.getSharedPreferences("pending_update",Context.MODE_PRIVATE)
 private val manager=activity.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
 private val handler=Handler(Looper.getMainLooper())
 private var foreground=false
 private var verifying=false
 private var dialog:androidx.appcompat.app.AlertDialog?=null
 private val tick=Runnable{inspect()}
 fun hasPending()=prefs.getLong("id",-1)>0
 fun resume():Boolean{
  foreground=true
  if(prefs.getInt("code",0)<=BuildConfig.VERSION_CODE&&hasPending()){clear();return false}
  if(hasPending())inspect()
  return hasPending()
 }
 fun pause(){foreground=false;handler.removeCallbacks(tick)}
 private fun file(code:Int)=File(activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: error("Download storage unavailable"),"kynetra-update-$code.apk")
 fun download(info:UpdateInfo){
  if(hasPending())return
  if(info.code<=BuildConfig.VERSION_CODE||!info.sha.matches(Regex("[a-fA-F0-9]{64}")))return
  try{
   val uri=Uri.parse(info.url)
   require(uri.scheme=="https"&&uri.host in listOf("kynetra.in","github.com"))
   val target=file(info.code);if(target.exists())require(target.delete())
   val request=DownloadManager.Request(uri).setTitle("Kynetra "+info.name).setDescription("Downloading official update")
    .setMimeType("application/vnd.android.package-archive")
    .setDestinationInExternalFilesDir(activity,Environment.DIRECTORY_DOWNLOADS,target.name)
    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
   val id=manager.enqueue(request)
   prefs.edit().putLong("id",id).putInt("code",info.code).putString("sha",info.sha.lowercase()).apply()
   Toast.makeText(activity,"Downloading update. You can continue browsing.",Toast.LENGTH_LONG).show()
   inspect()
  }catch(e:Exception){Toast.makeText(activity,"Unable to start update download.",Toast.LENGTH_LONG).show()}
 }
 private fun inspect(){
  handler.removeCallbacks(tick)
  if(!foreground||activity.isDestroyed||activity.isFinishing||verifying||dialog?.isShowing==true||!hasPending())return
  val id=prefs.getLong("id",-1)
  val status=runCatching{
   manager.query(DownloadManager.Query().setFilterById(id)).use{c->if(c==null||!c.moveToFirst())DownloadManager.STATUS_FAILED else c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))}
  }.getOrDefault(DownloadManager.STATUS_FAILED)
  when(status){
   DownloadManager.STATUS_SUCCESSFUL->verify()
   DownloadManager.STATUS_FAILED->{clear();Toast.makeText(activity,"Update download failed. Check for updates again.",Toast.LENGTH_LONG).show()}
   else->handler.postDelayed(tick,2500)
  }
 }
 @Suppress("DEPRECATION")
 private fun verify(){
  val code=prefs.getInt("code",0);val expected=prefs.getString("sha","")?:""
  verifying=true
  executor.execute {
   val result=runCatching {
    val apk=file(code)
    require(apk.isFile && apk.length() in 1..100_000_000L)
    val md=MessageDigest.getInstance("SHA-256")
    apk.inputStream().use{input->val buffer=ByteArray(65536);while(true){val n=input.read(buffer);if(n<0)break;md.update(buffer,0,n)}}
    val actual=md.digest().joinToString(""){"%02x".format(it)}
    require(actual.equals(expected,true))
    val pm=activity.packageManager
    val archive=pm.getPackageArchiveInfo(apk.absolutePath,PackageManager.GET_SIGNATURES)?:error("Invalid APK")
    val installed=pm.getPackageInfo(activity.packageName,PackageManager.GET_SIGNATURES)
    require(archive.packageName==activity.packageName && archive.versionCode==code && code>BuildConfig.VERSION_CODE)
    val a=archive.signatures?.map{it.toCharsString()}?.toSet()?:emptySet()
    val b=installed.signatures?.map{it.toCharsString()}?.toSet()?:emptySet()
    require(a.isNotEmpty()&&a==b)
    apk
   }
   activity.runOnUiThread {
    verifying=false
    if(activity.isDestroyed||activity.isFinishing)return@runOnUiThread
    if(result.isFailure){clear();if(foreground)Toast.makeText(activity,"Update rejected: checksum, package or signing certificate does not match.",Toast.LENGTH_LONG).show();return@runOnUiThread}
    if(!foreground)return@runOnUiThread
    val apk=result.getOrThrow()
    dialog=MaterialAlertDialogBuilder(activity).setTitle("Verified Kynetra update")
     .setMessage("The APK checksum, version, package name and signing certificate match. Android will ask you to confirm installation.")
     .setPositiveButton("Install"){_,_->install(apk)}
     .setNegativeButton("Later",null).setNeutralButton("Discard"){_,_->clear()}.create()
    dialog?.show()
   }
  }
 }
 private fun install(apk:File){
  try {
   if(!activity.packageManager.canRequestPackageInstalls()){
    activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+activity.packageName)))
    return
   }
   val uri=FileProvider.getUriForFile(activity,activity.packageName+".updates",apk)
   activity.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
  }catch(e:Exception){Toast.makeText(activity,"Unable to open Android installer.",Toast.LENGTH_LONG).show()}
 }
 private fun clear(){
  val id=prefs.getLong("id",-1);val code=prefs.getInt("code",0)
  prefs.edit().clear().apply()
  if(id>0)runCatching{manager.remove(id)}
  if(code>0)runCatching{file(code).delete()}
 }
}
