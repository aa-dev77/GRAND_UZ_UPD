package com.grand.uz.launcher.activities;

import android.app.*;
import android.os.Bundle;
import android.content.Intent;
import com.grand.uz.launcher.util.ButtonAnimator;
import android.widget.*;
import android.view.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.lifecycle.ViewModelProvider;
import com.grand.uz.game.R;
import com.grand.uz.game.SAMP;
import com.grand.uz.game.BuildConfig;
import com.grand.uz.launcher.network.*;
import com.grand.uz.launcher.update.*;
import org.ini4j.Wini;
import java.io.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import retrofit2.*;

public final class HomeActivity extends AppCompatActivity {
 private static final String API="https://raw.githubusercontent.com/aa-dev77/GRAND_UZ_UPD/main/granduzapi.json";
 private static final ExecutorService IO=Executors.newSingleThreadExecutor();
 private TextView status;
 private EditText nick;
 private View action,loading,serverPicker;
 private TextView caption,percent;
 private ProgressBar progress;
 private File root,apk;
 private Links links;
 private int installed;
 private UpdateDownload download;
 private boolean apkUpdate;
 private void message(String text){Toast.makeText(this,text,Toast.LENGTH_SHORT).show();}
 @Override public void onWindowFocusChanged(boolean focus){
  super.onWindowFocusChanged(focus);
  if(focus)getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
 }
 @Override protected void onCreate(Bundle state){
  super.onCreate(state);
  root=getExternalFilesDir(null);apk=new File(getCacheDir(),"updates/GrandUZ.apk");
  setContentView(R.layout.launcher_home_activity);
  nick=findViewById(R.id.name);
  nick.setText(getPreferences(0).getString("nick",""));
  action=findViewById(R.id.play_btn);
  caption=findViewById(R.id.launch_play_caption);
  for(int id:new int[]{R.id.play_btn,R.id.donate_btn,R.id.log_btn,R.id.tg_btn,R.id.vk_btn,R.id.web_btn}){
   View v=findViewById(id);v.setOnTouchListener(new ButtonAnimator(this,v));
  }
  findViewById(R.id.donate_btn).setOnClickListener(v->message("Hisobni to‘ldirish hozircha mavjud emas."));
  findViewById(R.id.log_btn).setOnClickListener(v->{
   if(root==null)return;
   File f=new File(root,"samp_log.txt");if(!f.isFile())f=new File(root,"logcat.txt");
   if(!f.isFile()){message("O‘yin jurnali topilmadi.");return;}
   File source=f;
   IO.execute(()->{
    try{
     File copy=new File(getCacheDir(),"reports/"+source.getName());
     java.nio.file.Files.createDirectories(copy.getParentFile().toPath());
     java.nio.file.Files.copy(source.toPath(),copy.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
     Intent send=new Intent(Intent.ACTION_SEND).setType("text/plain");
     send.putExtra(Intent.EXTRA_STREAM,FileProvider.getUriForFile(this,getPackageName()+".fileprovider",copy));
     send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
     runOnUiThread(()->{if(!isDestroyed())startActivity(Intent.createChooser(send,"Jurnalni ulashish"));});
    }catch(Exception e){runOnUiThread(()->message("Jurnalni ochib bo'lmadi."));}
   });
  });
  for(int id:new int[]{R.id.tg_btn,R.id.vk_btn,R.id.web_btn})findViewById(id).setOnClickListener(v->message("GRAND UZ havolasi hali qo‘shilmagan."));
  serverPicker=getLayoutInflater().inflate(R.layout.launcher_choose_server_activity,null);
  serverPicker.setVisibility(View.GONE);serverPicker.setClickable(true);
  addContentView(serverPicker,new ViewGroup.LayoutParams(-1,-1));
  serverPicker.findViewById(R.id.back_btn).setOnClickListener(v->serverPicker.setVisibility(View.GONE));
  serverPicker.findViewById(R.id.server_one).setOnClickListener(v->{serverPicker.setVisibility(View.GONE);play();});
  for(int id:new int[]{R.id.server_two,R.id.server_three})serverPicker.findViewById(id).setOnClickListener(v->message("Bu server hozircha yopiq."));
  loading=getLayoutInflater().inflate(R.layout.launcher_load_game_activity,null);
  loading.setVisibility(View.GONE);loading.setClickable(true);
  addContentView(loading,new ViewGroup.LayoutParams(-1,-1));
  status=loading.findViewById(R.id.current_file);
  percent=loading.findViewById(R.id.download_progress_text);
  progress=loading.findViewById(R.id.download_progress_bar);
  caption.setText("Kuting…");action.setEnabled(false);
  if(root==null){message("Xotira topilmadi.");return;}
  download=new ViewModelProvider(this).get(UpdateDownload.class);
  apkUpdate=state!=null&&state.getBoolean("apk");
  download.percent.observe(this,n->{
   progress.setIndeterminate(n<0);if(n>=0)progress.setProgress(n);
   percent.setText(n<0?"":n+"%");
  });
  download.phase.observe(this,p->{
   if(p==null)return;
   switch(p){
    case DOWNLOAD:
    case UNPACK:
     loading.setVisibility(View.VISIBLE);
     action.setEnabled(false);nick.setEnabled(false);
     status.setText(p==UpdateDownload.Phase.UNPACK?"Kesh o‘rnatilmoqda…":"Yuklanmoqda…");
     if(p==UpdateDownload.Phase.UNPACK){percent.setText("");progress.setIndeterminate(true);}
     break;
    case ERROR:
     message(download.error==null || download.error.matches(".*[А-Яа-я].*")?"Yuklashda xato. Internet va bo‘sh joyni tekshiring.":download.error);
     ready("Qayta urinish","Qayta urinish",this::retry);break;
    case COMPLETE:
     if(apkUpdate)ready("APK yuklandi.","O‘rnatish",this::openApk);else retry();break;
    default:break;
   }
  });
  if(!stateBusy())check();
 }
 @Override protected void onSaveInstanceState(Bundle b){b.putBoolean("apk",apkUpdate);super.onSaveInstanceState(b);}
 private void ready(String text,String button,Runnable next){
  loading.setVisibility(View.GONE);nick.setEnabled(true);caption.setText(button);action.setContentDescription(text);action.setEnabled(true);action.setOnClickListener(v->next.run());
 }
 private boolean stateBusy(){return download.phase.getValue()!=null;}
 private void retry(){loading.setVisibility(View.GONE);download.resetResult();nick.setEnabled(true);action.setEnabled(false);progress.setIndeterminate(true);links=null;check();}
 @Override protected void onActivityResult(int code,int result,Intent data){
  super.onActivityResult(code,result,data);
  if(code==20 && result==RESULT_OK && data!=null && data.getData()!=null){
   String name=nickname();if(name==null||stateBusy())return;
   action.setEnabled(false);nick.setEnabled(false);
   download.local(getApplicationContext().getContentResolver(),data.getData(),root,name);
  }
 }
 private void choose(){if(nickname()!=null)startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),20);}
 private void check(){
  IO.execute(()->{
   installed=GameCache.installedVersion(root);
   if(!new File(root,"data/granduz2.id").isFile()) installed=0;
   ApiService.API.getLinks(API).enqueue(new Callback<Links>(){
    public void onResponse(Call<Links> c,Response<Links> r){
     if(isDestroyed())return;
     if(r.isSuccessful()&&r.body()!=null&&"grand-uz-2".equals(r.body().project))links=r.body();
     showStatus();
    }
    public void onFailure(Call<Links> c,Throwable t){if(!isDestroyed())showStatus();}
   });
  });
 }
 private void showStatus(){
  if(links!=null&&links.hasClientUpdate(BuildConfig.VERSION_CODE)){
    ready("Launcher yangilanishi mavjud.","Yuklash",()->fetch(true));return;}
  if(links!=null&&links.hasCacheUpdate(installed)){
    if(installed>0&&!links.canPatch(installed)){
      ready("Kesh v"+installed+" • Kichik yangilanish hozircha yo‘q","O‘ynash",this::servers);return;}
    if(installed>0 && nick.getText().toString().trim().matches("[A-Za-z][A-Za-z0-9]{1,10}_[A-Za-z][A-Za-z0-9]{1,10}") && !stateBusy()){
      fetch(false);return;
    }
    ready("Kesh v"+links.cacheVersion+" mavjud.",installed==0?"Keshni o‘rnatish":"Yangilash",()->fetch(false));return;}
  if(installed==0){ready("Kesh topilmadi. Telefoningizdan v20 arxivini tanlang.","Arxiv tanlash",this::choose);return;}
  ready("Kesh v"+installed+"  •  "+(links==null?"Mahalliy nusxa":"Tayyor"),"O‘ynash",this::servers);
 }
 private String nickname(){
  String name=nick.getText().toString().trim();
  if(!name.matches("[A-Za-z][A-Za-z0-9]{1,10}_[A-Za-z][A-Za-z0-9]{1,10}")){nick.setError("Masalan, Ali_Valiyev");return null;}
  getPreferences(0).edit().putString("nick",name).apply();return name;
 }
 private void fetch(boolean client){
  String name=client?"":nickname();if(name==null)return;
  boolean patch=!client&&links.canPatch(installed);
  String url=client?links.clientUrl:patch?links.patchUrl:links.cacheUrl;
  String hash=client?links.clientHash:patch?links.patchHash:links.cacheHash;
  if(!Links.isHttps(url)||hash==null||!hash.matches("[0-9a-fA-F]{64}")){message("Yangilanish manzili yoki SHA-256 noto‘g‘ri.");return;}
  apkUpdate=client;action.setEnabled(false);nick.setEnabled(false);progress.setIndeterminate(true);
  download.start(url,hash,client?apk:new File(root,"downloads/game.zip"),client?null:root,!patch && links.fullVersion>0 ? links.fullVersion : links.cacheVersion,patch?installed:0,name);
 }
 @Override public void onBackPressed(){
  if(serverPicker!=null && serverPicker.getVisibility()==View.VISIBLE){serverPicker.setVisibility(View.GONE);return;}
  super.onBackPressed();
 }
 private void servers(){
  if(nickname()==null)return;
  nick.clearFocus();
  android.view.inputmethod.InputMethodManager keyboard=(android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
  if(keyboard!=null)keyboard.hideSoftInputFromWindow(nick.getWindowToken(),0);
  serverPicker.setVisibility(View.VISIBLE);
 }
 private void play(){
  String name=nickname();if(name==null)return;
  action.setEnabled(false);caption.setText("Kuting…");
  IO.execute(()->{
   try{
    Wini ini=new Wini(new File(root,"SAMP/settings.ini"));ini.put("client","name",name);ini.put("client","host","141.145.156.162");ini.put("client","port",7777);ini.store();
    GameCache.prepareCollisionCache(root);
    runOnUiThread(()->{if(!isDestroyed()){startActivity(new Intent(this,SAMP.class));finish();}});
   }catch(Exception e){runOnUiThread(()->ready("Sozlamalar saqlanmadi.","Qayta urinish",this::play));}
  });
 }
 private void openApk(){
  try{Intent i=new Intent(Intent.ACTION_VIEW);i.setDataAndType(FileProvider.getUriForFile(this,getPackageName()+".fileprovider",apk),"application/vnd.android.package-archive");i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(i);}
  catch(Exception e){message("APK o‘rnatish uchun ruxsatni tekshiring.");}
 }
}
