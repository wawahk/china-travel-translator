package com.wawahk.chinatravel;
import androidx.test.core.app.ActivityScenario;
import org.json.JSONObject;
import org.json.JSONTokener;
import org.junit.Test;
import java.util.concurrent.*;
import static org.junit.Assert.*;

public class DirectRouteTest {
    static String eval(ActivityScenario<MainActivity> a,String js)throws Exception{
        CompletableFuture<String> f=new CompletableFuture<>();
        a.onActivity(x->x.web.evaluateJavascript(js,f::complete));
        return f.get(8,TimeUnit.SECONDS);
    }
    static String send(ActivityScenario<MainActivity> a,String text)throws Exception{
        eval(a,"go(1);sendText("+JSONObject.quote(text)+");");
        long start=System.nanoTime();
        while(System.nanoTime()-start<TimeUnit.SECONDS.toNanos(125)){
            Object v=new JSONTokener(eval(a,"(chatLog[chatLog.length-1]||{}).status")).nextValue();
            if("error".equals(v))fail(eval(a,"chatLog[chatLog.length-1].error"));
            if("done".equals(v))return (String)new JSONTokener(eval(a,"chatLog[chatLog.length-1].result")).nextValue();
            Thread.sleep(250);
        }
        throw new AssertionError("Native translation never reached visible conversation result");
    }
    @Test public void handwrittenThaiThroughInstalledWebViewAndNativeModel()throws Exception{
        try(ActivityScenario<MainActivity> a=ActivityScenario.launch(MainActivity.class)){
            long start=System.nanoTime();
            while(!eval(a,"typeof sendText").contains("function")){
                if(System.nanoTime()-start>TimeUnit.SECONDS.toNanos(30))fail("WebView did not open");
                Thread.sleep(250);
            }
            String diet=send(a,"พวกเราทานอาหารเจแบบที่กินนมและไข่ได้ค่ะ");
            assertTrue(diet,diet.contains("蛋奶素")&&diet.contains("鸡蛋")&&diet.contains("奶"));
            String menu=send(a,"ฉันกินเจในร้านนี้มีเมนูเจไหม");
            assertEquals("我食素，不吃蛋奶，也不吃五辛。请问这家店有符合这些要求的素食菜吗？",menu);
            String variation=send(a,"ขอถามหน่อยค่ะ ดิฉันทานอาหารเจ ที่นี่มีอาหารเจให้เลือกไหมคะ");
            assertTrue(variation,variation.contains("我食素") && variation.contains("这里") && variation.contains("五辛") && variation.endsWith("吗？"));
            String restroom=send(a,"ขอโทษนะคะ ห้องน้ำสาธารณะใกล้สถานีรถไฟอยู่ทางซ้ายหรือขวา");
            assertTrue(restroom,restroom.contains("洗手间")||restroom.contains("厕所"));
            assertTrue(restroom,restroom.contains("左")&&restroom.contains("右"));
            String amount=send(a,"这张票现在要150元，明天才会降价。");
            assertTrue(amount,amount.contains("150 หยวน"));
            assertFalse(amount,amount.contains("บาท"));
            assertTrue(amount,amount.contains("พรุ่งนี้") && (amount.contains("ลด") || amount.contains("ถูกลง")));
        }
    }
}
