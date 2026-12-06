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
            assertEquals("有素食菜单吗？", send(a,"มีเมนูเจไหม"));
            assertEquals("这里有素食菜单吗？", send(a,"ที่นี่มีเมนูเจหรือเปล่าคะ"));
            assertEquals("我食素。", send(a,"ฉันกินเจ"));
            assertEquals("有斋菜吗？", send(a,"มีอาหารเจไหมคะ"));
            assertEquals("我食素，不吃五辛。",send(a,"ฉันกินเจไม่กินผัดฉุน 5 อย่าง"));
            assertEquals("我食素，不吃五辛。",send(a,"ดิฉันทานอาหารเจ ไม่ทานผักฉุนทั้งห้าชนิดค่ะ"));
            assertEquals("我们食素，但不吃五辛。",send(a,"พวกเรากินเจ แต่ไม่กินผักฉุน ๕ ประเภทครับ"));
            assertEquals("我吃纯素，不吃五辛。",send(a,"ฉันกินวีแกน ไม่รับประทานผักฉุนห้าอย่าง"));
            String full="ฉันกินเจแบบกินนมไข่แต่ไม่กินผักฉุน 5 อย่าง";
            assertEquals("我食素，可以喝奶、吃鸡蛋，但不吃五辛。",send(a,full));
            assertEquals(full,new JSONTokener(eval(a,"document.querySelector('#chatMessages .chatMessage:last-child .chatSource').textContent")).nextValue());
            assertEquals("true",eval(a,"(()=>{const e=document.querySelector('#chatMessages .chatMessage:last-child .chatSource'),c=getComputedStyle(e); return c.whiteSpace==='pre-wrap' && c.textOverflow!=='ellipsis' && e.scrollWidth<=e.clientWidth+1;})()"));
            eval(a,"window.onSpeechResult("+JSONObject.quote("ฉันกินเจแบบกินนมไข่แต่ไม่กินผัดฉุน 5 อย่าง")+");");
            long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(30);
            while(!eval(a,"chatLog[chatLog.length-1].status").equals("\"done\"")){
                if(System.nanoTime()>end)fail("Recognized speech did not reach result");
                Thread.sleep(150);
            }
            assertEquals("我食素，可以喝奶、吃鸡蛋，但不吃五辛。",new JSONTokener(eval(a,"chatLog[chatLog.length-1].result")).nextValue());
            String menu=send(a,"ฉันกินเจในร้านนี้มีเมนูเจไหม");
            assertEquals("我食素，这家店有素食菜单吗？",menu);
            String variation=send(a,"ขอถามหน่อยค่ะ ดิฉันทานอาหารเจ ที่นี่มีอาหารเจให้เลือกไหมคะ");
            assertEquals("我食素，请问这里有素食菜单吗？",variation);
            String dietShort=send(a,"ผมกินเจ ร้านนี้มีเมนูอะไรบ้าง");
            assertTrue(dietShort,dietShort.contains("食素")||dietShort.contains("素食"));
            assertFalse(dietShort,dietShort.contains("牛奶")||dietShort.contains("五辛")||dietShort.contains("鸡蛋"));
            String allergy=send(a,"ลูกค้าแพ้ถั่วลิสง แต่ไม่แพ้นมวัว");
            assertTrue(allergy,allergy.contains("花生")&&allergy.contains("牛奶")&&allergy.contains("过敏")&&allergy.contains("不"));
            String fare=send(a,"这趟车的车票要92港元，不是92元人民币。");
            assertTrue(fare,fare.contains("92")&&fare.contains("ฮ่องกง")&&fare.contains("หยวน")&&fare.contains("ไม่ใช่")&&(fare.contains("ค่าโดยสาร")||fare.contains("ตั๋ว")));
            String peanut=send(a,"เพื่อนแพ้ถั่วลิสง เมนูนี้ใส่ถั่วลิสงหรือเปล่า");
            assertTrue(peanut,peanut.contains("花生")&&peanut.contains("过敏")&&!peanut.contains("输"));
            String permission=send(a,"这道菜可以加鸡蛋，但不能加蒜。");
            assertTrue(permission,permission.contains("ไข่")&&permission.contains("กระเทียม")&&(permission.contains("ไม่")||permission.contains("ห้าม")));
            String restroom=send(a,"ขอโทษนะคะ ห้องน้ำสาธารณะใกล้สถานีรถไฟอยู่ทางซ้ายหรือขวา");
            assertTrue(restroom,restroom.contains("洗手间")||restroom.contains("厕所"));
            assertTrue(restroom,restroom.contains("左")&&restroom.contains("右"));
            String amount=send(a,"这张票现在要150元，明天才会降价。");
            assertTrue(amount,amount.contains("150 หยวน"));
            assertFalse(amount,amount.contains("บาท"));
            assertTrue(amount,(amount.contains("พรุ่งนี้") || amount.contains("วันรุ่งขึ้น") || amount.contains("วันถัดไป")) && (amount.contains("ลด") || amount.contains("ถูกลง")));
        }
    }
}
