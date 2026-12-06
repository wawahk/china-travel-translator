package com.wawahk.chinatravel;
import android.util.Log;
import androidx.test.platform.app.InstrumentationRegistry;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;

public class Hy3HeldoutTest {
    @Test public void offlineModelAndroidSmokeAndHeldoutMeaning() throws Exception {
        File model = new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getFilesDir(),"hy3-diagnostic.gguf");
        assertTrue(model.toString(), model.isFile());
        System.loadLibrary("chinatravel_hymt");
        Method open=DirectTranslator.class.getDeclaredMethod("nativeOpen",String.class);
        Method translate=DirectTranslator.class.getDeclaredMethod("nativeTranslate",long.class,byte[].class);
        Method close=DirectTranslator.class.getDeclaredMethod("nativeClose",long.class);
        open.setAccessible(true);translate.setAccessible(true);close.setAccessible(true);
        long h=(long)open.invoke(null,model.getAbsolutePath());
        assertNotEquals(0L,h);
        String[][] input={
          {"duty","泰语","顾客应付380元，但餐厅还没退50元。","应付→ต้องจ่าย；还没退→ยังไม่คืน；元→หยวน","(?s).*(?:ต้องจ่าย|ควรจ่าย).*380.*ยังไม่(?:ได้)?คืน.*50.*"},
          {"direction","泰语","北门关闭了，今天改从南门进入。","北门→ประตูทิศเหนือ；南门→ประตูทิศใต้；改从→เปลี่ยนไปใช้","(?s).*ประตู[^。]{0,16}เหนือ.*ปิด.*ประตู[^。]{0,16}ใต้.*"},
          {"no_diet_extra","简体中文","ฉันกินเจ แต่เพื่อนไม่ได้กินเจ ที่นี่มีเมนูเจไหม","กินเจ→食素；เมนูเจ→素食菜单","(?s).*食素.*不.*素.*素食菜单.*"},
          {"allergen","简体中文","ฉันไม่แพ้นมวัว แต่แพ้ไข่ไก่ จานนี้ใส่ไข่ไก่ไหม","แพ้อาหาร→过敏；นมวัว→牛奶；ไข่ไก่→鸡蛋","(?s).*(?:不对牛奶过敏|牛奶不过敏).*鸡蛋.*"},
          {"currency","泰语","这趟车是75港元，不是75元人民币。","港元→ดอลลาร์ฮ่องกง；人民币→หยวน","(?s).*75\\s*ดอลลาร์ฮ่องกง.*ไม่ใช่.*75\\s*หยวน.*"},
          {"th_en","英语","ไม่ได้จ่ายค่าตั๋วเมื่อวาน แต่จะจ่ายพรุ่งนี้","ไม่ได้จ่าย→did not pay；พรุ่งนี้→tomorrow","(?is).*(?:didn.t pay|did not pay).*yesterday.*tomorrow.*"}
        };
        StringBuilder misses=new StringBuilder();
        try {
            for(String[] row:input){
                for(int focused=0;focused<2;focused++){
                    String hint=focused==0?"":("保留动作的执行人、否定、方向、数量和币种；不增删或解释。术语只用于原文出现的词："+row[3]+"。\n");
                    String prompt=hint+"将以下文本翻译为"+row[1]+"，只输出译文，不要解释：\n\n"+row[2];
                    long since=System.nanoTime();
                    byte[] out=(byte[])translate.invoke(null,h,prompt.getBytes(StandardCharsets.UTF_8));
                    String result=new String(out,StandardCharsets.UTF_8).trim();
                    boolean ok=result.matches(row[4])&&!result.isEmpty()&&!result.matches("(?s).*[\\u3041-\\u3096\\u30A1-\\u30FA].*");
                    Log.i("Hy3AndroidQA",row[0]+"|"+(focused==0?"RAW":"FOCUSED")+"|"+ok+"|"+((System.nanoTime()-since)/1000000)+"ms|"+result);
                    if(focused!=0&&!ok)misses.append(row[0]).append(" ");
                }
            }
        } finally { close.invoke(null,h); }
        assertEquals("Meaning regressions in synthetic heldouts", "", misses.toString());
    }
}