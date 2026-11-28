package com.wawahk.chinatravel;
import android.app.*;import android.content.*;import android.net.Uri;import android.os.*;import android.speech.RecognizerIntent;import android.speech.tts.TextToSpeech;import android.webkit.*;import java.util.*;
public class MainActivity extends Activity {
 WebView web;TextToSpeech tts;static final int SPEECH=11,PICK=12;ValueCallback<Uri[]> fileCallback;
 public void onCreate(Bundle b){super.onCreate(b);getWindow().getDecorView().setSystemUiVisibility(5894|1024|512);web=new WebView(this);web.setBackgroundColor(0xfffff3fa);web.getSettings().setJavaScriptEnabled(true);web.getSettings().setDomStorageEnabled(true);web.addJavascriptInterface(new Bridge(),"App");web.setWebChromeClient(new WebChromeClient(){public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams p){fileCallback=cb;Intent i=new Intent(Intent.ACTION_GET_CONTENT);i.setType("image/*");startActivityForResult(i,PICK);return true;}});setContentView(web);web.loadUrl("file:///android_asset/www/index.html");tts=new TextToSpeech(this,s->{if(s==TextToSpeech.SUCCESS)tts.setLanguage(Locale.SIMPLIFIED_CHINESE);});}
 class Bridge {
  @JavascriptInterface public void speak(String s){runOnUiThread(()->{if(tts!=null)tts.speak(s,TextToSpeech.QUEUE_FLUSH,null,"cn");});}
  @JavascriptInterface public void listen(){runOnUiThread(()->{try{Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"th-TH");i.putExtra(RecognizerIntent.EXTRA_PROMPT,"พูดภาษาไทยได้เลย");startActivityForResult(i,SPEECH);}catch(Exception e){web.evaluateJavascript("window.onSpeechResult('อุปกรณ์นี้ยังไม่รองรับ')",null);}});}
  @JavascriptInterface public void dial(String n){runOnUiThread(()->startActivity(new Intent(Intent.ACTION_DIAL,Uri.parse("tel:"+n))));}
  @JavascriptInterface public void share(String s){runOnUiThread(()->{Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,s);startActivity(Intent.createChooser(i,"แชร์ที่อยู่"));});}
  @JavascriptInterface public void pickImage(){runOnUiThread(()->{Intent i=new Intent(Intent.ACTION_GET_CONTENT);i.setType("image/*");startActivityForResult(i,PICK);});}
 }
 protected void onActivityResult(int r,int c,Intent d){super.onActivityResult(r,c,d);if(r==SPEECH){String s="";if(c==RESULT_OK&&d!=null){ArrayList<String>a=d.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);if(a!=null&&!a.isEmpty())s=a.get(0);}String x=s.replace("\\","\\\\").replace("'","\\'");web.evaluateJavascript("window.onSpeechResult('"+x+"')",null);}if(r==PICK&&fileCallback!=null){Uri u=c==RESULT_OK&&d!=null?d.getData():null;fileCallback.onReceiveValue(u==null?null:new Uri[]{u});fileCallback=null;}}
 public void onBackPressed(){web.evaluateJavascript("window.backPage()",null);}protected void onDestroy(){if(tts!=null){tts.stop();tts.shutdown();}super.onDestroy();}
}
