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
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions;
import org.json.JSONObject;
import java.util.*;
import java.util.concurrent.*;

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
 WebView web;
 TextToSpeech tts;
 static final int PICK=12,CAMERA=13,MIC_PERMISSION=30;
 ValueCallback<Uri[]> fileCallback;
 Uri cameraOutputUri,pendingGalleryUri;
 double liveX=.08,liveY=.29,liveW=.84,liveH=.265;
 double frac(double n,double fallback){return Double.isFinite(n)&&n>=0&&n<=1?n:fallback;}
 interface SpeechInput {void start(Intent intent);void stop();void dispose();}
 SpeechInput speechInput;
 final android.os.Handler speechHandler=new android.os.Handler(android.os.Looper.getMainLooper());
 int speechTurn=0;
 boolean speechFinishing=false, packWarmQueued=false;
 Runnable speechTimeout;
 java.util.function.Function<RecognitionListener,SpeechInput> speechFactory=this::androidSpeechInput;
 String pendingLanguage="th";
 final ExecutorService translations=Executors.newSingleThreadExecutor();
 final ExecutorService modelDownloads=Executors.newSingleThreadExecutor();
 final DirectTranslator translator=new DirectTranslator();
 DirectModelPack modelPack;
 boolean modelDownloading=false;
 ProgressDialog packProgress;

 public void onCreate(Bundle b){
  super.onCreate(b);
  modelPack = new DirectModelPack(this);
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
  @JavascriptInterface public void prepareConversation(){runOnUiThread(()->warmSpeechPack());}
  @JavascriptInterface public void finishSpeech(){runOnUiThread(()->finishSpeechCapture(true));}
  @JavascriptInterface public void listen(String lang){
   runOnUiThread(()->{
    if(speechInput!=null)return;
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
   translateDirect(text,source,(out,error)->sendTranslation(out,error,requestId));
  }
  @JavascriptInterface public void downloadLanguage(String language){runOnUiThread(()->confirmDirectPack());}
  @JavascriptInterface public void downloadModels(){runOnUiThread(()->confirmDirectPack());}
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

 
 interface TranslationCallback {void done(String out,String error);}
 void translateDirect(String text,String source,TranslationCallback callback){
  if(isDestroyed()||translations.isShutdown())return;
  translations.execute(()->{
   String out=null,error=null;
   try{out=translator.translate(modelPack.forTranslation(),source,text);}
   catch(java.io.IOException e){
    String detail=e.getMessage();
    error=detail!=null&&detail.matches("(?s).*[\\u0E01-\\u0E5B].*")?detail:"ระบบแปลไทย–จีนทำงานไม่สำเร็จ ลองแบ่งเป็นประโยคสั้น ๆ";
   }catch(RuntimeException|LinkageError e){error="เปิดระบบแปลไทย–จีนไม่ได้ กรุณาลองเปิดแอปใหม่";}
   final String result=out,problem=error;
   runOnUiThread(()->{if(!isDestroyed())callback.done(result,problem);});
  });
 }
 void modelStatus(String message){
  if(web!=null&&!isDestroyed())web.evaluateJavascript("window.modelStatus("+JSONObject.quote(message)+")",null);
 }
 void confirmDirectPack(){
  if(modelPack.ready()){modelStatus("ชุดแปลไทย–จีนพร้อมใช้แบบออฟไลน์แล้ว");return;}
  if(modelDownloading){if(packProgress!=null)packProgress.show();return;}
  new AlertDialog.Builder(this).setTitle("ดาวน์โหลดชุดแปลไทย–จีน")
   .setMessage("ชุดใหม่ขนาด 1.35 GB แปลไทย–จีนกลางโดยตรงในเครื่อง ไม่ส่งข้อความไปภายนอก แนะนำให้ใช้ Wi-Fi หรือเช็กค่าเน็ตก่อน ถ้ามีชุดเดิมจะยังแปลได้ระหว่างดาวน์โหลด")
   .setNegativeButton("ยังไม่ดาวน์โหลด",null)
   .setPositiveButton("ดาวน์โหลด",(d,w)->startDirectPack()).show();
 }
 void startDirectPack(){
  if(modelDownloading||modelDownloads.isShutdown())return;
  modelDownloading=true;
  packProgress=new ProgressDialog(this);
  packProgress.setTitle("ชุดแปลไทย–จีน");
  packProgress.setMessage("กำลังดาวน์โหลด");
  packProgress.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
  packProgress.setMax(100);
  packProgress.setCancelable(true);
  packProgress.setCanceledOnTouchOutside(false);
  packProgress.show();
  modelDownloads.execute(()->{
   String status;
   try{
    modelPack.download(p->runOnUiThread(()->{if(packProgress!=null){packProgress.setProgress(p);if(p==100)packProgress.setMessage("กำลังตรวจไฟล์");}}));
    status="ดาวน์โหลดเสร็จแล้ว แปลไทย–จีนออฟไลน์ได้";
   }catch(java.io.IOException e){status="ดาวน์โหลดไม่สำเร็จ ลองต่อจากหน้าตั้งค่า: "+e.getMessage();}
   catch(Exception e){status="ดาวน์โหลดไม่สำเร็จ ตรวจพื้นที่หรืออินเทอร์เน็ตแล้วลองใหม่";}
   final String result=status;
   runOnUiThread(()->{modelDownloading=false;if(packProgress!=null){packProgress.dismiss();packProgress=null;}modelStatus(result);});
  });
 }
 SpeechInput androidSpeechInput(RecognitionListener listener){
  if(!SpeechRecognizer.isRecognitionAvailable(this))return null;
  SpeechRecognizer input=SpeechRecognizer.createSpeechRecognizer(this);
  input.setRecognitionListener(listener);
  return new SpeechInput(){
   public void start(Intent intent){input.startListening(intent);}
   public void stop(){input.stopListening();}
   public void dispose(){input.destroy();}
  };
 }
 void warmSpeechPack(){
  if(packWarmQueued||translations.isShutdown())return;
  File model=modelPack.forTranslation();
  if(!model.isFile())return;
  packWarmQueued=true;
  translations.execute(()->{
   try{translator.prepare(model);}catch(java.io.IOException|RuntimeException|LinkageError e){
    runOnUiThread(()->packWarmQueued=false);
   }
  });
 }
 void clearSpeech(){
  ++speechTurn;
  if(speechTimeout!=null){speechHandler.removeCallbacks(speechTimeout);speechTimeout=null;}
  SpeechInput old=speechInput;speechInput=null;speechFinishing=false;
  if(old!=null)old.dispose();
 }
 void finishSpeechCapture(boolean manual){
  if(speechInput==null||speechFinishing)return;
  speechFinishing=true;
  sendSpeechStatus("กำลังถอดเสียง…");
  final int turn=speechTurn;
  speechTimeout=()->{
   if(turn!=speechTurn)return;
   clearSpeech();sendSpeechError("ถอดเสียงใช้เวลานานเกินไป ลองพูดอีกครั้งหรือพิมพ์แทน");
  };
  speechHandler.postDelayed(speechTimeout,8000);
  if(manual)try{speechInput.stop();}catch(RuntimeException e){
   clearSpeech();sendSpeechError("จบการบันทึกเสียงไม่สำเร็จ ลองอีกครั้ง");
  }
 }
 void startSpeechRecognition(){
  if(speechInput!=null)return;
  final int turn=++speechTurn;
  final String language=pendingLanguage;
  try{
   speechInput=speechFactory.apply(new RecognitionListener(){
    public void onReadyForSpeech(Bundle b){if(turn==speechTurn&&!speechFinishing)sendSpeechStatus("กำลังฟัง… แตะอีกครั้งเมื่อพูดจบ");}
    public void onBeginningOfSpeech(){}
    public void onRmsChanged(float r){}
    public void onBufferReceived(byte[] b){}
    public void onEndOfSpeech(){if(turn==speechTurn)finishSpeechCapture(false);}
    public void onError(int e){if(turn==speechTurn){clearSpeech();sendSpeechError(speechErrorText(e));}}
    public void onResults(Bundle b){
     if(turn!=speechTurn)return;
     ArrayList<String> items=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
     String s=items==null||items.isEmpty()||items.get(0)==null?"":items.get(0).trim();
     clearSpeech();
     if(s.isEmpty())sendSpeechError("ไม่ได้ยินคำพูดชัดเจน ลองพูดใกล้ไมค์อีกครั้ง");
     else if(!isDestroyed())web.evaluateJavascript("window.onSpeechResult("+JSONObject.quote(s)+","+JSONObject.quote(language)+")",null);
    }
    public void onPartialResults(Bundle b){}
    public void onEvent(int e,Bundle b){}
   });
   if(speechInput==null){clearSpeech();sendSpeechError("เครื่องนี้ไม่มีบริการรู้จำเสียง กรุณาตรวจสอบบริการเสียงของ Android");return;}
   Intent intent=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
   intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
   intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"zh".equals(language)?"zh-CN":"th-TH");
   speechInput.start(intent);
   warmSpeechPack();
  }catch(RuntimeException e){clearSpeech();sendSpeechError("เปิดไมโครโฟนไม่ได้ กรุณาตรวจสิทธิ์ไมโครโฟนและบริการเสียง");}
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
  liveReady=modelPack.ready();lastLiveText="";lastLiveOutput="";frameBusy=false;
  liveText.setText(liveReady?"ส่องข้อความจีน คำแปลไทยจะแสดงอัตโนมัติ":"ดาวน์โหลดชุดแปลไทย–จีนในหน้าตั้งค่าก่อนใช้กล้องแปล");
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
   translateDirect(text,"zh",(out,error)->{
    if(epoch!=liveEpoch)return;
    lastLiveText=text; frameBusy=false;
    if(error==null){lastLiveOutput=out;liveText.setText("คำแปลภาษาไทย\n"+out+"\n\nต้นฉบับภาษาจีน\n"+text);}
    else liveText.setText(error);
   });
  }).addOnFailureListener(e->{if(epoch==liveEpoch){liveText.setText("อ่านข้อความไม่ได้ ลองส่องให้ใกล้ขึ้น");frameBusy=false;}});
 }
 void releaseLiveCamera(){if(liveCamera!=null){liveCamera.setPreviewCallback(null);liveCamera.stopPreview();liveCamera.release();liveCamera=null;}}
 void stopLive(){liveEpoch++;releaseLiveCamera();if(livePanel!=null){root.removeView(livePanel);livePanel=null;}if(liveReader!=null){liveReader.close();liveReader=null;}frameBusy=false;}
 @Override protected void onPause(){stopLive();super.onPause();}
 @Override protected void onResume(){super.onResume();if(liveWanted&&checkSelfPermission(android.Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)root.post(()->startLive());}
 public void onBackPressed(){if(web!=null)web.evaluateJavascript("window.backPage()",null);}
 protected void onDestroy(){clearSpeech();if(packProgress!=null){packProgress.dismiss();packProgress=null;}modelDownloads.shutdownNow();translations.execute(()->translator.close());translations.shutdown();if(tts!=null){tts.stop();tts.shutdown();}super.onDestroy();}
}

