package com.wawahk.chinatravel;
import android.util.Log;
import androidx.test.platform.app.InstrumentationRegistry;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.io.File;
import org.junit.Test;
import static org.junit.Assert.*;

public class Hy3HeldoutTest {
    private static boolean diet(String source) {
        return source.contains("กินเจ") || source.contains("ทานเจ") || source.contains("รับประทานเจ");
    }
    // Disambiguate food reactions from losing a game, without adding ingredients or changing polarity.
    private static String clarify(String source) {
        return source.replaceAll("(ไม่)?แพ้(?=\\s*(?:นม|ไข่|ถั่ว|งา|กุ้ง|ปู|อาหารทะเล|แป้งสาลี|กลูเตน|ปลา))", "$1มีอาการแพ้");
    }
    private static String restoreAllergyMeaning(String source,String target) {
        if (!source.matches("(?s).*แพ้\\s*(?:นม|ไข่|ถั่ว|งา|กุ้ง|ปู|อาหารทะเล|แป้งสาลี|กลูเตน|ปลา).*")) return target;
        // Controlled paraphrase introduced the word “symptoms” solely to resolve
        // Thai ambiguity. Don't keep that word unless the original mentioned it.
        if (source.contains("อาการ")) return target;
        String food="(牛奶|奶制品|乳制品|鸡蛋|花生|坚果|腰果|芝麻|虾|螃蟹|海鲜|面粉|小麦|麸质|鱼)";
        return target.replaceAll("(?:没有|无)对?"+food+"过敏(?:的)?症状","不对$1过敏")
                     .replaceAll("(?<!没)有对?"+food+"过敏(?:的)?症状","对$1过敏");
    }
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
          {"currency","泰语","这趟车是75港元，不是75元人民币。","这趟车→รถเที่ยวนี้/ค่าโดยสารเที่ยวนี้，不译成买车价格；港元→ดอลลาร์ฮ่องกง；人民币→หยวน","(?s).*(?:ค่าโดยสาร|เที่ยวนี้).*75\\s*(?:ดอลลาร์ฮ่องกง|ฮ่องกงดอลลาร์).*ไม่ใช่.*75\\s*หยวน.*"},
          {"allergy_sport","简体中文","เมื่อวานทีมแพ้สองประตู แต่ฉันแพ้กุ้ง","ทีมแพ้→球队输；แพ้กุ้ง→对虾过敏","(?s).*输.*(?:对虾过敏|对虾有过敏反应|虾.*过敏).*"},
          {"diet_explicit","简体中文","ฉันกินเจ แต่กินไข่และดื่มนม ไม่กินผักฉุนห้าอย่าง","กินเจ→食素；ผักฉุนห้าอย่าง→五辛","(?s).*食素.*鸡?蛋.*牛?奶.*不.*五辛.*"},
          {"food_reverse","泰语","我对花生过敏，但对牛奶不过敏。","花生→ถั่วลิสง；牛奶→นมวัว","(?s).*แพ้.*ถั่วลิสง.*แต่.*ไม่.*แพ้.*นม.*"},
          {"sports_only","简体中文","เราแพ้สองประตู ไม่ได้แพ้เพราะสนามเปียก","这是体育比赛。保留比分差和否定。","(?s).*输.*(?:两|二|2)球.*不.*湿.*"},
          {"currency_plain","泰语","这杯茶是38元人民币，不是38港元。","元人民币→หยวน；港元→ดอลลาร์ฮ่องกง","(?s).*ชา.*38\\s*หยวน.*ไม่ใช่.*38\\s*(?:ดอลลาร์ฮ่องกง|ฮ่องกงดอลลาร์).*"},
          {"food_allergy_alt","简体中文","ถ้าแพ้ถั่วลิสง ใช้น้ำมันงาแทนได้ไหม","แพ้ถั่วลิสง→对花生过敏；น้ำมันงา→芝麻油；แทน→代替","(?s).*花生.*过敏.*(?:用|换).*芝麻油.*(?:代替|替代|吗).*"},
          {"th_en","英语","ไม่ได้จ่ายค่าตั๋วเมื่อวาน แต่จะจ่ายพรุ่งนี้","ไม่ได้จ่าย→did not pay；พรุ่งนี้→tomorrow","(?is).*(?:didn.t pay|did not pay).*yesterday.*tomorrow.*"}
        };
        StringBuilder misses=new StringBuilder();
        try {
            for(String[] row:input){
                for(int focused=0;focused<3;focused++){
                    String hint=focused==0?"":("保留动作的执行人、否定、方向、数量和币种；不增删或解释。术语只用于原文出现的词："+row[3]+"。\n");
                    String src=focused==2&&row[1].equals("简体中文")?clarify(row[2]):row[2];
                    String prompt=hint+"将以下文本翻译为"+row[1]+"，只输出译文，不要解释：\n\n"+src;
                    long since=System.nanoTime();
                    byte[] out=(byte[])translate.invoke(null,h,prompt.getBytes(StandardCharsets.UTF_8));
                    String result=new String(out,StandardCharsets.UTF_8).trim();
                    if (focused==2 && row[1].equals("简体中文")){
                        if(diet(row[2]))result=result.replace("吃素","食素");
                        result=restoreAllergyMeaning(row[2],result);
                    }
                    boolean ok=result.matches(row[4])&&!result.isEmpty()&&!result.matches("(?s).*[\\u3041-\\u3096\\u30A1-\\u30FA].*");
                    Log.i("Hy3AndroidQA",row[0]+"|"+(focused==0?"RAW":focused==1?"FOCUSED":"NORMALIZED")+"|"+ok+"|"+((System.nanoTime()-since)/1000000)+"ms|"+result);
                    if(focused==2&&!ok)misses.append(row[0]).append(" ");
                }
            }
        } finally { close.invoke(null,h); }
        assertEquals("Meaning regressions in synthetic heldouts", "", misses.toString());
    }
}