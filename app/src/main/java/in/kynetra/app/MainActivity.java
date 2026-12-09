package in.kynetra.app;

import android.app.*;
import android.os.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
 static final String BASE="https://kynetra.in", API=BASE+"/api/public-notices";
 static final String[] KEYS={"phd","project","central","state"};
 static final String[] LABELS={"PhD admissions","Research projects","Central government","State and UT government"};
 final ExecutorService pool=Executors.newFixedThreadPool(3);
 final Handler handler=new Handler(Looper.getMainLooper());
 final Runnable tick=new Runnable(){public void run(){refresh(true);loadTerms();handler.postDelayed(this,60000);}};
 boolean dark,archive,visible,more; int generation=0,page=1;
 String kind="phd",query="",region="",subject="",subjectName="All subjects",detailId="";
 JSONArray terms=new JSONArray(),regions=new JSONArray(),items=new JSONArray();
 LinearLayout root,body,results; ScrollView scroll; EditText search; TextView state;
 int bg,paper,ink,muted,line,blue,link,warn,warnBg;
 @Override public void onCreate(Bundle b){super.onCreate(b);dark=getPreferences(0).getBoolean("dark",false);
 if(b!=null){kind=b.getString("kind","phd");query=b.getString("q","");region=b.getString("region","");subject=b.getString("subject","");subjectName=b.getString("subjectName","All subjects");archive=b.getBoolean("archive");page=b.getInt("page",1);detailId=b.getString("detail","");}
 if(detailId.isEmpty())home();else detailShell();}
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("kind",kind);b.putString("q",query);b.putString("region",region);b.putString("subject",subject);b.putString("subjectName",subjectName);b.putBoolean("archive",archive);b.putInt("page",page);b.putString("detail",detailId);}
 @Override protected void onResume(){super.onResume();visible=true;refresh(false);loadTerms();handler.removeCallbacks(tick);handler.postDelayed(tick,60000);}
 @Override protected void onPause(){visible=false;handler.removeCallbacks(tick);super.onPause();}
 @Override protected void onDestroy(){generation++;handler.removeCallbacks(tick);pool.shutdownNow();super.onDestroy();}
 int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 int c(String x){return Color.parseColor(x);}
 void palette(){bg=c(dark?"#141b27":"#f0f2f5");paper=c(dark?"#202a3b":"#ffffff");ink=c(dark?"#edf2fb":"#192332");muted=c(dark?"#b2c0d4":"#53647c");line=c(dark?"#41516b":"#d6dde7");blue=c("#24449a");link=c(dark?"#a8c1ff":"#24449a");warn=c(dark?"#ffbf69":"#9a5100");warnBg=c(dark?"#42311d":"#fff0d5");}
 GradientDrawable shape(int fill,int stroke,int radius){GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(1),stroke);return d;}
 LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
 LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 TextView text(String s,int size,int color,boolean bold,boolean serif){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setTypeface(serif?Typeface.SERIF:Typeface.SANS_SERIF,bold?Typeface.BOLD:Typeface.NORMAL);t.setLineSpacing(dp(2),1);return t;}
 void add(LinearLayout l,View v,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);l.addView(v,p);}
 void weighted(LinearLayout l,View v,int gap){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMarginEnd(dp(gap));l.addView(v,p);}
 TextView button(String s,boolean primary,Runnable action){TextView t=text(s,13,primary?Color.WHITE:link,true,false);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(46));t.setPadding(dp(10),dp(10),dp(10),dp(10));t.setBackground(shape(primary?blue:paper,primary?0:line,5));t.setOnClickListener(v->action.run());t.setFocusable(true);return t;}
 void base(){palette();root=col();root.setBackgroundColor(bg);getWindow().setStatusBarColor(paper);getWindow().setNavigationBarColor(paper);
 root.setOnApplyWindowInsetsListener((v,i)->{if(Build.VERSION.SDK_INT>=30){android.graphics.Insets a=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(a.left,a.top,a.right,a.bottom);}return i;});
 if(Build.VERSION.SDK_INT>=30){getWindow().setDecorFitsSystemWindows(false);}getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);setContentView(root);root.requestApplyInsets();
 LinearLayout head=row();head.setBackgroundColor(paper);head.setPadding(dp(14),dp(6),dp(10),dp(6));
 ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.kynetra);logo.setContentDescription("Kynetra");head.addView(logo,new LinearLayout.LayoutParams(dp(32),dp(32)));
 TextView title=text("Kynetra",18,ink,true,false);title.setPadding(dp(8),0,0,0);head.addView(title,new LinearLayout.LayoutParams(0,-2,1));title.setOnClickListener(v->goHome());
 TextView menu=button("Menu",false,this::menu);head.addView(menu);TextView theme=button(dark?"Light mode":"Dark mode",false,()->{dark=!dark;getPreferences(0).edit().putBoolean("dark",dark).apply();if(detailId.isEmpty())home();else detailShell();refresh(false);});LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-2,-2);tp.leftMargin=dp(6);head.addView(theme,tp);add(root,head,0);
 scroll=new ScrollView(this);scroll.setFillViewport(true);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));body=col();body.setPadding(dp(14),dp(10),dp(14),dp(24));scroll.addView(body);
 }
 void menu(){String[] a={"Home","Archived notices","Refresh","Visit website","Contact","Privacy","Terms"};new AlertDialog.Builder(this).setTitle("Kynetra").setItems(a,(d,i)->{switch(i){case 0:archive=false;goHome();break;case 1:archive=true;kind="";page=1;goHome();break;case 2:refresh(false);loadTerms();break;default:open(BASE+new String[]{"","","","","/contact","/privacy","/terms"}[i]);}}).show();}
 void goHome(){detailId="";home();refresh(false);}
 String label(String k){for(int i=0;i<KEYS.length;i++)if(KEYS[i].equals(k))return LABELS[i];return "All notifications";}
 void home(){generation++;base();add(body,text(archive?"Archived notifications":"PhD admissions, research posts and government jobs in India",24,ink,true,true),0);
 add(body,text("We read the official notices so you don’t have to. Every entry links to its official source.",13,muted,false,false),8);
 for(int i=0;i<2;i++){LinearLayout r=row();for(int j=0;j<2;j++){final int n=i*2+j;weighted(r,button(LABELS[n],kind.equals(KEYS[n]),()->{kind=kind.equals(KEYS[n])?"":KEYS[n];page=1;home();refresh(false);}),j==0?8:0);}add(body,r,8);}
 search=new EditText(this);search.setSingleLine(true);search.setTextSize(14);search.setTextColor(ink);search.setHintTextColor(muted);search.setHint("Search by title, institute or subject");search.setText(query);search.setPadding(dp(12),dp(12),dp(12),dp(12));search.setBackground(shape(paper,line,5));search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);search.setOnEditorActionListener((v,a,e)->{submit();return true;});add(body,search,12);
 LinearLayout r=row();weighted(r,button(region.isEmpty()?"All states and UTs  ▾":region+"  ▾",false,()->choose(false)),8);TextView go=button("Search",true,this::submit);r.addView(go,new LinearLayout.LayoutParams(dp(104),-2));add(body,r,8);
 results=col();add(body,results,12);drawResults("Loading notifications…");}
 void submit(){query=search.getText().toString().trim();if(query.length()>250)query=query.substring(0,250);((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(search.getWindowToken(),0);page=1;refresh(false);}
 void choose(boolean subj){ArrayList<String> names=new ArrayList<>(),values=new ArrayList<>();names.add(subj?"All subjects":"All states and UTs");values.add("");
 JSONArray arr=subj?terms:regions;for(int i=0;i<arr.length();i++){if(subj){JSONObject t=arr.optJSONObject(i);if(t!=null&&"subject".equals(t.optString("kind"))){names.add(t.optString("name"));values.add(t.optString("id"));}}else{names.add(arr.optString(i));values.add(arr.optString(i));}}
 if(names.size()==1){Toast.makeText(this,"Filters are loading. Please retry.",Toast.LENGTH_SHORT).show();loadTerms();return;}
 LinearLayout box=col();box.setPadding(dp(14),0,dp(14),0);EditText filter=new EditText(this);filter.setSingleLine(true);filter.setHint(subj?"Find a subject":"Find a state");box.addView(filter);ListView list=new ListView(this);box.addView(list,new LinearLayout.LayoutParams(-1,dp(340)));ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,new ArrayList<>(names));list.setAdapter(adapter);AlertDialog dialog=new AlertDialog.Builder(this).setTitle(subj?"Subject":"State or UT").setView(box).setNegativeButton("Cancel",null).create();
 filter.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){adapter.getFilter().filter(s);}public void afterTextChanged(android.text.Editable e){}});
 list.setOnItemClickListener((p,v,pos,id)->{String name=adapter.getItem(pos),value=values.get(names.indexOf(name));if(subj){subject=value;subjectName=name;}else region=value;query=search.getText().toString().trim();if(query.length()>250)query=query.substring(0,250);page=1;dialog.dismiss();home();refresh(false);});dialog.show();}
 void loadTerms(){pool.execute(()->{try{JSONObject j=get("?view=terms");runOnUiThread(()->{if(!isDestroyed()){terms=j.optJSONArray("terms");regions=j.optJSONArray("regions");if(terms==null)terms=new JSONArray();if(regions==null)regions=new JSONArray();}});}catch(Exception ignored){}});}
 String val(JSONObject n,String k){return n.isNull(k)?"":n.optString(k,"");}
 String term(JSONObject n,String k){JSONArray a=n.optJSONArray("terms");ArrayList<String> names=new ArrayList<>();if(a!=null)for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);if(t!=null&&k.equals(t.optString("kind")))names.add(t.optString("name"));}return String.join(", ",names);}
 String date(String s){try{return LocalDate.parse(s).format(DateTimeFormatter.ofPattern("d MMM yyyy",Locale.UK));}catch(Exception e){return s;}}
 long days(JSONObject n){try{return ChronoUnit.DAYS.between(LocalDate.now(ZoneId.of("Asia/Kolkata")),LocalDate.parse(val(n,"closes")));}catch(Exception e){return Long.MAX_VALUE;}}
 String deadline(JSONObject n){if("archived".equals(val(n,"status")))return "Closed";if("upcoming".equals(val(n,"status")))return "Upcoming";long d=days(n);return d==Long.MAX_VALUE?"Deadline not stated":d<0?"Closed":d==0?"Closes today":d==1?"1 day left":d+" days left";}
 LinearLayout panel(int fill){LinearLayout p=col();p.setBackground(shape(fill,line,5));p.setPadding(dp(14),dp(12),dp(14),dp(12));return p;}
 void drawResults(String message){if(results==null)return;results.removeAllViews();
 if(!archive&&message.isEmpty()){LinearLayout urgent=panel(warnBg);int count=0;add(urgent,text("Closing soon",13,ink,true,false),0);for(int i=0;i<items.length()&&count<3;i++){JSONObject n=items.optJSONObject(i);if(n!=null&&"open".equals(val(n,"status"))&&days(n)>=0&&days(n)<=7){TextView t=text(val(n,"title")+" ("+deadline(n)+")",13,link,false,false);t.setOnClickListener(v->showDetail(val(n,"id")));add(urgent,t,5);count++;}}if(count>0)add(results,urgent,0);}
 LinearLayout filters=row();filters.setBackground(shape(paper,line,5));filters.setPadding(dp(10),0,dp(4),0);weighted(filters,text("Subject   "+subjectName,13,ink,true,false),4);filters.addView(button("Change",false,()->choose(true)));add(results,filters,8);
 LinearLayout heading=row();weighted(heading,text(label(kind),21,ink,true,true),4);heading.addView(text(message.isEmpty()?items.length()+(more?"+":"")+" notices":"",12,muted,false,false));add(results,heading,16);
 if(!message.isEmpty()){add(results,text(message,14,muted,false,false),10);add(results,button("Refresh",false,()->refresh(false)),8);return;}
 if(items.length()==0)add(results,text("No matching notices. Change the filters or search.",14,muted,false,false),12);
 for(int i=0;i<items.length();i++){JSONObject n=items.optJSONObject(i);if(n==null)continue;LinearLayout card=panel(paper);add(card,text(val(n,"title"),16,link,true,false),0);String institution=term(n,"institution");if(!institution.isEmpty())add(card,text(institution,13,ink,false,false),5);String meta=(val(n,"region").isEmpty()?"All India":val(n,"region"));String subs=term(n,"subject");if(!subs.isEmpty())meta+="  •  Subject: "+subs;add(card,text(meta,12,muted,false,false),5);add(card,text(deadline(n)+(val(n,"closes").isEmpty()?"":"    Last date "+date(val(n,"closes"))),12,days(n)<=7&&days(n)>=0?warn:muted,true,false),6);card.setOnClickListener(v->showDetail(val(n,"id")));card.setFocusable(true);add(results,card,7);}
 LinearLayout paging=row();if(page>1)weighted(paging,button("Previous page",false,()->{page--;refresh(false);scroll.smoothScrollTo(0,0);}),8);if(more)weighted(paging,button("Next page",false,()->{page++;refresh(false);scroll.smoothScrollTo(0,0);}),0);if(paging.getChildCount()>0)add(results,paging,12);add(results,button("Refresh",false,()->refresh(false)),12);}
 void showDetail(String id){if(id.isEmpty())return;detailId=id;detailShell();refresh(false);}
 void detailShell(){generation++;base();state=text("Loading notification…",14,muted,false,false);add(body,button("‹ Back to notifications",false,this::goHome),0);add(body,state,12);}
 void drawDetail(JSONObject n){int y=scroll.getScrollY();body.removeAllViews();add(body,button("‹ Back to notifications",false,this::goHome),0);add(body,text("Notifications / "+label(val(n,"kind")),12,muted,false,false),12);TextView badge=text(val(n,"status").toUpperCase(Locale.ROOT)+"   •   "+label(val(n,"kind")),12,link,true,false);add(body,badge,10);add(body,text(val(n,"title"),28,ink,true,true),10);
 add(body,text(term(n,"institution").isEmpty()?val(n,"region"):term(n,"institution"),14,muted,false,false),12);
 if(!val(n,"closes").isEmpty()){TextView notice=text(deadline(n)+". Last date to apply: "+date(val(n,"closes"))+" (IST).",14,ink,true,false);notice.setPadding(dp(12),dp(12),dp(12),dp(12));notice.setBackground(shape(warnBg,0,5));add(body,notice,10);}
 TextView desc=text(val(n,"description"),17,ink,false,true);desc.setTextIsSelectable(true);add(body,desc,16);
 action(n,"official_url","Open official website",true);action(n,"pdf_url","Read the notification PDF",val(n,"official_url").isEmpty());action(n,"application_url","Official application page",false);action(n,"amendment_url","Official amendment",false);
 add(body,button("Share notification",false,()->{Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,val(n,"title")+"\n"+BASE+val(n,"path"));startActivity(Intent.createChooser(i,"Share notification"));}),8);
 LinearLayout facts=panel(paper);add(facts,text("Key facts",19,ink,true,false),0);fact(facts,"Status",val(n,"status"));fact(facts,"State / UT",val(n,"region"));fact(facts,"Subject",term(n,"subject"));fact(facts,"Qualification",term(n,"qualification"));fact(facts,"Opens",date(val(n,"opens")));fact(facts,"Last date",date(val(n,"closes")));fact(facts,"Advertisement",val(n,"reference"));fact(facts,"Verified",date(val(n,"verified")));add(body,facts,14);add(body,button("Refresh",false,()->refresh(false)),10);scroll.post(()->scroll.scrollTo(0,y));}
 void fact(LinearLayout p,String k,String v){if(v.isEmpty())return;add(p,text(k,12,muted,false,false),10);add(p,text(v,14,ink,false,false),2);}
 void action(JSONObject n,String key,String label,boolean primary){String u=val(n,key);if(!u.isEmpty())add(body,button(label,primary,()->open(u.startsWith("/")?BASE+u:u)),8);}
 void open(String u){try{Uri uri=Uri.parse(u);if(!"https".equalsIgnoreCase(uri.getScheme())&&!"http".equalsIgnoreCase(uri.getScheme()))throw new Exception();startActivity(new Intent(Intent.ACTION_VIEW,uri));}catch(Exception e){Toast.makeText(this,"No browser available for this link.",Toast.LENGTH_LONG).show();}}
 String enc(String s){return Uri.encode(s);}
 JSONObject get(String path)throws Exception{HttpURLConnection connection=(HttpURLConnection)new URL(API+path).openConnection();connection.setConnectTimeout(12000);connection.setReadTimeout(15000);connection.setRequestProperty("Accept","application/json");connection.setUseCaches(false);connection.setInstanceFollowRedirects(false);
 try{int status=connection.getResponseCode();if(status!=200)throw new IOException(status==404?"Notification unavailable.":"Cannot reach Kynetra (HTTP "+status+").");
 try(InputStream in=connection.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1){if(out.size()+n>4000000)throw new IOException("Response too large.");out.write(buffer,0,n);}JSONObject j=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));if(j.optInt("version")!=1)throw new IOException("Unsupported API response.");return j;}
 }finally{connection.disconnect();}}
 void refresh(boolean quiet){if(!visible||isDestroyed())return;int token=++generation;String id=detailId;String params=id.isEmpty()?"?kind="+enc(kind)+"&q="+enc(query)+"&region="+enc(region)+"&subject="+enc(subject)+"&page="+page+(archive?"&archive=1":""):"?id="+enc(id);
 if(!quiet&&id.isEmpty())drawResults("Loading notifications…");
 pool.execute(()->{try{JSONObject j=get(params);runOnUiThread(()->{if(token!=generation||!visible||isDestroyed())return;if(id.isEmpty()){items=j.optJSONArray("items");if(items==null)items=new JSONArray();more=j.optBoolean("more");drawResults("");}else{JSONObject n=j.optJSONObject("item");if(n!=null)drawDetail(n);}});}catch(Exception e){runOnUiThread(()->{if(token!=generation||!visible||isDestroyed())return;String msg=e.getMessage();if(msg==null||!msg.startsWith("Notification unavailable."))msg="Unable to load live notifications. Check your internet connection and retry.";if(id.isEmpty())drawResults(msg);else{detailShell();state.setText(msg);add(body,button("Retry",true,()->refresh(false)),10);}});}});}
 @Override public void onBackPressed(){if(!detailId.isEmpty()){goHome();return;}super.onBackPressed();}
}
