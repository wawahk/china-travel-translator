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
    static void has(String output,String...terms){for(String term:terms)assertTrue("Missing ["+term+"] in "+output,output.contains(term));}
    private static boolean dietPermission(String s,boolean milkEggsAllowed) {
        if(!s.contains("食素"))return false;
        boolean milkDenied=s.matches("(?s).*(?:不|没)(?:可以|能|会)?(?:喝|饮用|吃|食用)(?:牛奶|奶|奶制品).*");
        boolean eggDenied=s.matches("(?s).*(?:不|没)(?:可以|能|会)?(?:吃|食用)(?:鸡蛋|蛋).*")
            ||s.matches("(?s).*(?:不|没)(?:可以|能|会)?(?:喝|饮用|吃|食用)(?:牛奶|奶|奶制品)(?:和|与|或|及|、)(?:鸡蛋|蛋).*");
        boolean fiveDenied=s.matches("(?s).*不(?:可以|能)?(?:吃|食用)五辛.*");
        if(milkEggsAllowed)return !milkDenied&&!eggDenied&&fiveDenied
            &&s.matches("(?s).*(?:喝|饮用)(?:牛奶|奶).*")&&s.matches("(?s).*(?:吃|食用)(?:鸡蛋|蛋).*");
        return milkDenied&&eggDenied&&!fiveDenied&&s.matches("(?s).*(?:可以|能|会)(?:吃|食用)五辛.*");
    }
    @Test public void handwrittenThaiThroughInstalledWebViewAndNativeModel()throws Exception{
        try(ActivityScenario<MainActivity> a=ActivityScenario.launch(MainActivity.class)){
            long start=System.nanoTime();
            while(!eval(a,"typeof sendText").contains("function")){
                if(System.nanoTime()-start>TimeUnit.SECONDS.toNanos(30))fail("WebView did not open");
                Thread.sleep(250);
            }
            has(send(a,"ฉันกินเจ"),"食素");
            has(send(a,"ฉันกินเจในร้านนี้มีเมนูเจไหม"),"食素","菜单");
            has(send(a,"ฉันกินเจไม่กินผัดฉุน 5 อย่าง"),"食素","不","五辛");
            has(send(a,"พวกเรากินเจ แต่ไม่กินผักฉุน ๕ ประเภทครับ"),"我们","食素","但","不","五辛");
            String full="ฉันกินเจแบบกินนมไข่แต่ไม่กินผักฉุน 5 อย่าง";
            assertFalse(dietPermission("我食素，不能喝牛奶、不能吃鸡蛋，但也不吃五辛。",true));
            String fullOut=send(a,full);
            assertTrue(fullOut,dietPermission(fullOut,true));
            assertEquals(full,new JSONTokener(eval(a,"document.querySelector('#chatMessages .chatMessage:last-child .chatSource').textContent")).nextValue());
            assertEquals("true",eval(a,"(()=>{const e=document.querySelector('#chatMessages .chatMessage:last-child .chatSource'),c=getComputedStyle(e); return c.whiteSpace==='pre-wrap' && c.textOverflow!=='ellipsis' && e.scrollWidth<=e.clientWidth+1;})()"));
            String reversed=send(a,"ฉันกินเจแบบไม่กินนมกับไข่ แต่กินผักฉุน 5 อย่างได้");
            assertTrue(reversed,dietPermission(reversed,false));
            String noDairy=send(a,"ไม่ดื่มนมและไม่กินไข่");
            has(noDairy,"奶","蛋","不");
            assertTrue(noDairy,java.util.regex.Pattern.compile("不.{0,5}奶.{0,12}不.{0,5}蛋|不.{0,5}奶.{0,5}(和|及|、).{0,5}蛋").matcher(noDairy).find());
            String travel=send(a,"ถ้าฝนหยุดก่อนห้าโมง ให้เลี้ยวซ้ายที่ร้านหนังสือแล้วรอฉันตรงหน้าประตู");
            has(travel,"雨","左","书","等","门");
            String charge=send(a,"请先给手机充电，等雨停了再出门。");
            has(charge,"ฝน","โทรศัพท์");
            assertEquals("这个多少钱？",send(a,"อันนี้ราคาเท่าไหร่"));
            String directions=send(a,"ห้องน้ำไปทางไหน");
            assertTrue(directions,directions.matches("(?:请问[，, ]*)?洗手间怎么走？"));
            String location=send(a,"ห้องน้ำอยู่ที่ไหน");
            assertTrue(location,location.contains("洗手间") && location.contains("哪") && !location.contains("卫生间"));
            String toilet=send(a,"สุขาไปทางไหน");
            assertTrue(toilet,toilet.contains("厕所") && toilet.contains("怎么走") && !toilet.contains("卫生间"));
            android.util.Log.i("ChinaTravelQA","CHINA_TRAVEL_RESTROOM_AND_TOILET_TERMS=PASS");
            String simpleMoney=send(a,"อันนี้ราคา 5 หยวน");
            assertTrue(simpleMoney,simpleMoney.matches("这个(?:是)?(?:5|五)元[。.]?"));
            String bag=send(a,"ช่วยถือกระเป๋าให้หน่อย ฉันจะไปซื้อขวดน้ำตรงหัวมุมแล้วกลับมา");
            has(bag,"帮","包","水","回");
            String window=send(a,"ตอนเช้าเปิดหน้าต่างไว้ แต่พอฝนเริ่มตกก็ปิดเลย");
            has(window,"早","窗","雨","关");
            String allergy=send(a,"ลูกค้าแพ้ถั่วลิสง แต่ไม่แพ้นมวัว");
            assertTrue(allergy,allergy.contains("花生")&&allergy.contains("牛奶")&&allergy.contains("过敏")&&allergy.contains("不"));
            String fare=send(a,"这趟车的车票要92港元，不是92元人民币。");
            assertTrue(fare,fare.contains("92")&&fare.contains("ฮ่องกง")&&fare.contains("หยวน")&&fare.contains("ไม่ใช่")&&(fare.contains("ค่าโดยสาร")||fare.contains("ตั๋ว")));
            String peanut=send(a,"เพื่อนแพ้ถั่วลิสง เมนูนี้ใส่ถั่วลิสงหรือเปล่า");
            assertTrue(peanut,peanut.contains("花生")&&peanut.contains("过敏")&&!peanut.contains("输"));
            String permission=send(a,"这道菜可以加鸡蛋，但不能加蒜。");
            assertTrue(permission,permission.contains("ไข่")&&permission.contains("กระเทียม")&&(permission.contains("ไม่")||permission.contains("ห้าม")));
            String restroom=send(a,"ขอโทษนะคะ ห้องน้ำสาธารณะใกล้สถานีรถไฟอยู่ทางซ้ายหรือขวา");
            assertTrue(restroom,restroom.contains("洗手间"));
            assertTrue(restroom,restroom.contains("左")&&restroom.contains("右"));
            String amount=send(a,"这张票现在要150元，明天才会降价。");
            assertTrue(amount,amount.contains("150 หยวน"));
            assertFalse(amount,amount.contains("บาท"));
            assertTrue(amount,(amount.contains("พรุ่งนี้") || amount.contains("วันรุ่งขึ้น") || amount.contains("วันถัดไป")) && (amount.contains("ลด") || amount.contains("ถูกลง")));
        }
    }
}
