package com.wawahk.chinatravel;

import android.util.Log;
import androidx.test.platform.app.InstrumentationRegistry;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import static org.junit.Assert.*;

public class DirectQualityBenchTest {
    @Test public void compareDirectThaiChineseAndThaiEnglishWithSyntheticInputs() throws Exception {
        DirectModelPack pack = new DirectModelPack(InstrumentationRegistry.getInstrumentation().getTargetContext());
        assertTrue("Pinned offline pack not installed", pack.ready());
        System.loadLibrary("chinatravel_hymt");
        Method open = DirectTranslator.class.getDeclaredMethod("nativeOpen", String.class);
        Method translate = DirectTranslator.class.getDeclaredMethod("nativeTranslate", long.class, byte[].class);
        Method close = DirectTranslator.class.getDeclaredMethod("nativeClose", long.class);
        open.setAccessible(true);translate.setAccessible(true);close.setAccessible(true);
        long handle = (long) open.invoke(null, pack.model.getAbsolutePath());
        assertNotEquals(0L, handle);
        String[][] cases={
            {"th_zh_allergy","Simplified Chinese","เพื่อนแพ้ถั่วลิสง เมนูนี้ใส่ถั่วลิสงหรือเปล่า"},
            {"th_zh_condition","Simplified Chinese","ถ้าฝนตกพรุ่งนี้ เราจะไปพิพิธภัณฑ์แทน"},
            {"th_zh_allergy_new","Simplified Chinese","ฉันแพ้นม แต่ไม่ได้แพ้ถั่ว เมนูนี้มีนมหรือเปล่าคะ"},
            {"th_zh_sports_control","Simplified Chinese","ทีมเราแพ้สองต่อหนึ่ง แต่พรุ่งนี้จะลองแข่งใหม่"},
            {"th_zh_instead_new","Simplified Chinese","ถ้าร้านนี้ปิด เราจะไปซื้ออาหารที่ร้านข้าง ๆ แทน"},
            {"zh_th_price","Thai","这张票现在要150元，明天才会降价。"},
            {"zh_th_ingredient","Thai","这道菜可以加鸡蛋，但不能加蒜。"},
            {"th_en_negation","English","ฉันไม่ได้จองโต๊ะ แต่เพื่อนจองไว้สำหรับสามคน"},
            {"th_en_condition","English","ถ้าฝนตกพรุ่งนี้ เราจะไปพิพิธภัณฑ์แทน"},
            {"en_th_currency","Thai","The train ticket costs 150 yuan, not 150 baht."},
            {"en_th_timing","Thai","The shop does not open until ten tomorrow."}
        };
        try{
            for(String[] row:cases){
                String prompt="Translate the following text into "+row[1]+". Output only the translation. Do not add or omit details.\n\n"+row[2];
                try{
                    long start=System.nanoTime();
                    byte[] bytes=(byte[])translate.invoke(null,handle,prompt.getBytes(StandardCharsets.UTF_8));
                    String out=new String(bytes,StandardCharsets.UTF_8);
                    Log.i("ChinaTravelBench", "QUALITY_RAW_"+row[0]+" | "+((System.nanoTime()-start)/1000000)+" ms | "+out);
                    if (row[0].startsWith("th_zh_")) {
                        String hint = "In a food or ingredient context, แพ้ means be allergic to (对…过敏); in a sports context it means lose (输). Keep distinct who is allergic and who is not. When แทน expresses an alternative, retain the fact that it is instead (改为 or 就…吧 as a replacement), not simply a second action. Keep all clauses and do not add facts.";
                        String enriched = "[Background Information]\n" + hint
                            + "\n\nTranslate the following text into Simplified Chinese, without explanations.\n\n[Source Text]\n" + row[2];
                        byte[] contextual = (byte[])translate.invoke(null,handle,enriched.getBytes(StandardCharsets.UTF_8));
                        Log.i("ChinaTravelBench","QUALITY_CONTEXT_"+row[0]+" | "+new String(contextual,StandardCharsets.UTF_8));
                    }
                }catch(java.lang.reflect.InvocationTargetException e){
                    Log.e("ChinaTravelBench","QUALITY_"+row[0]+" | inference error: "+e.getCause());
                }
            }
        }finally{close.invoke(null,handle);}
    }
}
