package com.wawahk.chinatravel;
final class TranslationGuardCheck {
    public static void main(String[] args)throws Exception {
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
        reject("ฉันกินเจแบบกินนมไข่แต่ไม่กินผักฉุน 5 อย่าง","我食素，但不吃五辛。");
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
        verifyReferences("ห้องน้ำสาธารณะอยู่ทางซ้ายหรือขวา", "公共浴室在左边还是右边？", "公共洗手间在左边还是右边？");
        verifyReferences("ห้องอาบน้ำอยู่ทางซ้ายหรือขวา", "浴室在左边还是右边？", "浴室在左边还是右边？");
        verifyReferences("ห้องน้ำสาธารณะกับห้องอาบน้ำอยู่ที่ไหน", "公共洗手间和浴室在哪里？", "公共洗手间和浴室在哪里？");
        verifyReferences("สุขาสาธารณะอยู่ทางไหน", "公共厕所怎么走？", "公共厕所怎么走？");
        verifyReferences("อันนี้ราคาเท่าไหร่", "这个价格是多少?", "这个多少钱？");
        verifyReferences("ราคาเท่าไหร่", "价格是多少", "多少钱？");
        verifyReferences("อันนี้ราคา 5 หยวน", "这个价格是5人民币元。", "这个5元。");
        verifyReferences("ไม่ใช่ราคา 5 หยวน แต่เป็น 5 ดอลลาร์ฮ่องกง", "不是人民币5元，是5港元。", "不是5元人民币，是5港元。");
        verifyReferences("ห้องน้ำไปทางไหน", "洗手间往哪走", "洗手间怎么走？");
        verifyReferences("ขอถามหน่อยค่ะ ห้องน้ำสาธารณะไปทางไหน", "请问，公共卫生间往哪儿走？", "请问，公共洗手间怎么走？");
        verifyReferences("ห้องน้ำอยู่ที่ไหน", "卫生间在哪？", "洗手间在哪？");
        verifyReferences("สุขาไปทางไหน", "卫生间往哪走", "厕所怎么走？");
        verifyReferences("สุขาไปทางไหน", "厕所往哪边走？", "厕所怎么走？");
        verifyReferences("สวัสดีค่ะ ห้องน้ำไปทางไหน", "您好，去洗手间该往哪边走？", "您好，洗手间怎么走？");
        verifyReferences("ขอโทษนะคะ สุขาไม่เปิดใช่ไหม", "不好意思，洗手间没开，对吗？", "不好意思，厕所没开，对吗？");
        verifyReferences("ห้องน้ำบนชั้นสามอยู่ข้างลิฟต์หรือเปล่า", "三楼的厕所是不是在电梯旁边？", "三楼的洗手间是不是在电梯旁边？");
        verifyReferences("ห้องน้ำกับสุขาอยู่คนละชั้น", "洗手间和厕所在不同楼层。", "洗手间和厕所在不同楼层。");
        verifyReferences("คำว่า 衛生間 แปลว่าอะไร", "衛生間是什么意思？", "衛生間是什么意思？");
        verifyReferences("สุขาภิบาลคืออะไร", "环境卫生是什么？", "环境卫生是什么？");
        verifyReferences("ห้องน้ำในโรงแรมปิดหรือยัง", "酒店的洗手间关了吗？", "酒店的洗手间关了吗？");
        verifyReferences("ที่นี่เคยราคาเท่าไหร่ ตอนนี้ราคาเท่าไหร่", "以前的价格是多少？现在的价格是多少？", "以前的价格是多少？现在的价格是多少？");
        verifyReferences("ฉันกินเจแบบกินนมกับไข่ได้แต่ไม่กินผักฉุน 5 อย่าง", "我食素，可以喝牛奶和鸡蛋，但不吃五辛。", "我食素，可以喝牛奶、吃鸡蛋，但不吃五辛。");
        System.out.println("Diet fidelity, protected currency and context-specific public restroom PASS");
    }
    private static void reject(String in,String out)throws Exception{
        try{TranslationGuard.finish("th", TranslationGuard.protect("th",in),out);}
        catch(java.io.IOException expected){return;}
        throw new AssertionError("Invented translation accepted: "+out);
    }
    private static void verifyReferences(String th, String actual, String expected) throws Exception {
        String result=TranslationGuard.finish("th",new TranslationGuard.Protected(th,java.util.Collections.emptyList()),actual);
        TranslationGuard.Protected priced=TranslationGuard.protect("th",th);
        if(!priced.markers.isEmpty())result=TranslationGuard.verifyNaturalAmounts("th",priced,result);
        if (!expected.equals(result)) throw new AssertionError(result);
    }
}
