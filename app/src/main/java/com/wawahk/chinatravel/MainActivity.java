package com.wawahk.chinatravel;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.RecognitionListener;
import android.speech.tts.TextToSpeech;
import android.webkit.*;
import android.provider.MediaStore;
import android.graphics.Bitmap;
import androidx.core.content.FileProvider;
import java.io.File;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.translate.*;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions;
import org.json.JSONObject;
import java.util.*;

public class MainActivity extends Activity {
 android.widget.FrameLayout root,livePanel;
 android.view.TextureView liveTexture;
 android.widget.TextView liveText;
 android.hardware.Camera liveCamera;
 boolean liveWanted=false,frameBusy=false,liveReady=false;
 int liveEpoch=0,liveRotation=90;
 long lastFrame=0;
 String lastLiveText="",lastLiveOutput="";
 com.google.mlkit.vision.text.TextRecognizer liveReader;
 Translator liveTranslator;
 WebView web;
 TextToSpeech tts;
 static final int PICK=12,CAMERA=13,MIC_PERMISSION=30;
 ValueCallback<Uri[]> fileCallback;
 Uri cameraOutputUri,pendingGalleryUri;
 double liveX=.08,liveY=.29,liveW=.84,liveH=.265;
 double frac(double n,double fallback){return Double.isFinite(n)&&n>=0&&n<=1?n:fallback;}
 SpeechRecognizer speechRecognizer;
 String pendingLanguage="th";
 final Map<String,Translator> translatorCache=new HashMap<>();
 final Set<String> readyPairs=new HashSet<>(),downloadingPairs=new HashSet<>();
 final Map<String,ArrayList<TranslationRequest>> waitingTranslations=new HashMap<>();
 static class TranslationRequest { final String text,id; TranslationRequest(String t,String i){text=t;id=i;} }

 public void onCreate(Bundle b){
  super.onCreate(b);
  if(b!=null&&b.getString("cameraOutputUri")!=null)cameraOutputUri=Uri.parse(b.getString("cameraOutputUri"));
  getWindow().getDecorView().setSystemUiVisibility(5894|1024|512);
  web=new WebView(this);
  web.setBackgroundColor(0xfffff3fa);
  web.getSettings().setJavaScriptEnabled(true);
  web.getSettings().setDomStorageEnabled(true);
  web.addJavascriptInterface(new Bridge(),"App");
  web.setWebChromeClient(new WebChromeClient(){
   public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams p){
    fileCallback=cb; Intent i=new Intent(Intent.ACTION_GET_CONTENT); i.setType("image/*"); startActivityForResult(i,PICK); return true;
   }
  });
  root=new android.widget.FrameLayout(this);root.addView(web);setContentView(root); web.loadUrl("file:///android_asset/www/index.html");
  tts=new TextToSpeech(this,s->{if(s==TextToSpeech.SUCCESS)tts.setLanguage(Locale.SIMPLIFIED_CHINESE);});
 }

 class Bridge {
  @JavascriptInterface public void startLiveCamera(){runOnUiThread(()->{liveWanted=true;if(checkSelfPermission(android.Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.CAMERA},31);else startLive();});}
  @JavascriptInterface public void startLiveCameraIn(double x,double y,double w,double h){
   runOnUiThread(()->{liveX=frac(x,.08);liveY=frac(y,.29);liveW=Math.max(.1,Math.min(1-liveX,frac(w,.84)));liveH=Math.max(.1,Math.min(1-liveY,frac(h,.265)));
     if(checkSelfPermission(android.Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){liveWanted=true;requestPermissions(new String[]{android.Manifest.permission.CAMERA},31);}
     else {liveWanted=true;startLive();}
   });
  }
  @JavascriptInterface public void stopLiveCamera(){runOnUiThread(()->{liveWanted=false;stopLive();});}

  @JavascriptInterface public void copyText(String s){runOnUiThread(()->{
   android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
   if(clipboard!=null)clipboard.setPrimaryClip(android.content.ClipData.newPlainText("China Travel",s));
  });}
  @JavascriptInterface public void speak(String s){runOnUiThread(()->{if(tts!=null)tts.speak(s,TextToSpeech.QUEUE_FLUSH,null,"cn");});}
  @JavascriptInterface public void listen(String lang){
   runOnUiThread(()->{
    pendingLanguage=lang;
    if(Build.VERSION.SDK_INT>=23&&checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},MIC_PERMISSION);
    else startSpeechRecognition();
   });
  }
  @JavascriptInterface public void hideKeyboard(){
   runOnUiThread(()->{
    if(web==null)return;
    web.clearFocus();
    android.view.inputmethod.InputMethodManager imm=(android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
    if(imm!=null)imm.hideSoftInputFromWindow(web.getWindowToken(),0);
   });
  }
  @JavascriptInterface public void translate(String text,String source,String requestId){
   runOnUiThread(()->translateOnMain(text,source,requestId));
  }
  void translateOnMain(String text,String source,String requestId){
   String quick=requestId.startsWith("ocr-")?null:quickTranslate(text,source);
   if(quick!=null){sendTranslation(quick,null,requestId);return;}
   String from=source.equals("zh")?TranslateLanguage.CHINESE:TranslateLanguage.THAI;
   String to=source.equals("zh")?TranslateLanguage.THAI:TranslateLanguage.CHINESE;
   String key=from+"->"+to;
   Translator translator=translatorCache.get(key);
   if(translator==null){
    translator=Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build());
    translatorCache.put(key,translator);
   }
   TranslationRequest request=new TranslationRequest(text,requestId);
   if(readyPairs.contains(key)){runTranslation(translator,request);return;}
   ArrayList<TranslationRequest> waiting=waitingTranslations.get(key);
   if(waiting==null){waiting=new ArrayList<>();waitingTranslations.put(key,waiting);}
   waiting.add(request);
   if(downloadingPairs.contains(key))return;
   downloadingPairs.add(key);
   Translator cached=translator;
   cached.downloadModelIfNeeded(new DownloadConditions.Builder().build())
    .addOnSuccessListener(v->{
     downloadingPairs.remove(key);readyPairs.add(key);
     ArrayList<TranslationRequest> requests=waitingTranslations.remove(key);
     if(requests!=null)for(TranslationRequest item:requests)runTranslation(cached,item);
    })
    .addOnFailureListener(e->{
     downloadingPairs.remove(key);
     ArrayList<TranslationRequest> requests=waitingTranslations.remove(key);
     if(requests!=null)for(TranslationRequest item:requests)sendTranslation(null,"ดาวน์โหลดโมเดลแปลไม่สำเร็จ ตรวจอินเทอร์เน็ต แล้วลองดาวน์โหลดชุดภาษาในหน้าตั้งค่า",item.id);
    });
  }
  void runTranslation(Translator translator,TranslationRequest request){
   translator.translate(request.text)
    .addOnSuccessListener(out->sendTranslation(out,null,request.id))
    .addOnFailureListener(e->sendTranslation(null,"แปลไม่สำเร็จ กรุณาลองอีกครั้ง",request.id));
  }
  @JavascriptInterface public void downloadLanguage(String language){
   if("th".equals(language))downloadLanguageList(new String[]{TranslateLanguage.THAI});
   else if("zh".equals(language))downloadLanguageList(new String[]{TranslateLanguage.CHINESE});
  }
  @JavascriptInterface public void downloadModels(){ downloadLanguageList(new String[]{TranslateLanguage.THAI,TranslateLanguage.CHINESE}); }
  void downloadLanguageList(String[] langs){
   for(String language:langs){
    Translator tr=Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(language).setTargetLanguage(language.equals(TranslateLanguage.THAI)?TranslateLanguage.CHINESE:TranslateLanguage.THAI).build());
    tr.downloadModelIfNeeded(new DownloadConditions.Builder().build())
     .addOnSuccessListener(v->{tr.close();web.post(()->web.evaluateJavascript("window.modelStatus('ดาวน์โหลดชุดภาษาเรียบร้อยแล้ว ใช้งานออฟไลน์ได้')",null));})
     .addOnFailureListener(e->{tr.close();web.post(()->web.evaluateJavascript("window.modelStatus('ดาวน์โหลดไม่สำเร็จ กรุณาลองใหม่เมื่อเชื่อมต่ออินเทอร์เน็ต')",null));});
   }
  }
  @JavascriptInterface public void selectImage(){runOnUiThread(()->{liveWanted=false;stopLive();try{Intent i=new Intent(Intent.ACTION_GET_CONTENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK);}catch(Exception e){cameraError("เปิดอัลบั้มไม่สำเร็จ");}});}
  @JavascriptInterface public void captureImage(){
   runOnUiThread(()->{
    liveWanted=false;stopLive();
    try{
     Intent i=new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
     File dir=new File(getCacheDir(),"camera");
     if(!dir.exists()&&!dir.mkdirs())throw new java.io.IOException("Cannot create camera cache");
     File photo=new File(dir,"capture.jpg");
     if(photo.exists()&&!photo.delete())throw new java.io.IOException("Cannot replace camera image");
     cameraOutputUri=FileProvider.getUriForFile(MainActivity.this,getPackageName()+".fileprovider",photo);
     i.putExtra(MediaStore.EXTRA_OUTPUT,cameraOutputUri);
     i.setClipData(ClipData.newUri(getContentResolver(),"camera image",cameraOutputUri));
     i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
     startActivityForResult(i,CAMERA);
    }catch(Exception e){cameraOutputUri=null;cameraError("เปิดกล้องไม่สำเร็จ: "+e.getClass().getSimpleName());}
   });
  }
  @JavascriptInterface public void dial(String n){runOnUiThread(()->startActivity(new Intent(Intent.ACTION_DIAL,Uri.parse("tel:"+n))));}
  @JavascriptInterface public void share(String s){runOnUiThread(()->{Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,s);startActivity(Intent.createChooser(i,"แชร์ที่อยู่"));});}
 }

 
 String quickTranslate(String text,String source){
  String raw=text==null?"":java.text.Normalizer.normalize(text,java.text.Normalizer.Form.NFC);
  String s=raw.replaceAll("[\\s\\u200B-\\u200D\\uFEFF\\u00A0]+","").toLowerCase(Locale.ROOT);
   boolean eatingQuestion=s.matches(".*กิน(?:อันนี้|จานนี้|เมนูนี้|อาหารนี้|สิ่งนี้)?ได้(?:ไหม|มั้ย|หรือเปล่า|หรือไม่).*");
   if("zh".equals(source)){
   if((s.contains("我食素")||s.contains("食素")||s.contains("素食者")||s.contains("我吃素"))&&(s.contains("可以吃")||s.contains("能吃吗")||s.contains("能不能吃")))return "ฉันกินเจ/มังสวิรัติค่ะ จานนี้ฉันกินได้ไหมคะ";
   if((s.contains("我吃素")||s.contains("素食"))&&(s.contains("可以吃")||s.contains("能吃吗")||s.contains("能不能吃")))return "ฉันกินมังสวิรัติค่ะ จานนี้ฉันกินได้ไหมคะ";
   if((s.contains("我吃纯素")||s.contains("纯素"))&&(s.contains("可以吃")||s.contains("能吃吗")||s.contains("能不能吃")))return "ฉันกินวีแกนค่ะ จานนี้ฉันกินได้ไหมคะ";
   if(s.contains("五辛")||s.contains("五荤")){if(s.contains("哪些")||s.contains("包括"))return "ผักฉุน 5 อย่างมีอะไรบ้างคะ";if(s.contains("不要放")||s.contains("不放")||s.contains("不吃"))return "กรุณาไม่ใส่ผักฉุน 5 อย่างค่ะ";if(s.contains("有")||s.contains("含"))return "มีผักฉุน 5 อย่างไหมคะ";return "ผักฉุน 5 อย่าง";}
    if(s.contains("洗手间")||s.contains("厕所"))return "ห้องน้ำอยู่ที่ไหน";
   if(s.contains("多少钱")||s.contains("价格"))return "อันนี้ราคาเท่าไหร่";
   if(s.contains("出租车")||s.contains("打车"))return "ช่วยเรียกแท็กซี่ให้หน่อย";
   if(s.contains("酒店")||s.contains("宾馆"))return "โรงแรม";
   if(s.contains("谢谢"))return "ขอบคุณ";
   if(s.contains("请结账")||s.contains("买单"))return "คิดเงินด้วยค่ะ";
   if(s.contains("这道菜")&&s.contains("纯素"))return "อาหารจานนี้เป็นวีแกนไหมคะ";
   if(s.contains("这道菜")&&s.contains("素食"))return "อาหารจานนี้เป็นมังสวิรัติไหมคะ";
   if((s.contains("我食素")||s.contains("食素")||s.contains("我吃素"))&&s.contains("这道菜"))return "เมนูนี้คนกินเจกินได้ไหมคะ";
   if(s.equals("我吃纯素"))return "ฉันกินวีแกนค่ะ";
   if(s.equals("我吃素"))return "ฉันกินมังสวิรัติค่ะ";
   if(s.equals("我食素")||s.equals("食素"))return "ฉันกินเจค่ะ";
   if(s.equals("素食者"))return "คนกินเจ/มังสวิรัติ";
   if(s.equals("斋菜")||s.equals("素食"))return "อาหารเจ/มังสวิรัติ";
   if(s.equals("素食"))return "อาหารมังสวิรัติ";
   if(s.equals("纯素"))return "อาหารวีแกน";
   if(s.contains("不要辣"))return "ไม่เผ็ด";
  }else{
   if(s.contains("ผักฉุน")&&(s.contains("5อย่าง")||s.contains("ห้าอย่าง"))){if(s.contains("อะไรบ้าง")||s.contains("มีอะไร"))return "请问五辛包括哪些？";if(s.contains("ไม่ใส่")||s.contains("ห้ามใส่")||s.contains("ไม่กิน"))return "请不要放五辛。";if(s.contains("มี")||s.contains("ไหม"))return "请问有五辛吗？";return "五辛";}
   if((s.contains("กินเจ")||s.contains("คนกินเจ"))&&eatingQuestion)return "我食素，这道菜我可以吃吗？";
   if(s.contains("มังสวิรัติ")&&eatingQuestion)return "我吃素，这道菜我可以吃吗？";
   if(s.contains("วีแกน")&&eatingQuestion)return "我吃纯素，这道菜我可以吃吗？";
   if(s.equals("ฉันกินเจ")||s.equals("ฉันกินเจค่ะ")||s.equals("ฉันกินเจครับ"))return "我食素，不吃肉、海鲜、鸡蛋和奶，也不吃五辛（葱、蒜、韭菜、洋葱等）。";
   if(s.equals("ฉันกินมังสวิรัติ")||s.equals("ฉันกินมังสวิรัติค่ะ")||s.equals("ฉันกินมังสวิรัติครับ"))return "我吃素。";
   if(s.equals("ฉันกินวีแกน")||s.equals("ฉันกินวีแกนค่ะ")||s.equals("ฉันกินวีแกนครับ"))return "我吃纯素。";
   if(s.equals("อาหารเจ")||s.equals("เมนูเจ"))return "素食";
   if(s.equals("อาหารมังสวิรัติ"))return "素食";
   if(s.equals("อาหารวีแกน"))return "纯素食";
   if(s.contains("ห้องน้ำ")||s.contains("ห้องสุขา")||s.contains("ห้องส้วม")||s.contains("สุขา"))return "你好，请问洗手间怎么走？";
   if(s.contains("ราคา")||s.contains("เท่าไหร่")||s.contains("กี่บาท"))return "这个多少钱？";
   if(s.contains("โรงแรม"))return "请带我去这家酒店";
   if(s.contains("แท็กซี่")||s.contains("เรียกรถ"))return "请帮我叫出租车";
   if(s.contains("เช็กอิน")||s.contains("เช็คอิน"))return "我要办理入住";
   if(s.contains("ขอบคุณ"))return "谢谢";
   if(s.contains("น้ำซุป")&&s.contains("เจ"))return "这个汤底是纯素的吗？";
   if(s.contains("ไข่")&&s.contains("นม"))return "这道菜含鸡蛋或奶吗？";
   if(s.contains("น้ำมันหมู")||s.contains("น้ำซุปไก่")||s.contains("น้ำมันหอย")||s.contains("น้ำปลา"))return "请不要用猪油、鸡汤、鱼露或蚝油。";
   if(s.contains("หอม")&&s.contains("กระเทียม"))return "请不要放葱、蒜、韭菜和洋葱。";
   if(s.contains("มีอาหารเจ")||s.contains("มีเมนูเจ"))return "有斋菜吗？";
   if(s.contains("ไม่เผ็ด"))return "不要辣";
   if(s.contains("คิดเงิน")||s.contains("จ่ายเงิน"))return "请结账";
  }
  return null;
 }

 void startSpeechRecognition(){
  if(!SpeechRecognizer.isRecognitionAvailable(this)){sendSpeechError("เครื่องนี้ไม่มีบริการรู้จำเสียง กรุณาตรวจสอบบริการเสียงของ Android");return;}
  try{
   if(speechRecognizer!=null){speechRecognizer.cancel();speechRecognizer.destroy();}
   speechRecognizer=SpeechRecognizer.createSpeechRecognizer(this);
   speechRecognizer.setRecognitionListener(new RecognitionListener(){
    public void onReadyForSpeech(Bundle b){sendSpeechStatus("กำลังฟัง… พูดได้เลย");}
    public void onBeginningOfSpeech(){sendSpeechStatus("ได้ยินเสียงแล้ว กำลังฟัง…");}
    public void onRmsChanged(float r){}
    public void onBufferReceived(byte[] b){}
    public void onEndOfSpeech(){sendSpeechStatus("กำลังแปลงเสียงเป็นข้อความ…");}
    public void onError(int e){sendSpeechError(speechErrorText(e));}
    public void onResults(Bundle b){ArrayList<String> a=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);String s=a==null||a.isEmpty()?"":a.get(0);if(s.isEmpty())sendSpeechError("ไม่ได้ยินคำพูดชัดเจน ลองพูดใกล้ไมค์อีกครั้ง");else web.post(()->web.evaluateJavascript("window.onSpeechResult("+JSONObject.quote(s)+")",null));}
    public void onPartialResults(Bundle b){}
    public void onEvent(int e,Bundle b){}
   });
   Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
   i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
   i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,pendingLanguage.equals("zh")?"zh-CN":"th-TH");
   i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
   speechRecognizer.startListening(i);
  }catch(Exception e){sendSpeechError("เปิดไมโครโฟนไม่ได้ กรุณาตรวจสิทธิ์ไมโครโฟนและบริการเสียง");}
 }
 String speechErrorText(int e){
  if(e==SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)return "กรุณาอนุญาตใช้ไมโครโฟน";
  if(e==SpeechRecognizer.ERROR_NETWORK||e==SpeechRecognizer.ERROR_NETWORK_TIMEOUT||e==SpeechRecognizer.ERROR_SERVER)return "บริการรู้จำเสียงเชื่อมต่อไม่ได้ ตรวจอินเทอร์เน็ตหรือบริการเสียงของเครื่อง";
  if(e==SpeechRecognizer.ERROR_NO_MATCH||e==SpeechRecognizer.ERROR_SPEECH_TIMEOUT)return "ไม่ได้ยินคำพูดชัดเจน ลองพูดใกล้ไมค์อีกครั้ง";
  if(e==SpeechRecognizer.ERROR_RECOGNIZER_BUSY)return "ไมโครโฟนกำลังใช้งาน รอสักครู่แล้วลองใหม่";
  return "รู้จำเสียงไม่สำเร็จ กรุณาลองอีกครั้ง";
 }
 void sendSpeechStatus(String s){web.post(()->web.evaluateJavascript("window.onListeningStatus("+JSONObject.quote(s)+")",null));}
 void sendSpeechError(String s){web.post(()->web.evaluateJavascript("window.onSpeechError("+JSONObject.quote(s)+")",null));}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){
  super.onRequestPermissionsResult(r,p,g);
  if(r==32){Uri image=pendingGalleryUri;pendingGalleryUri=null;if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED&&image!=null)saveCaptureToGallery(image);else android.widget.Toast.makeText(this,"ไม่ได้บันทึกลงอัลบั้ม เพราะยังไม่ได้อนุญาตพื้นที่จัดเก็บ",android.widget.Toast.LENGTH_LONG).show();}
  if(r==31){if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED&&liveWanted)startLive();else cameraError("กรุณาอนุญาตกล้องเพื่อแปลภาพสด");}
  if(r==MIC_PERMISSION){if(g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)startSpeechRecognition();else sendSpeechError("กรุณาอนุญาตใช้ไมโครโฟนในการแปลเสียง");}
 }
 void sendTranslation(String text,String error,String requestId){
  String a=text==null?"null":JSONObject.quote(text), b=error==null?"null":JSONObject.quote(error), id=JSONObject.quote(requestId==null?"":requestId);
  runOnUiThread(()->{
   if(web==null)return;
   web.evaluateJavascript("window.onTranslationResult("+a+","+b+","+id+")",value->web.post(()->{
    web.requestLayout();web.invalidate();web.postInvalidateOnAnimation();
   }));
  });
 }
 void cameraError(String message){runOnUiThread(()->web.evaluateJavascript("window.onCameraError("+JSONObject.quote(message)+")",null));}
 void recognizeImage(Uri uri){
  try{
   android.graphics.BitmapFactory.Options opts=new android.graphics.BitmapFactory.Options();opts.inJustDecodeBounds=true;
   try(java.io.InputStream in=getContentResolver().openInputStream(uri)){android.graphics.BitmapFactory.decodeStream(in,null,opts);}
   opts.inSampleSize=1;while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>1200)opts.inSampleSize*=2;opts.inJustDecodeBounds=false;
   Bitmap preview;try(java.io.InputStream in=getContentResolver().openInputStream(uri)){preview=android.graphics.BitmapFactory.decodeStream(in,null,opts);}
   if(preview==null){cameraError("รับภาพไม่สำเร็จ กรุณาเลือกไฟล์ภาพใหม่");return;}
   java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();preview.compress(Bitmap.CompressFormat.JPEG,80,bytes);preview.recycle();
   String data="data:image/jpeg;base64,"+android.util.Base64.encodeToString(bytes.toByteArray(),android.util.Base64.NO_WRAP);
   web.evaluateJavascript("window.onCameraPreview("+JSONObject.quote(data)+")",null);
   InputImage image=InputImage.fromFilePath(this,uri);
   com.google.mlkit.vision.text.TextRecognizer reader=TextRecognition.getClient(new ChineseTextRecognizerOptions.Builder().build());
   reader.process(image).addOnSuccessListener(result->{reader.close();String text=result.getText();runOnUiThread(()->web.evaluateJavascript("window.onOcrResult("+JSONObject.quote(text==null?"":text)+")",null));})
    .addOnFailureListener(e->{reader.close();cameraError("อ่านตัวอักษรไม่สำเร็จ: "+e.getClass().getSimpleName());});
  }catch(Exception e){cameraError("เปิดไฟล์ภาพไม่ได้: "+e.getClass().getSimpleName());}
 }
 protected void onActivityResult(int r,int c,Intent d){
  super.onActivityResult(r,c,d);
  if(r==PICK){Uri u=c==RESULT_OK&&d!=null?d.getData():null;if(u!=null)recognizeImage(u);if(fileCallback!=null){fileCallback.onReceiveValue(u==null?null:new Uri[]{u});fileCallback=null;}}
  if(r==CAMERA){Uri image=c==RESULT_OK?cameraOutputUri:null;cameraOutputUri=null;if(image!=null){recognizeImage(image);saveCaptureToGallery(image);}else cameraError("ยกเลิกการถ่ายภาพ");}
 }


 @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);if(cameraOutputUri!=null)state.putString("cameraOutputUri",cameraOutputUri.toString());}
 void saveCaptureToGallery(Uri source){
  if(Build.VERSION.SDK_INT<29&&checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED){pendingGalleryUri=source;requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE},32);return;}
  new Thread(()->{
   Uri target=null;
   try{
    ContentValues values=new ContentValues();values.put(MediaStore.Images.Media.DISPLAY_NAME,"ChinaTravel_"+System.currentTimeMillis()+".jpg");values.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");
    if(Build.VERSION.SDK_INT>=29){values.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/ChinaTravel");values.put(MediaStore.Images.Media.IS_PENDING,1);}
    target=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values);
    if(target==null)throw new java.io.IOException("Cannot create gallery image");
    try(java.io.InputStream in=getContentResolver().openInputStream(source);java.io.OutputStream out=getContentResolver().openOutputStream(target)){
     if(in==null||out==null)throw new java.io.IOException("Cannot open image");byte[] buffer=new byte[16384];int count;while((count=in.read(buffer))!=-1)out.write(buffer,0,count);
    }
    if(Build.VERSION.SDK_INT>=29){ContentValues ready=new ContentValues();ready.put(MediaStore.Images.Media.IS_PENDING,0);getContentResolver().update(target,ready,null,null);}
    runOnUiThread(()->android.widget.Toast.makeText(this,"บันทึกภาพลงอัลบั้ม ChinaTravel แล้ว",android.widget.Toast.LENGTH_SHORT).show());
   }catch(Exception e){if(target!=null){try{getContentResolver().delete(target,null,null);}catch(Exception ignored){}}runOnUiThread(()->android.widget.Toast.makeText(this,"บันทึกลงอัลบั้มไม่สำเร็จ กรุณาตรวจพื้นที่จัดเก็บ",android.widget.Toast.LENGTH_LONG).show());}
  }).start();
 }
 void startLive(){
  if(!liveWanted||livePanel!=null)return;
  final int epoch=++liveEpoch;
  livePanel=new android.widget.FrameLayout(this);
  livePanel.setBackgroundColor(0xfffde7ef);
  liveTexture=new android.view.TextureView(this);
  livePanel.addView(liveTexture,new android.widget.FrameLayout.LayoutParams(-1,-1));
  liveText=new android.widget.TextView(this);liveText.setTextSize(19);liveText.setTextColor(0xff813955);liveText.setBackgroundColor(0xeefde7ef);liveText.setPadding(16,12,16,12);
  liveText.addTextChangedListener(new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence t,int a,int n,int after){}
   public void onTextChanged(CharSequence t,int a,int before,int n){
    final String note=t.toString();
    web.post(()->web.evaluateJavascript("if(window.onLiveCaption)window.onLiveCaption("+JSONObject.quote(note)+")",null));
   }
   public void afterTextChanged(android.text.Editable t){}
  });
  liveText.setText("กำลังเตรียมกล้องและชุดภาษา…");
  int w=root.getWidth(),h=root.getHeight();
  android.widget.FrameLayout.LayoutParams box=new android.widget.FrameLayout.LayoutParams((int)(w*liveW),(int)(h*liveH));box.leftMargin=(int)(w*liveX);box.topMargin=(int)(h*liveY);
  root.addView(livePanel,box);
  liveReader=TextRecognition.getClient(new ChineseTextRecognizerOptions.Builder().build());
  liveTranslator=Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(TranslateLanguage.CHINESE).setTargetLanguage(TranslateLanguage.THAI).build());
  liveReady=false;lastLiveText="";lastLiveOutput="";frameBusy=false;
  liveTranslator.downloadModelIfNeeded(new DownloadConditions.Builder().build()).addOnSuccessListener(v->{if(epoch==liveEpoch){liveReady=true;liveText.setText("ส่องข้อความจีน คำแปลไทยจะแสดงอัตโนมัติ");}}).addOnFailureListener(e->{if(epoch==liveEpoch)liveText.setText("ดาวน์โหลดชุดภาษาไม่ได้ กรุณาตรวจอินเทอร์เน็ตแล้วเปิดหน้านี้ใหม่");});
  liveTexture.setSurfaceTextureListener(new android.view.TextureView.SurfaceTextureListener(){
   public void onSurfaceTextureAvailable(android.graphics.SurfaceTexture surface,int width,int height){
    try{
     int cameraId=0;android.hardware.Camera.CameraInfo info=new android.hardware.Camera.CameraInfo();
     for(int n=0;n<android.hardware.Camera.getNumberOfCameras();n++){android.hardware.Camera.getCameraInfo(n,info);if(info.facing==android.hardware.Camera.CameraInfo.CAMERA_FACING_BACK){cameraId=n;break;}}
     android.hardware.Camera.getCameraInfo(cameraId,info);liveRotation=info.orientation;
     liveCamera=android.hardware.Camera.open(cameraId);
     android.hardware.Camera.Parameters p=liveCamera.getParameters();
     android.hardware.Camera.Size chosen=null;
     for(android.hardware.Camera.Size size:p.getSupportedPreviewSizes()){if(size.width<=1280&&(chosen==null||size.width>chosen.width))chosen=size;}
     if(chosen!=null)p.setPreviewSize(chosen.width,chosen.height);
     p.setPreviewFormat(android.graphics.ImageFormat.NV21);
     if(p.getSupportedFocusModes().contains(android.hardware.Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE))p.setFocusMode(android.hardware.Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
     liveCamera.setParameters(p);liveCamera.setDisplayOrientation(liveRotation);liveCamera.setPreviewTexture(surface);
     liveCamera.setPreviewCallback((data,camera)->analyzeLive(data,camera,epoch));liveCamera.startPreview();
    }catch(Exception e){if(epoch==liveEpoch)liveText.setText("เปิดกล้องสดไม่ได้: "+e.getClass().getSimpleName());}
   }
   public void onSurfaceTextureSizeChanged(android.graphics.SurfaceTexture s,int w,int h){}
   public boolean onSurfaceTextureDestroyed(android.graphics.SurfaceTexture s){releaseLiveCamera();return true;}
   public void onSurfaceTextureUpdated(android.graphics.SurfaceTexture s){}
  });
 }
 void analyzeLive(byte[] data,android.hardware.Camera camera,int epoch){
  if(epoch!=liveEpoch||!liveReady||frameBusy||System.currentTimeMillis()-lastFrame<1200)return;
  frameBusy=true;lastFrame=System.currentTimeMillis();
  android.hardware.Camera.Size size=camera.getParameters().getPreviewSize();
  InputImage image=InputImage.fromByteArray(data.clone(),size.width,size.height,liveRotation,InputImage.IMAGE_FORMAT_NV21);
  liveReader.process(image).addOnSuccessListener(result->{
   if(epoch!=liveEpoch)return;
   String text=result.getText().trim();
   if(text.isEmpty()){lastLiveText="";liveText.setText("ส่องข้อความจีนให้ชัด");frameBusy=false;return;}
   if(text.equals(lastLiveText)){frameBusy=false;return;}
   if(lastLiveOutput.isEmpty())liveText.setText("อ่านข้อความจีนแล้ว กำลังแปลเป็นภาษาไทย…");
   liveTranslator.translate(text).addOnSuccessListener(out->{if(epoch==liveEpoch){lastLiveText=text;lastLiveOutput=out;liveText.setText("คำแปลภาษาไทย\n"+out+"\n\nต้นฉบับภาษาจีน\n"+text);frameBusy=false;}}).addOnFailureListener(e->{if(epoch==liveEpoch){liveText.setText("แปลไม่สำเร็จ กำลังลองใหม่");frameBusy=false;}});
  }).addOnFailureListener(e->{if(epoch==liveEpoch){liveText.setText("อ่านข้อความไม่ได้ ลองส่องให้ใกล้ขึ้น");frameBusy=false;}});
 }
 void releaseLiveCamera(){if(liveCamera!=null){liveCamera.setPreviewCallback(null);liveCamera.stopPreview();liveCamera.release();liveCamera=null;}}
 void stopLive(){liveEpoch++;releaseLiveCamera();if(livePanel!=null){root.removeView(livePanel);livePanel=null;}if(liveReader!=null){liveReader.close();liveReader=null;}if(liveTranslator!=null){liveTranslator.close();liveTranslator=null;}frameBusy=false;}
 @Override protected void onPause(){stopLive();super.onPause();}
 @Override protected void onResume(){super.onResume();if(liveWanted&&checkSelfPermission(android.Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)root.post(()->startLive());}
 public void onBackPressed(){if(web!=null)web.evaluateJavascript("window.backPage()",null);}
 protected void onDestroy(){if(speechRecognizer!=null){speechRecognizer.cancel();speechRecognizer.destroy();}for(Translator tr:translatorCache.values())tr.close();translatorCache.clear();readyPairs.clear();downloadingPairs.clear();waitingTranslations.clear();if(tts!=null){tts.stop();tts.shutdown();}super.onDestroy();}
}

