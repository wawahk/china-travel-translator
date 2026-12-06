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
        TranslationGuard.Protected price = TranslationGuard.protect("zh","这张票现在要150元，明天才会降价。");
        TranslationGuard.verifyNaturalAmounts("zh", price, "ตั๋วนี้ราคา 150 หยวน พรุ่งนี้ราคาถึงจะลด");
        TranslationGuard.verifyNaturalAmounts("th", TranslationGuard.protect("th","ตั๋วราคา 150 บาท"), "票价150泰铢。");
        for (String wrong : new String[]{"ตั๋วนี้ราคา 150 บาท", "ตั๋วนี้ราคา 15 หยวน", "ตั๋วนี้จะลดราคาพรุ่งนี้"})
            try { TranslationGuard.verifyNaturalAmounts("zh", price, wrong); throw new AssertionError(wrong); }
            catch (java.io.IOException expected) { }
        menu("มีเมนูเจไหม", "有素食菜单吗？");
        menu("ที่นี่มีเมนูเจหรือเปล่าคะ", "这里有素食菜单吗？");
        menu("ร้านคุณมีเมนูวีแกนไหมครับ", "你们店有纯素菜单吗？");
        exact("ฉันกินเจแบบกินนมไข่แต่ไม่กินผัดฉุน 5 อย่าง","我食素，可以喝奶、吃鸡蛋，但不吃五辛。");
        exact("พวกเราทานเจ กินไข่กับผลิตภัณฑ์นมได้ ไม่ทานผักฉุนห้าชนิด","我们食素，可以吃鸡蛋、吃奶制品，不吃五辛。");
        reject("ฉันกินเจแบบกินนมไข่แต่ไม่กินผักฉุน 5 อย่าง","我食素，但不吃五辛。");
        exact("ฉันกินเจไม่กินผัดฉุน 5 อย่าง", "我食素，不吃五辛。");
        exact("ดิฉันทานอาหารเจ ไม่ทานผักฉุนทั้งห้าชนิดค่ะ", "我食素，不吃五辛。");
        exact("พวกเรากินเจ แต่ไม่กินผักฉุน ๕ ประเภทครับ", "我们食素，但不吃五辛。");
        exact("ทานเจและไม่ทานห้าฉุน", "食素，也不吃五辛。");
        exact("ฉันกินวีแกน ไม่รับประทานผักฉุนห้าอย่าง", "我吃纯素，不吃五辛。");
        for(String unrelated:new String[]{"ฉันกินเจไม่กินผักฉุน 4 อย่าง","ฉันกินเจไม่กินผัดฉุน 5 อย่างหรือเปล่า","เขาบอกว่าฉันกินเจไม่กินผักฉุนห้าชนิด","ฉันกินเจไม่กินผัดเผ็ด 5 อย่าง","ฉันกินเจไม่กินผักฉุน 5 อย่าง แต่มื้อเย็นจะกินไข่"}){
            if(TranslationGuard.dietaryStatement("th",unrelated)!=null)throw new AssertionError("Overmatched: "+unrelated);
        }
        reject("ฉันกินเจไม่กินผัดฉุน 5 อย่าง", "我不吃五种辛菜，但吃纯素食物。");
        reject("ฉันกินเจ", "我食素，不吃五辛。");
        reject("ฉันกินเจ ร้านนี้มีเมนูอะไรบ้าง", "我只吃素，你们有什么菜？");
        verifyReferences("ฉันกินเจแต่ไม่กินถั่ว", "我食素，但不吃豆类。", "我食素，但不吃豆类。");
        for (String wrong : new String[]{"有菜单吗？", "素食メニューがありますか？", "有素食ﾒﾆｭｰ吗？"}) {
            try { TranslationGuard.finish("th", TranslationGuard.protect("th","มีเมนูเจให้เลือกไหม"), wrong); throw new AssertionError("accepted "+wrong); }
            catch (java.io.IOException expected) { }
        }
        verifyReferences("ร้าน ありがとう อยู่ที่ไหน", "ありがとう店在哪里？", "ありがとう店在哪里？");
        try {
            TranslationGuard.finish("zh", TranslationGuard.protect("zh","这里有洗手间吗？"), "ที่นี่มีห้องน้ำไหม あります");
            throw new AssertionError("accepted Japanese added to Thai output");
        } catch (java.io.IOException expected) { }
        menu("ฉันกินเจในร้านนี้มีเมนูเจไหม", "我食素，这家店有素食菜单吗？");
        menu("ฉันกินเจในร้านมีเมนูเจบ้างไหม", "我食素，这家店有素食菜单吗？");
        menu("พวกเราทานวีแกนค่ะ ร้านคุณมีอาหารวีแกนให้เลือกไหมคะ", "我们吃纯素，你们店有纯素菜吗？");
        menu("ฉันกินมังสวิรัติ ที่นี่มีเมนูเจหรือเปล่า", "我吃素食，这里有素食菜单吗？");
        menu("ขอถามหน่อยค่ะ ดิฉันทานอาหารเจ ที่นี่มีอาหารเจให้เลือกไหมคะ", "我食素，请问这里有素食菜单吗？");
        for(String x:new String[]{"ฉันไม่ได้กินเจ ในร้านมีเมนูเจไหม","เพื่อนฉันกินเจ แต่ฉันกินไข่ ที่นี่มีเมนูเจไหม","ฉันกินเจ ในร้านมีเมนูเจไหม แล้วราคาเท่าไหร่"})
            if(TranslationGuard.restaurantMenu("th",x)!=null)throw new AssertionError("unexpected scoped match: "+x);
        verifyReferences("ห้องน้ำสาธารณะอยู่ทางซ้ายหรือขวา", "公共浴室在左边还是右边？", "公共洗手间在左边还是右边？");
        verifyReferences("ห้องอาบน้ำอยู่ทางซ้ายหรือขวา", "浴室在左边还是右边？", "浴室在左边还是右边？");
        verifyReferences("ห้องน้ำสาธารณะกับห้องอาบน้ำอยู่ที่ไหน", "公共洗手间和浴室在哪里？", "公共洗手间和浴室在哪里？");
        verifyReferences("สุขาสาธารณะอยู่ทางไหน", "公共厕所怎么走？", "公共厕所怎么走？");
        System.out.println("Diet grammar, protected currency and context-specific public restroom PASS");
    }
    private static void menu(String source,String expected) {
        String out=TranslationGuard.restaurantMenu("th",source);
        if(!expected.equals(out))throw new AssertionError(source+" -> "+out);
    }
    private static void exact(String in,String want) {
        String got=TranslationGuard.dietaryStatement("th",in);
        if(!want.equals(got))throw new AssertionError(in+": "+got);
    }
    private static void reject(String in,String out)throws Exception{
        try{TranslationGuard.finish("th", TranslationGuard.protect("th",in),out);}
        catch(java.io.IOException expected){return;}
        throw new AssertionError("Invented translation accepted: "+out);
    }
    private static void verifyReferences(String th, String actual, String expected) throws Exception {
        String result = TranslationGuard.finish("th", TranslationGuard.protect("th", th), actual);
        if (!expected.equals(result)) throw new AssertionError(result);
    }
}
