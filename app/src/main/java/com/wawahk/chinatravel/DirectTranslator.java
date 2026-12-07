package com.wawahk.chinatravel;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

final class DirectTranslator implements AutoCloseable {
    private long handle;
    private String loadedModel;
    private static boolean loaded;
    private static synchronized void ensureLibrary() {
        if (!loaded) { System.loadLibrary("chinatravel_hymt"); loaded = true; }
    }
    synchronized void prepare(File model) throws IOException {
        if (!model.isFile()) throw new IOException("ยังไม่มีชุดแปลไทย–จีน ดาวน์โหลด 1.35 GB ในหน้าตั้งค่าก่อน");
        ensureLibrary();
        final String path=model.getAbsolutePath();
        if (handle!=0&&!path.equals(loadedModel)) close();
        if (handle==0) {handle=nativeOpen(path);loadedModel=path;}
        if (handle==0) throw new IOException("เปิดชุดภาษาไม่สำเร็จ");
    }
    synchronized String translate(File model, String source, String text) throws IOException {
        if (!"th".equals(source) && !"zh".equals(source)) throw new IOException("Unsupported source language");
        if (text == null || text.trim().isEmpty()) return "";
        if (text.codePointCount(0, text.length()) > 1300) throw new IOException("ข้อความยาวเกินไป ให้แบ่งเป็นช่วงสั้น ๆ แล้วลองใหม่");
        prepare(model);
        if (model.length()==DirectModelPack.BYTES) return generateHy3(source,text);
        String prepared = TranslationGuard.normalizedDietInput(source,TranslationGuard.neutralizeControlSyntax(text));
        TranslationGuard.Protected input = TranslationGuard.protect(source, prepared);
        if (!input.markers.isEmpty()) {
            // Keep natural language and validate currency outside the model.
            TranslationGuard.Protected natural = new TranslationGuard.Protected(
                    prepared, java.util.Collections.emptyList());
            String out = guardedGenerate(source, natural,
                    "th".equals(source) && prepared.matches("(?s).*(?:อาหารเจ|เมนูเจ|กินเจ|ทานเจ|วีแกน|มังสวิรัติ).*")
                        ? TranslationGuard.instruction(source, natural)
                        : "Translate the following text into " + ("zh".equals(source) ? "Thai" : "natural everyday Simplified Chinese")
                            + ". Only output the translation. Do not add details.\n\n" + prepared);
            return TranslationGuard.verifyNaturalAmounts(source, input, out);
        }
        return guardedGenerate(source, input, TranslationGuard.instruction(source, input));
    }
    private String guardedGenerate(String source, TranslationGuard.Protected input, String prompt) throws IOException {
        String output = generate(prompt);
        try {
            return TranslationGuard.finish(source, input, output);
        } catch (IOException rejected) {
            String retry = "th".equals(source)
                    ? "仅用简体中文输出译文，不要使用日语。保留原文中的菜单类别、饮食词和否定，不补充解释。\n"
                    : "แปลเป็นภาษาไทยเท่านั้น ห้ามเพิ่มภาษาญี่ปุ่นหรือคำอธิบายที่ไม่มีในต้นฉบับ\n";
            return TranslationGuard.finish(source, input, generate(retry + prompt));
        }
    }
    private static boolean diet(String source) {
        return source.matches("(?s).*(?:กิน|ทาน|รับประทาน)(?:\\s*อาหาร)?\\s*เจ(?!อ).*");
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
        return target.replaceAll("对"+food+"(?:没有|无|未出现)过敏(?:的)?症状","不对$1过敏")
                     .replaceAll("(?:没有|无)对?"+food+"过敏(?:的)?症状","不对$1过敏")
                     .replaceAll("(?<!没)有对?"+food+"过敏(?:的)?症状","对$1过敏");
    }
    private static String glossary(String src,String lang){
        String[][] zhTh={
            {"这趟车","รถเที่ยวนี้；与多少钱连用指ค่าโดยสาร，不是ซื้อรถ"},
            {"车票","ตั๋วรถ"},{"票价","ค่าโดยสาร"},{"港元","ดอลลาร์ฮ่องกง"},{"人民币","หยวน"},
            {"元","หยวน，仅在中国货币语境"},{"应付","ต้องจ่าย"},{"还没退","ยังไม่คืน"},
            {"北门","ประตูทิศเหนือ"},{"南门","ประตูทิศใต้"},{"改从","เปลี่ยนไปเข้าทาง"},
            {"花生","ถั่วลิสง"},{"牛奶","นมวัว"},{"过敏","แพ้；保留每种食物是否过敏"},
            {"大豆","ถั่วเหลือง"},{"地铁","รถไฟใต้ดิน"},{"车费","ค่าโดยสาร"}
        };
        String[][] thZh={
            {"กินเจ","食素"},{"ทานเจ","食素"},{"เมนูเจ","素食菜单"},
            {"ผักฉุนห้าอย่าง","五辛"},{"ผักฉุน 5 อย่าง","五辛"},{"นมวัว","牛奶"},{"ไข่ไก่","鸡蛋"},
            {"ถั่วลิสง","花生"},{"น้ำมันงา","芝麻油"},{"กุ้ง","虾"},{"แทน","代替或改为，保留选择"},
            {"ทีมแพ้","球队输"},{"แพ้สองประตู","输了两球"},{"ประตูทิศใต้","南门"},{"จ่าย","支付"},
            {"ดอลลาร์ฮ่องกง","港元"},{"หยวน","人民币元"},{"บาท","泰铢"},{"ค่าโดยสาร","车费"}
        };
        StringBuilder out=new StringBuilder();
        String[][] table=lang.equals("泰语")?zhTh:lang.equals("简体中文")?thZh:new String[0][];
        for(String[] entry:table)if(src.contains(entry[0]))out.append(entry[0]).append("→").append(entry[1]).append("；");
        if(lang.equals("简体中文")&&diet(src))out.append("泰语饮食动词带เจ→食素，准确保留原文是否、能否食用任何明示食材；");
        if(lang.equals("简体中文")&&src.matches("(?s).*แพ้\\s*(?:นม|ไข่|ถั่ว|งา|กุ้ง|ปู|อาหารทะเล|แป้งสาลี|กลูเตน|ปลา).*"))
            out.append("涉及某种食物时，แพ้→对该食物过敏；用于体育时仍是输；区分每个肯定和否定；");
        return out.toString();
    }
    static String preserveFare(String source,String target){
        if (source.matches("(?s).*(?:这|那)趟(?:车|公交|地铁|火车).*\\d.*") &&
            !source.matches("(?s).*(?:买车|车价|买一辆|卖车).*") && !target.contains("ค่าโดยสาร"))
            return target.replaceFirst("((?:รถ|รถไฟ|รถเมล์)เที่ยวนี้|เที่ยวนี้)มีราคา","ค่าโดยสาร$1");
        return target;
    }

    private String generateHy3(String source,String text) throws IOException {
        boolean toChinese="th".equals(source);
        String target=toChinese?"简体中文":"泰语";
        String clean=TranslationGuard.normalizedDietInput(source,TranslationGuard.neutralizeControlSyntax(text));
        String terms=glossary(clean,target);
        String register=toChinese?"用中国人日常交流时自然的普通话，避免书面腔；礼貌程度和原文一致。\n":"";
        String instruction=register+"完整翻译原文的每个分句，保留执行人、肯定和否定、问题、数量和币种；不合并或省略并列项目，不增添事实、解释或限制。术语只用于原文出现的词："+terms+"。\n"
            +"将以下文本翻译为"+target+"，只输出译文，不要解释：\n\n"+(toChinese?clarify(clean):clean);
        String result=generate(instruction).trim();
        if(toChinese){if(diet(clean))result=result.replaceAll("吃素食|吃素|吃斋饭|吃斋","食素");result=restoreAllergyMeaning(clean,result);}
        else result=preserveFare(clean,result);
        TranslationGuard.Protected input=new TranslationGuard.Protected(clean,java.util.Collections.emptyList());
        try {
            return validateHy3(source,input,result);
        } catch(IOException rejected) {
            String strict=toChinese ? "严格按原文逐句翻译。不要补充假设、限制或转折词。术语吃斋只用食素；没有说纯素就不要用纯素。\n"
                    : "แปลเฉพาะต้นฉบับทีละส่วน ห้ามเพิ่มเงื่อนไขหรือคำเชื่อมที่ไม่ได้ระบุ\n";
            String retry=generate(strict+instruction).trim();
            if(toChinese){if(diet(clean))retry=retry.replaceAll("吃素食|吃素|吃斋饭|吃斋","食素");retry=restoreAllergyMeaning(clean,retry);}
            else retry=preserveFare(clean,retry);
            return validateHy3(source,input,retry);
        }
    }
    private static String validateHy3(String source,TranslationGuard.Protected input,String result) throws IOException {
        String translated=TranslationGuard.finish(source,input,result);
        TranslationGuard.Protected amounts=TranslationGuard.protect(source,input.text);
        if(!amounts.markers.isEmpty())return TranslationGuard.verifyNaturalAmounts(source,amounts,translated);
        return translated;
    }
    private String generate(String instruction) throws IOException {
        byte[] out = nativeTranslate(handle, instruction.getBytes(StandardCharsets.UTF_8));
        if (out == null) throw new IOException("ไม่ได้รับคำแปล ลองอีกครั้ง");
        return new String(out, StandardCharsets.UTF_8);
    }
    @Override public synchronized void close() {
        if (handle != 0) { nativeClose(handle); handle = 0; loadedModel = null; }
    }
    private static native long nativeOpen(String file) throws IOException;
    private static native byte[] nativeTranslate(long context, byte[] prompt) throws IOException;
    private static native void nativeClose(long context);
}
