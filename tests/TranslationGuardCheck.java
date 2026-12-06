package com.wawahk.chinatravel;
final class TranslationGuardCheck {
    public static void main(String[] args)throws Exception {
        if(!TranslationGuard.dietaryStatement("th","ผมกินมังสวิรัติแบบที่ทานไข่ไก่และนมได้ครับ").contains("蛋奶素"))throw new AssertionError("first affirmative grammar fixture");
        if(!TranslationGuard.dietaryStatement("th","พวกเราทานอาหารเจแบบที่กินนมและไข่ได้ค่ะ").contains("蛋奶素"))throw new AssertionError("second affirmative grammar fixture");
        for(String x:new String[]{"ฉันกินเจแต่ไม่กินไข่กับนม","ฉันกินเจที่กินไข่กับนมหรือเปล่า","ฉันกินเจที่กินไข่กับนมแต่ไม่กินถั่ว"})
            if(TranslationGuard.dietaryStatement("th",x)!=null)throw new AssertionError("overmatched:"+x);
        TranslationGuard.Protected p=TranslationGuard.protect("zh","这杯一千零五十元五角，不是一百五十元。");
        if(!p.text.equals("这杯ZXAMOUNT000XZ，不是ZXAMOUNT001XZ。"))throw new AssertionError(p.text);
        String out=TranslationGuard.finish("zh",p,"แก้วนี้ ZXAMOUNT000XZ ไม่ใช่ ZXAMOUNT001XZ");
        if(!out.equals("แก้วนี้ 1050.5 หยวน ไม่ใช่ 150 หยวน"))throw new AssertionError(out);
        for(String x:new String[]{"แก้วนี้ ZXAMOUNT000XZ","ZXAMOUNT001XZ ไม่ใช่ ZXAMOUNT000XZ","ZXAMOUNT000XZ ไม่ใช่ ZXAMOUNT000XZ"})
            try{TranslationGuard.finish("zh",p,x);throw new AssertionError("unguarded "+x);}catch(java.io.IOException expected){}
        System.out.println("Diet grammar and protected currency PASS");
    }
}
