package com.wawahk.chinatravel;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.webkit.*;
import android.provider.MediaStore;
import android.graphics.Bitmap;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.translate.*;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions;
import org.json.JSONObject;
import java.util.*;

public class MainActivity extends Activity {
 WebView web;
 TextToSpeech tts;
 static final int SPEECH=11,PICK=12,CAMERA=13;
 ValueCallback<Uri[]> fileCallback;

 public void onCreate(Bundle b){
  super.onCreate(b);
  getWindow().getDecorView().setSystemUiVisibility(5894|1024|512);
  web=new WebView(this);
  web.setBackgroundColor(0xfffff3fa);
  web.getSettings().setJavaScriptEnabled(true);
  web.getSettings().setDomStorageEnabled(true);
  web.addJavascriptInterface(new Bridge(),"App");
  web.setWebChromeClient(new WebChromeClient(){
   public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams p){
    fileCallback=cb;
    Intent i=new Intent(Intent.ACTION_GET_CONTENT); i.setType("image/*");
    startActivityForResult(i,PICK); return true;
   }
  });
  setContentView(web);
  web.loadUrl("file:///android_asset/www/index.html");
  tts=new TextToSpeech(this,s->{if(s==TextToSpeech.SUCCESS)tts.setLanguage(Locale.SIMPLIFIED_CHINESE);});
 }

 class Bridge {
  @JavascriptInterface public void speak(String s){runOnUiThread(()->{if(tts!=null)tts.speak(s,TextToSpeech.QUEUE_FLUSH,null,"cn");});}
  @JavascriptInterface public void listen(String lang){
   runOnUiThread(()->{
    try{
     Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
     i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
     i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,lang.equals("zh")?"zh-CN":"th-TH");
     i.putExtra(RecognizerIntent.EXTRA_PROMPT,lang.equals("zh")?"请说中文":"พูดภาษาไทยได้เลย");
     startActivityForResult(i,SPEECH);
    }catch(Exception e){web.evaluateJavascript("window.onSpeechResult('อุปกรณ์นี้ยังไม่รองรับ')",null);}
   });
  }
  @JavascriptInterface public void translate(String text,String source){
   String from=source.equals("zh")?TranslateLanguage.CHINESE:TranslateLanguage.THAI;
   String to=source.equals("zh")?TranslateLanguage.THAI:TranslateLanguage.CHINESE;
   Translator translator=Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build());
   translator.downloadModelIfNeeded(new DownloadConditions.Builder().build())
    .addOnSuccessListener(v->translator.translate(text)
     .addOnSuccessListener(out->{sendTranslation(out,null);translator.close();})
     .addOnFailureListener(e->{sendTranslation(null,"แปลไม่สำเร็จ กรุณาลองใหม่เมื่อมีอินเทอร์เน็ต");translator.close();}))
    .addOnFailureListener(e->{sendTranslation(null,"ดาวน์โหลดโมเดลภาษาไม่สำเร็จ กรุณาเชื่อมต่ออินเทอร์เน็ตแล้วลองใหม่");translator.close();});
  }
  @JavascriptInterface public void downloadModels(){
   String[] langs={TranslateLanguage.THAI,TranslateLanguage.CHINESE};
   for(String language:langs){
    Translator tr=Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(language).setTargetLanguage(language.equals(TranslateLanguage.THAI)?TranslateLanguage.CHINESE:TranslateLanguage.THAI).build());
    tr.downloadModelIfNeeded(new DownloadConditions.Builder().build())
     .addOnSuccessListener(v->{tr.close();web.post(()->web.evaluateJavascript("window.modelStatus('ดาวน์โหลดชุดภาษาเรียบร้อยแล้ว ใช้งานออฟไลน์ได้')",null));})
     .addOnFailureListener(e->{tr.close();web.post(()->web.evaluateJavascript("window.modelStatus('ดาวน์โหลดไม่สำเร็จ กรุณาลองใหม่เมื่อเชื่อมต่ออินเทอร์เน็ต')",null));});
   }
  }
  @JavascriptInterface public void captureImage(){
   runOnUiThread(()->{
    Intent i=new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
    if(i.resolveActivity(getPackageManager())!=null)startActivityForResult(i,CAMERA);
    else web.evaluateJavascript("window.onOcrResult('')",null);
   });
  }
  @JavascriptInterface public void dial(String n){runOnUiThread(()->startActivity(new Intent(Intent.ACTION_DIAL,Uri.parse("tel:"+n))));}
  @JavascriptInterface public void share(String s){runOnUiThread(()->{Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,s);startActivity(Intent.createChooser(i,"แชร์ที่อยู่"));});}
 }

 void sendTranslation(String text,String error){
  String a=text==null?"null":JSONObject.quote(text), b=error==null?"null":JSONObject.quote(error);
  runOnUiThread(()->web.evaluateJavascript("window.onTranslationResult("+a+","+b+")",null));
 }
 void recognizeImage(Uri uri){
  try{recognizeImage(InputImage.fromFilePath(this,uri));}
  catch(Exception e){web.evaluateJavascript("window.onOcrResult('')",null);}
 }
 void recognizeImage(Bitmap bitmap){
  try{recognizeImage(InputImage.fromBitmap(bitmap,0));}
  catch(Exception e){web.evaluateJavascript("window.onOcrResult('')",null);}
 }
 void recognizeImage(InputImage image){
  try{
   TextRecognition.getClient(new ChineseTextRecognizerOptions.Builder().build()).process(image)
    .addOnSuccessListener(result->{
     String text=result.getText();
     String safe=JSONObject.quote(text==null?"":text);
     runOnUiThread(()->web.evaluateJavascript("window.onOcrResult("+safe+")",null));
    })
    .addOnFailureListener(e->runOnUiThread(()->web.evaluateJavascript("window.onOcrResult('')",null)));
  }catch(Exception e){web.evaluateJavascript("window.onOcrResult('')",null);}
 }
 protected void onActivityResult(int r,int c,Intent d){
  super.onActivityResult(r,c,d);
  if(r==SPEECH){
   String s="";
   if(c==RESULT_OK&&d!=null){ArrayList<String>a=d.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);if(a!=null&&!a.isEmpty())s=a.get(0);}
   web.evaluateJavascript("window.onSpeechResult("+JSONObject.quote(s)+")",null);
  }
  if(r==PICK){
   Uri u=c==RESULT_OK&&d!=null?d.getData():null;
   if(u!=null)recognizeImage(u);
   if(fileCallback!=null){fileCallback.onReceiveValue(u==null?null:new Uri[]{u});fileCallback=null;}
  }
  if(r==CAMERA){
   Bitmap image=c==RESULT_OK&&d!=null&&d.getExtras()!=null?(Bitmap)d.getExtras().get("data"):null;
   if(image!=null)recognizeImage(image);else web.evaluateJavascript("window.onOcrResult('')",null);
  }
 }
 public void onBackPressed(){web.evaluateJavascript("window.backPage()",null);}
 protected void onDestroy(){if(tts!=null){tts.stop();tts.shutdown();}super.onDestroy();}
}
