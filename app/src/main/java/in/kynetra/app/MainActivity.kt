package `in`.kynetra.app

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
 private val keys = listOf("phd","project","central","state")
 private val labels = listOf("PhD admissions","Research projects","Central government","State and UT government")
 private val pool = Executors.newFixedThreadPool(3)
 private lateinit var store: NoticeStore
 private lateinit var installer: UpdateInstaller
 private var dark = false
 private var archive = false
 private var savedOnly = false
 private var active = false
 private var generation = 0
 private var page = 1
 private var kind = "phd"
 private var query = ""
 private var region = ""
 private var subject = ""
 private var subjectName = "All subjects"
 private var detail = ""
 private var listScroll = 0
 private var terms = JSONArray()
 private var regions = JSONArray()
 private var lastKey = ""
 private var lastBody: JSONObject? = null
 private var lastMessage = ""
 private lateinit var body: LinearLayout
 private lateinit var results: LinearLayout
 private lateinit var scroll: NestedScrollView
 private lateinit var swipe: SwipeRefreshLayout
 private lateinit var search: EditText
 private val prefs get() = getSharedPreferences("kynetra", MODE_PRIVATE)
 private val bg get() = color(if(dark) "#141B27" else "#F0F2F5")
 private val paper get() = color(if(dark) "#202A3B" else "#FFFFFF")
 private val ink get() = color(if(dark) "#EDF2FB" else "#192332")
 private val muted get() = color(if(dark) "#B2C0D4" else "#53647C")
 private val line get() = color(if(dark) "#41516B" else "#D6DDE7")
 private val blue = Color.rgb(36,68,154)
 private val link get() = color(if(dark) "#A8C1FF" else "#24449A")
 private val warn get() = color(if(dark) "#FFBF69" else "#854600")
 private val warning get() = color(if(dark) "#42311D" else "#FFF0D5")
 override fun onCreate(savedInstanceState: Bundle?) {
  // Neutral blue starting window is identical in both themes; set app theme before inflating content.
  dark = prefs.getBoolean("dark", getPreferences(0).getBoolean("dark", false))
  AppCompatDelegate.setDefaultNightMode(if(dark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO)
  installSplashScreen()
  super.onCreate(savedInstanceState)
  store = NoticeStore(this)
  installer = UpdateInstaller(this, pool)
  UpdateChecks.schedule(this)
  savedInstanceState?.let {
   archive=it.getBoolean("archive"); savedOnly=it.getBoolean("saved"); page=it.getInt("page",1)
   kind=it.getString("kind","phd"); query=it.getString("q",""); region=it.getString("region","")
   subject=it.getString("subject",""); subjectName=it.getString("subjectName","All subjects"); detail=it.getString("detail",""); listScroll=it.getInt("scroll")
  }
  onBackPressedDispatcher.addCallback(this, object: OnBackPressedCallback(true) {
   override fun handleOnBackPressed() {
    when {
     detail.isNotEmpty() -> backToList()
     savedOnly || archive || kind != "phd" || query.isNotEmpty() || region.isNotEmpty() || subject.isNotEmpty() || page != 1 -> resetHome()
     else -> MaterialAlertDialogBuilder(this@MainActivity).setTitle("Exit Kynetra?").setMessage("You can return any time.").setNegativeButton("Stay",null).setPositiveButton("Exit"){_,_->finish()}.show()
    }
   }
  })
  screen()
 }
 override fun onSaveInstanceState(out: Bundle) {
  super.onSaveInstanceState(out)
  if(detail.isEmpty() && ::scroll.isInitialized) listScroll=scroll.scrollY
  out.putBoolean("archive",archive);out.putBoolean("saved",savedOnly);out.putInt("page",page)
  out.putString("kind",kind);out.putString("q",query);out.putString("region",region);out.putString("subject",subject);out.putString("subjectName",subjectName);out.putString("detail",detail);out.putInt("scroll",listScroll)
 }
 override fun onResume() { super.onResume(); active=true; refresh(); loadTerms(); if(!installer.resume())checkUpdate() }
 override fun onPause() { active=false; generation++; installer.pause(); super.onPause() }
 override fun onDestroy() { generation++;pool.shutdownNow();super.onDestroy() }
 private fun color(s:String)=Color.parseColor(s)
 private fun dp(n:Int)=(n*resources.displayMetrics.density+0.5f).toInt()
 private fun col()=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
 private fun row()=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL }
 private fun shape(fill:Int,stroke:Int=0,radius:Int=10)=GradientDrawable().apply {
  setColor(fill);cornerRadius=dp(radius).toFloat();if(stroke!=0)setStroke(dp(1),stroke)
 }
 private fun add(parent:LinearLayout,v:View,top:Int=0) { parent.addView(v,LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(top) }) }
 private fun weight(parent:LinearLayout,v:View,gap:Int=0) { parent.addView(v,LinearLayout.LayoutParams(0,-2,1f).apply { marginEnd=dp(gap) }) }
 private fun text(s:String,size:Int=14,tone:Int=ink,bold:Boolean=false,serif:Boolean=false)=TextView(this).apply {
  text=s;textSize=size.toFloat();setTextColor(tone);typeface=Typeface.create(if(serif) "serif" else "sans-serif",if(bold) Typeface.BOLD else Typeface.NORMAL);setLineSpacing(dp(2).toFloat(),1f)
 }
 private fun heading(s:String,size:Int=23)=text(s,size,ink,true,true).apply { ViewCompat.setAccessibilityHeading(this,true) }
 private fun button(s:String,primary:Boolean=false,run:()->Unit)=MaterialButton(this).apply {
  text=s;isAllCaps=false;textSize=14f;minHeight=dp(48);minimumHeight=dp(48);maxLines=4
  setPadding(dp(10),dp(8),dp(10),dp(8));insetTop=0;insetBottom=0
  backgroundTintList=ColorStateList.valueOf(if(primary) blue else paper)
  setTextColor(if(primary) Color.WHITE else link);strokeWidth=if(primary) 0 else dp(1);strokeColor=ColorStateList.valueOf(line);cornerRadius=dp(8)
  setOnClickListener { run() }
 }
 private fun panel(fill:Int=paper)=col().apply { background=shape(fill,line);setPadding(dp(14),dp(12),dp(14),dp(12)) }
 private fun label(k:String)=keys.indexOf(k).let { if(it<0) "All notifications" else labels[it] }
 private fun logo(size:Int)=ImageView(this).apply { setImageResource(R.drawable.kynetra);layoutParams=LinearLayout.LayoutParams(dp(size),dp(size));importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO }
 private fun screen() {
  generation++
  WindowCompat.setDecorFitsSystemWindows(window,false)
  val root=col().apply { setBackgroundColor(bg) }
  ViewCompat.setOnApplyWindowInsetsListener(root){v,i->
   val bars=i.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
   val ime=i.getInsets(WindowInsetsCompat.Type.ime())
   v.setPadding(bars.left,bars.top,bars.right,maxOf(bars.bottom,ime.bottom));i
  }
  WindowCompat.getInsetsController(window,root).apply { isAppearanceLightStatusBars=!dark;isAppearanceLightNavigationBars=!dark }
  val header=row().apply { setBackgroundColor(paper);setPadding(dp(12),dp(6),dp(12),dp(6)) }
  header.addView(logo(36));weight(header,text("Kynetra",20,ink,true).apply{setPadding(dp(8),0,0,0)})
  header.addView(button("Menu",false){menu()}.apply { contentDescription="Open navigation menu";icon=androidx.appcompat.content.res.AppCompatResources.getDrawable(this@MainActivity,R.drawable.ic_menu);iconTint=ColorStateList.valueOf(link) })
  add(root,header)
  swipe=SwipeRefreshLayout(this).apply { setColorSchemeColors(link);setProgressBackgroundColorSchemeColor(paper);setOnRefreshListener { refresh();loadTerms() } }
  scroll=NestedScrollView(this).apply { isFillViewport=true }
  body=col().apply { setPadding(dp(14),dp(12),dp(14),dp(24)) }
  scroll.addView(body,ViewGroup.LayoutParams(-1,-2));swipe.addView(scroll,ViewGroup.LayoutParams(-1,-1));root.addView(swipe,LinearLayout.LayoutParams(-1,0,1f))
  setContentView(root);ViewCompat.requestApplyInsets(root)
  if(detail.isNotEmpty()) {
   add(body,button("‹ Back to notifications"){backToList()});results=col();add(body,results,12)
  } else if(savedOnly) {
   add(body,heading("Saved notices"));add(body,text("Saved on this device. Open a notice to verify its current status.",14,muted),8);results=col();add(body,results,12)
  } else {
   add(body,heading(if(archive) "Archived notifications" else "PhD admissions, research posts and government jobs in India",24))
   add(body,text("Browse official notices and check eligibility before applying.",14,muted),8)
   for(i in 0..1) { val r=row();for(j in 0..1) { val k=i*2+j;weight(r,button(labels[k],kind==keys[k]){captureQuery();kind=if(kind==keys[k]) "" else keys[k];page=1;listScroll=0;screen();refresh()},if(j==0) 8 else 0) };add(body,r,8) }
   search=EditText(this).apply { setSingleLine();textSize=14f;setTextColor(ink);setHintTextColor(muted);hint="Search by title, institute or subject";setText(query);setPadding(dp(12),dp(10),dp(12),dp(10));minHeight=dp(48);background=shape(paper,line);imeOptions=android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH;setOnEditorActionListener{_,action,_->if(action==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){submit();true}else false} }
   add(body,search,12)
   val filter=row();weight(filter,button(if(region.isEmpty()) "All states and UTs  ▾" else "$region  ▾"){choose(false)},8);filter.addView(button("Search",true){submit()});add(body,filter,8)
   val subjects=row().apply{setPadding(dp(10),0,dp(4),0);background=shape(paper,line)}
   weight(subjects,text("Subject: $subjectName",14,ink,true),6);subjects.addView(button("Change"){choose(true)});add(body,subjects,12)
   results=col();add(body,results,14)
  }
  if(savedOnly && detail.isEmpty()) renderSaved() else if(lastKey==requestKey() && lastBody!=null) render(lastBody!!,lastMessage) else skeleton()
 }
 private fun captureQuery(){if(::search.isInitialized && detail.isEmpty() && !savedOnly) query=search.text.toString().trim().take(250)}
 private fun submit(){captureQuery();page=1;listScroll=0;(getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(search.windowToken,0);refresh()}
 private fun resetHome(){archive=false;savedOnly=false;detail="";kind="phd";query="";region="";subject="";subjectName="All subjects";page=1;listScroll=0;screen();refresh()}
 private fun backToList(){detail="";screen();refresh();scroll.post{scroll.scrollTo(0,listScroll)}}
 private fun showDetail(id:String){if(id.isEmpty())return;listScroll=scroll.scrollY;detail=id;screen();refresh()}
 private fun menu(){
  val dialog=BottomSheetDialog(this)
  val sheet=col().apply{setPadding(dp(20),dp(12),dp(20),dp(20))}
  val header=row();header.addView(logo(48));val brand=col().apply{setPadding(dp(12),0,0,0);add(this,text("Kynetra",22,ink,true));add(this,text("Academic & Careers · "+BuildConfig.VERSION_NAME,13,muted),2)};weight(header,brand);add(sheet,header,6)
  fun entry(name:String,icon:Int,action:()->Unit){add(sheet,button(name){dialog.dismiss();action()}.apply { gravity=Gravity.START or Gravity.CENTER_VERTICAL;iconGravity=MaterialButton.ICON_GRAVITY_START;setIconResource(icon);iconTint=ColorStateList.valueOf(link);iconPadding=dp(12) },6)}
  entry("Home",R.drawable.ic_home){resetHome()}
  entry("Archived notices",R.drawable.ic_archive){archive=true;savedOnly=false;detail="";kind="";query="";region="";subject="";subjectName="All subjects";page=1;listScroll=0;screen();refresh()}
  entry("Saved notices",R.drawable.ic_bookmark){savedOnly=true;detail="";listScroll=0;screen();refresh()}
  entry("Refresh",R.drawable.ic_refresh){refresh();loadTerms()}
  entry("Check for app updates",R.drawable.ic_refresh){checkUpdate(true)}
  entry("Visit website",R.drawable.ic_web){open(BuildConfig.BASE_URL)}
  entry("Contact",R.drawable.ic_web){open(BuildConfig.BASE_URL+"/contact")}
  entry("Privacy",R.drawable.ic_info){open(BuildConfig.BASE_URL+"/privacy")}
  entry("Terms",R.drawable.ic_info){open(BuildConfig.BASE_URL+"/terms")}
  val toggle=MaterialSwitch(this).apply { setText(R.string.dark_mode);setTextColor(ink);minHeight=dp(48);isChecked=dark;setOnCheckedChangeListener{_,checked->if(checked!=dark){captureQuery();prefs.edit().putBoolean("dark",checked).apply();dialog.dismiss();AppCompatDelegate.setDefaultNightMode(if(checked) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO)}} }
  add(sheet,toggle,10)
  val container=NestedScrollView(this).apply { addView(sheet) };dialog.setContentView(container);dialog.show()
 }
 private fun choose(isSubject:Boolean){
  val source=if(isSubject) terms else regions;val names=mutableListOf(if(isSubject)"All subjects" else "All states and UTs");val values=mutableListOf("")
  for(i in 0 until source.length()) { if(isSubject){val t=source.optJSONObject(i)?:continue;if(t.optString("kind")=="subject"){names.add(t.optString("name"));values.add(t.optString("id"))}}else{names.add(source.optString(i));values.add(source.optString(i))} }
  if(names.size==1) {Toast.makeText(this,"Filters unavailable. Refresh to try again.",Toast.LENGTH_LONG).show();loadTerms();return}
  val box=col().apply{setPadding(dp(16),0,dp(16),0)}
  val filter=EditText(this).apply{hint=if(isSubject)"Find a subject" else "Find a state";setSingleLine();minHeight=dp(48)}
  add(box,filter);val list=ListView(this);box.addView(list,LinearLayout.LayoutParams(-1,dp(300)))
  val adapter=ArrayAdapter(this,android.R.layout.simple_list_item_1,ArrayList(names));list.adapter=adapter
  val dialog=MaterialAlertDialogBuilder(this).setTitle(if(isSubject)"Subject" else "State or UT").setView(box).setNegativeButton("Cancel",null).create()
  filter.addTextChangedListener(object:android.text.TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){adapter.filter.filter(s)};override fun afterTextChanged(s:android.text.Editable?) {}})
  list.setOnItemClickListener{_,_,pos,_->val name=adapter.getItem(pos)?:return@setOnItemClickListener;val value=values[names.indexOf(name)];if(isSubject){subject=value;subjectName=name}else region=value;captureQuery();page=1;listScroll=0;dialog.dismiss();screen();refresh()}
  dialog.show()
 }
 private fun loadTerms(){pool.execute{
  fun apply(j:JSONObject){runOnUiThread{if(!isDestroyed){terms=j.optJSONArray("terms")?:JSONArray();regions=j.optJSONArray("regions")?:JSONArray()}}}
  store.cached("?view=terms")?.let{apply(it.body)}
  runCatching{store.fetch("?view=terms")}.onSuccess{apply(it)}
 }}
 private fun requestKey()=if(detail.isNotEmpty()) "?id="+Uri.encode(detail) else "?kind="+Uri.encode(kind)+"&q="+Uri.encode(query)+"&region="+Uri.encode(region)+"&subject="+Uri.encode(subject)+"&page=$page"+if(archive)"&archive=1" else ""
 private fun refresh(){
  if(!active||isDestroyed)return
  if(savedOnly&&detail.isEmpty()){renderSaved();swipe.isRefreshing=false;return}
  val token=++generation;val key=requestKey()
  if(key!=lastKey||lastBody==null)skeleton()
  swipe.isRefreshing=true
  pool.execute{
   val cached=store.cached(key)
   if(cached!=null)runOnUiThread{if(token==generation&&active)renderResponse(key,cached.body,"Showing saved data · checking for updates")}
   try{val fresh=store.fetch(key);runOnUiThread{if(token==generation&&active){swipe.isRefreshing=false;renderResponse(key,fresh,"")}}}
   catch(e:Exception){runOnUiThread{if(token==generation&&active){swipe.isRefreshing=false
    if(e is MissingNotice){lastBody=null;lastKey="";errorScreen("Notice unavailable","It may have been removed or unpublished.")}
    else if(cached!=null){val stamp=java.text.DateFormat.getDateTimeInstance().format(java.util.Date(cached.savedAt));renderResponse(key,cached.body,"Offline · last saved $stamp. Verify dates and availability online.")}
    else errorScreen("You're offline or Kynetra is unavailable","No saved copy for this view. Check your connection and retry.")
   }}}
  }
 }
 private fun renderResponse(key:String,j:JSONObject,message:String){lastKey=key;lastBody=j;lastMessage=message;render(j,message)}
 private fun skeleton(){
  results.removeAllViews()
  val loading=text("Loading notifications…",14,muted).apply { ViewCompat.setAccessibilityLiveRegion(this,ViewCompat.ACCESSIBILITY_LIVE_REGION_POLITE) };add(results,loading)
  repeat(if(detail.isEmpty())3 else 1){
   val p=panel();for(width in listOf(92,65,80)){val bar=View(this).apply{background=shape(line,0,4);importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO};val r=LinearLayout.LayoutParams((resources.displayMetrics.widthPixels*width/100-dp(48)).coerceAtLeast(dp(24)),dp(12));r.topMargin=dp(10);p.addView(bar,r)};add(results,p,10)
  }
 }
 private fun errorScreen(title:String,description:String){lastBody=null;lastKey="";lastMessage="";results.removeAllViews();val p=panel();add(p,heading(title,21));add(p,text(description,14,muted),8);add(p,button("Try again",true){refresh();loadTerms()},12);add(results,p)}
 private fun value(n:JSONObject,k:String)=if(n.isNull(k)) "" else n.optString(k,"")
 private fun term(n:JSONObject,k:String):String{val a=n.optJSONArray("terms")?:return "";return (0 until a.length()).mapNotNull{a.optJSONObject(it)?.takeIf{t->t.optString("kind")==k}?.optString("name")}.joinToString(", ")}
 private fun date(s:String)=runCatching{LocalDate.parse(s).format(DateTimeFormatter.ofPattern("d MMM yyyy",Locale.UK))}.getOrDefault(s)
 private fun deadline(n:JSONObject)=NoticeFormat.deadline(value(n,"status"),value(n,"closes"))
 private fun urgent(n:JSONObject)=value(n,"status")=="open"&&NoticeFormat.days(value(n,"closes"))?.let{it in 0L..7L}==true
 private fun banner(message:String){if(message.isNotEmpty())add(results,text(message,14,ink,true).apply{background=shape(warning);setPadding(dp(12),dp(10),dp(12),dp(10));ViewCompat.setAccessibilityLiveRegion(this,ViewCompat.ACCESSIBILITY_LIVE_REGION_POLITE)},6)}
 private fun render(j:JSONObject,message:String){
  val y=scroll.scrollY
  results.removeAllViews();banner(message)
  if(detail.isNotEmpty()){val n=j.optJSONObject("item");if(n==null)errorScreen("Notice unavailable","Please try again.")else drawDetail(n)}
  else{
   val list=j.optJSONArray("items")?:JSONArray();val notices=(0 until list.length()).mapNotNull{list.optJSONObject(it)}
   if(!archive){val closing=notices.filter{urgent(it)}.take(3);if(closing.isNotEmpty()){val p=panel(warning);add(p,text("Closing soon",15,ink,true));closing.forEach{n->add(p,button(value(n,"title")+" · "+deadline(n)){showDetail(value(n,"id"))},4)};add(results,p,8)}}
   add(results,heading(label(kind),22),12);add(results,text("${notices.size}${if(j.optBoolean("more")) "+" else ""} notices · page $page",13,muted),4)
   if(notices.isEmpty())add(results,text("No matching notices. Try different filters.",14,muted),12)
   notices.forEach{card(it)}
   val r=row()
   if(page>1)weight(r,button("Previous"){page--;scroll.scrollTo(0,0);refresh()},8)
   if(j.optBoolean("more"))weight(r,button("Next page"){page++;scroll.scrollTo(0,0);refresh()})
   if(r.childCount>0)add(results,r,12)
  }
  scroll.post{scroll.scrollTo(0,y)}
 }
 private fun card(n:JSONObject){
  val p=panel();val title=button(value(n,"title")){showDetail(value(n,"id"))}.apply{gravity=Gravity.START or Gravity.CENTER_VERTICAL;strokeWidth=0;setPadding(0,dp(8),0,dp(8));textSize=16f}
  add(p,title);val institution=term(n,"institution");if(institution.isNotEmpty())add(p,text(institution,14,ink),2)
  add(p,text(value(n,"region").ifEmpty{"All India"}+term(n,"subject").let{if(it.isEmpty())"" else " · Subject: $it"},13,muted),5)
  add(p,text(deadline(n)+value(n,"closes").let{if(it.isEmpty())"" else " · Last date "+date(it)},13,if(urgent(n))warn else muted,true),6)
  val controls=row();weight(controls,button("Share"){share(n)}.apply{contentDescription="Share "+value(n,"title")},8);val saved=bookmarks().has(value(n,"id"));weight(controls,button(if(saved)"Remove saved" else "Save"){toggleBookmark(n);if(savedOnly)renderSaved() else lastBody?.let{render(it,lastMessage)}});add(p,controls,10)
  add(results,p,8)
 }
 private fun drawDetail(n:JSONObject){
  add(results,text("Notifications / "+label(value(n,"kind")),13,muted));add(results,text(value(n,"status").uppercase(Locale.ROOT)+" · "+label(value(n,"kind")),13,link,true),8)
  add(results,heading(value(n,"title"),28),10);add(results,text(term(n,"institution").ifEmpty{value(n,"region")},15,muted),10)
  if(value(n,"closes").isNotEmpty())add(results,text(deadline(n)+". Last date: "+date(value(n,"closes"))+" (IST).",15,ink,true).apply{background=shape(warning);setPadding(dp(12),dp(12),dp(12),dp(12))},12)
  add(results,text(value(n,"description"),17,ink,false,true).apply{setTextIsSelectable(true)},16)
  fun action(key:String,label:String,primary:Boolean=false){val url=value(n,key);if(url.isNotEmpty())add(results,button(label,primary){open(if(url.startsWith("/")) BuildConfig.BASE_URL+url else url)},8)}
  action("official_url","Open official website",true);action("pdf_url","Read the notification PDF",value(n,"official_url").isEmpty());action("application_url","Official application page");action("amendment_url","Official amendment")
  add(results,button("Share notification"){share(n)},8);add(results,button(if(bookmarks().has(value(n,"id")))"Remove saved notice" else "Save notice"){toggleBookmark(n);lastBody?.let{render(it,lastMessage)}},8)
  val facts=panel();add(facts,heading("Key facts",20))
  listOf("Status" to deadline(n),"State / UT" to value(n,"region"),"Subject" to term(n,"subject"),"Qualification" to term(n,"qualification"),"Opens" to date(value(n,"opens")),"Last date" to date(value(n,"closes")),"Advertisement" to value(n,"reference"),"Verified" to date(value(n,"verified"))).forEach{(k,v)->if(v.isNotEmpty()){add(facts,text(k,13,muted),10);add(facts,text(v,15),2)}}
  add(results,facts,14)
 }
 private fun bookmarks()=runCatching{JSONObject(prefs.getString("bookmarks","{}")?:"{}")}.getOrElse{JSONObject()}
 private fun toggleBookmark(n:JSONObject){
  val id=value(n,"id");if(id.isEmpty())return;val saved=bookmarks()
  if(saved.has(id))saved.remove(id) else {
   if(saved.length()>=200){Toast.makeText(this,"Remove an older saved notice first.",Toast.LENGTH_SHORT).show();return}
   val summary=JSONObject();listOf("id","title","kind","region","closes","status","terms","path").forEach{if(n.has(it))summary.put(it,n.get(it))};saved.put(id,summary)
  }
  prefs.edit().putString("bookmarks",saved.toString()).apply()
 }
 private fun renderSaved(){results.removeAllViews();val saved=bookmarks();if(saved.length()==0)add(results,text("No saved notices yet.",15,muted));saved.keys().forEach{saved.optJSONObject(it)?.let{n->card(n)}}}
 private fun share(n:JSONObject){val path=value(n,"path");val url=if(path.startsWith("/notice/")) BuildConfig.BASE_URL+path else BuildConfig.BASE_URL+"/notification/"+Uri.encode(value(n,"id"));startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,value(n,"title")+"\n"+url),"Share notification"))}
 private var updateChecking=false
 private var updateDialog: androidx.appcompat.app.AlertDialog?=null
 private fun checkUpdate(manual:Boolean=false){
  if(updateChecking||updateDialog?.isShowing==true||installer.hasPending())return
  updateChecking=true
  pool.execute {
   val info=runCatching{UpdateChecks.read(this, manual)}.getOrNull()
   runOnUiThread {
    updateChecking=false
    if(!active||isDestroyed||isFinishing)return@runOnUiThread
    if(info==null){if(manual)Toast.makeText(this,"Unable to check updates. Try again later.",Toast.LENGTH_LONG).show();return@runOnUiThread}
    if(info.code<=BuildConfig.VERSION_CODE){if(manual)Toast.makeText(this,"You have the latest available version.",Toast.LENGTH_SHORT).show();return@runOnUiThread}
    if(info.url.isBlank()||!info.sha.matches(Regex("[a-fA-F0-9]{64}"))){if(manual)Toast.makeText(this,"No verified update package available.",Toast.LENGTH_LONG).show();return@runOnUiThread}
    val required=BuildConfig.VERSION_CODE<info.minimum||info.force
    val builder=MaterialAlertDialogBuilder(this).setTitle("Kynetra "+info.name+" is available")
      .setMessage(info.notes+ "\n\nDownload and verify the official APK before installation.")
      .setCancelable(!required)
      .setPositiveButton("Update now"){_,_->installer.download(info)}
    if(!required)builder.setNegativeButton("Later",null) else builder.setNegativeButton("Exit"){_,_->finish()}
    updateDialog=builder.create();updateDialog?.show()
   }
  }
 }
 private fun open(url:String){
  val uri=Uri.parse(url)
  if(uri.scheme !in listOf("https","http")||uri.host.isNullOrBlank()||uri.userInfo!=null){Toast.makeText(this,"Invalid source link.",Toast.LENGTH_LONG).show();return}
  try {
   val params=CustomTabColorSchemeParams.Builder().setToolbarColor(paper).setNavigationBarColor(paper).build()
   CustomTabsIntent.Builder().setDefaultColorSchemeParams(params).setColorScheme(if(dark) CustomTabsIntent.COLOR_SCHEME_DARK else CustomTabsIntent.COLOR_SCHEME_LIGHT).setShowTitle(true).build().launchUrl(this,uri)
  }catch(e:Exception){runCatching{startActivity(Intent(Intent.ACTION_VIEW,uri))}.onFailure{Toast.makeText(this,"No browser available for this link.",Toast.LENGTH_LONG).show()}}
 }
}
