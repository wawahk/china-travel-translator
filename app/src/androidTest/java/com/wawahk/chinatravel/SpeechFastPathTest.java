package com.wawahk.chinatravel;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import androidx.test.core.app.ActivityScenario;
import java.util.ArrayList;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.Test;
import static org.junit.Assert.*;
public class SpeechFastPathTest {
    static String js(ActivityScenario<MainActivity> a,String code)throws Exception{
        return DirectRouteTest.eval(a,code);
    }
    static void waitFor(ActivityScenario<MainActivity> a,String condition,long max)throws Exception{
        long until=SystemClock.elapsedRealtime()+max;
        do { if("true".equals(js(a,condition)))return; Thread.sleep(50); }while(SystemClock.elapsedRealtime()<until);
        fail("did not observe "+condition+"; "+js(a,"JSON.stringify(chatLog.slice(-1))"));
    }
    static Bundle words(String s){
        Bundle b=new Bundle();
        b.putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION,new ArrayList<>(Collections.singletonList(s)));
        return b;
    }
    @Test public void secondTapStopsAndFinalSpeechTranslatesWithoutNavigation()throws Exception {
        AtomicReference<RecognitionListener> callbacks=new AtomicReference<>();
        AtomicReference<String> locale=new AtomicReference<>();
        AtomicInteger stopped=new AtomicInteger();
        AtomicLong finalAt=new AtomicLong(), stopAt=new AtomicLong();
        try(ActivityScenario<MainActivity> a=ActivityScenario.launch(MainActivity.class)){
            a.onActivity(x->x.speechFactory=listener->{
                callbacks.set(listener);
                return new MainActivity.SpeechInput(){
                    public void start(Intent intent){locale.set(intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE));listener.onReadyForSpeech(new Bundle());}
                    public void stop(){stopped.incrementAndGet();stopAt.set(SystemClock.elapsedRealtime());}
                    public void dispose(){}
                };
            });
            waitFor(a,"typeof go==='function' && !!document.getElementById('micButton')",30000);
            js(a,"go(1);setSource('th');document.getElementById('micButton').click()");
            waitFor(a,"document.getElementById('listenStatus').textContent.includes('แตะอีกครั้ง')",5000);
            assertEquals("th-TH",locale.get());
            a.onActivity(x->callbacks.get().onPartialResults(words("ห้องน้ำ")));
            assertEquals("0",js(a,"chatLog.length"));
            js(a,"document.getElementById('micButton').click();document.getElementById('micButton').click()");
            waitFor(a,"speechState==='finishing'",5000);
            a.onActivity(x->{
                assertEquals(1,stopped.get());
                callbacks.get().onEndOfSpeech();
                finalAt.set(SystemClock.elapsedRealtime());
                callbacks.get().onResults(words("ห้องน้ำไปทางไหน"));
                callbacks.get().onResults(words("ข้อความซ้ำ"));
            });
            waitFor(a,"chatLog.length===1 && chatLog[0].text==='ห้องน้ำไปทางไหน'",2000);
            long dispatch=SystemClock.elapsedRealtime()-finalAt.get();
            waitFor(a,"chatLog[0].status==='done' && chatLog[0].result.includes('洗手间')",45000);
            long throughResult=SystemClock.elapsedRealtime()-stopAt.get();
            assertEquals("1",js(a,"chatLog.length"));
            android.util.Log.i("ChinaTravelQA","CHINA_TRAVEL_MIC_STOP_DISPATCH_MS="+dispatch+" CONTROLLED_TAP_TO_RESULT_MS="+throughResult);
            js(a,"setSource('zh');document.getElementById('micButton').click()");
            waitFor(a,"speechState==='listening' && document.getElementById('listenStatus').textContent.includes('แตะอีกครั้ง')",5000);
            assertEquals("zh-CN",locale.get());
            a.onActivity(x->{
                callbacks.get().onEndOfSpeech();
                callbacks.get().onResults(words("请先给手机充电，等雨停了再出门。"));
            });
            waitFor(a,"chatLog.length===2 && chatLog[1].source==='zh' && chatLog[1].status==='done' && chatLog[1].result.includes('โทรศัพท์')",45000);
            assertEquals(1,stopped.get());
            android.util.Log.i("ChinaTravelQA","CHINA_TRAVEL_MANUAL_AND_AUTO_SPEECH_TRANSLATE=PASS");
        }
    }
}
