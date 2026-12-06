package com.wawahk.chinatravel;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;
import java.util.regex.*;

final class TranslationGuard {
    private static final Pattern SAFE_DIET = Pattern.compile(
        "^(?:(?:พวกเรา|เรา|ฉัน|ดิฉัน|ผม|หนู|ชั้น)\\s*)?(?:ทาน|กิน|รับประทาน)\\s*(?:วีแกน|มังสวิรัติ|อาหารเจ|เจ)(?:\\s*(?:เป็น|แบบ|สูตร)\\s*(?:วีแกน|มังสวิรัติ|อาหารเจ|เจ)?)?(?:\\s*ที่)?\\s*(?:สามารถ\\s*)?(?:กิน|ทาน|รับประทาน)\\s*(?:ไข่(?:ไก่)?\\s*(?:กับ|และ|และก็)\\s*(?:นม|ผลิตภัณฑ์นม)|(?:นม|ผลิตภัณฑ์นม)\\s*(?:กับ|และ|และก็)\\s*ไข่(?:ไก่)?)\\s*(?:ได้|ด้วย)?\\s*(?:ค่ะ|คะ|ครับ|นะคะ)?[.!。！]?$");
    // Apply the small grammar only when it can account for the entire utterance.
    // ผัดฉุน is an ASR spelling variant only in the explicit five-plant phrase.

    private static final String FIVE_PUNGENT = "(?:(?:ผัก|ผัด)\\s*ฉุน\\s*(?:ทั้ง\\s*)?(?:5|๕|ห้า)\\s*(?:อย่าง|ชนิด|ประเภท)|(?:ผัก\\s*)?ห้าฉุน)";
    private static final Pattern FIVE_SOURCE = Pattern.compile(FIVE_PUNGENT);
    private static final Pattern STRICT_TARGET = Pattern.compile("纯素|純素|全素|严格素食|严格的素食");
    private static final Pattern JAY = Pattern.compile("(?:กิน|ทาน|รับประทาน)(?:\\s*อาหาร)?\\s*เจ(?!อ)");
    private static final Pattern DIET_ONLY = Pattern.compile(
        "^(พวกเรา|เรา|ฉัน|ดิฉัน|ผม|หนู|ชั้น)?\\s*(?:กิน|ทาน|รับประทาน)\\s*(?:อาหาร\\s*)?(เจ|มังสวิรัติ|วีแกน)"
        + "(?:\\s*[,，;；]?\\s*(แต่|แล้วก็|และ|ก็)?\\s*ไม่\\s*(?:กิน|ทาน|รับประทาน)\\s*("+FIVE_PUNGENT+"))?"
        + "\\s*(?:ค่ะ|คะ|ครับ|นะคะ|นะครับ)?\\s*[.!。！]?$");

    private static final String DAIRY = "(?:ผลิตภัณฑ์นม|นมวัว|นม)";
    private static final String EGG = "ไข่(?:ไก่)?";
    private static final String CONJ_LIST = "\\s*(?:(?:และก็|และ|กับ)\\s*)?";
    private static final String ALLOW_DAIRY_EGGS = "(?:(?<dairyA>"+DAIRY+")"+CONJ_LIST+EGG
        +"|"+EGG+CONJ_LIST+"(?<dairyB>"+DAIRY+"))";
    private static final Pattern DIET_PLUS = Pattern.compile(
        "^(?<person>พวกเรา|เรา|ฉัน|ดิฉัน|ผม|หนู|ชั้น)?\\s*(?:กิน|ทาน|รับประทาน)\\s*(?:อาหาร\\s*)?(?<diet>เจ|มังสวิรัติ)"
        +"\\s*(?:(?:แบบ|สูตร)(?:\\s*ที่)?\\s*)?(?:สามารถ\\s*)?(?:กิน|ทาน|ดื่ม|รับประทาน)\\s*"
        +ALLOW_DAIRY_EGGS+"\\s*(?:ได้|ด้วย)?\\s*[,，;；]?\\s*(?<connector>แต่|แล้วก็|และ|ก็)?\\s*"
        +"ไม่\\s*(?:กิน|ทาน|รับประทาน)\\s*"+FIVE_PUNGENT+"\\s*(?:ค่ะ|คะ|ครับ|นะคะ|นะครับ)?\\s*[.!。！]?$");
    private static String dietWithDairyEggs(String raw) {
        Matcher m=DIET_PLUS.matcher(raw);
        if(!m.matches())return null;
        String person=m.group("person"),dairy=m.group("dairyA");
        boolean eggsFirst=dairy==null;
        if(dairy==null)dairy=m.group("dairyB");
        String subject=person==null?"":("เรา".equals(person)||"พวกเรา".equals(person)?"我们":"我");
        String drink="ผลิตภัณฑ์นม".equals(dairy)?"吃奶制品":("นมวัว".equals(dairy)?"喝牛奶":"喝奶");
        String foods=eggsFirst?"吃鸡蛋、"+drink:drink+"、吃鸡蛋";
        String join="แต่".equals(m.group("connector"))?"但":(m.group("connector")==null?"":"也");
        return subject+("เจ".equals(m.group("diet"))?"食素":"吃素食")+"，可以"+foods+"，"+join+"不吃五辛。";
    }

    private static String dietClauses(String raw) {
        Matcher m=DIET_ONLY.matcher(raw);
        if(!m.matches()) return null;
        String person=m.group(1);
        String subject=person==null?"":("เรา".equals(person)||"พวกเรา".equals(person)?"我们":"我");
        String diet="เจ".equals(m.group(2))?"食素":("วีแกน".equals(m.group(2))?"吃纯素":"吃素食");
        if(m.group(4)==null) return subject+diet+"。";
        String connector=m.group(3);
        String join="แต่".equals(connector)?"但":(connector==null?"":"也");
        return subject+diet+"，"+join+"不吃五辛。";
    }

    static String normalizedDietInput(String source, String text) {
        return "th".equals(source) ? FIVE_SOURCE.matcher(text).replaceAll("ผักฉุน 5 อย่าง") : text;
    }

    private static void verifyDietFidelity(String from,String in,String out) throws IOException {
        if(!"th".equals(from)||!JAY.matcher(in).find()||in.contains("วีแกน"))return;
        boolean sourceDairy=in.matches("(?s).*(?:กิน|ทาน|ดื่ม|รับประทาน|ใส่|มี)\\s*(?:ผลิตภัณฑ์นม|นม).*")
            ||in.matches("(?s).*ไข่(?:ไก่)?\\s*(?:กับ|และ|หรือ)?\\s*(?:ผลิตภัณฑ์นม|นม).*");
        boolean sourceEggs=in.contains("ไข่");
        if((sourceDairy&&!out.matches("(?s).*(?:奶|乳制品|乳製品).*"))||
           (sourceEggs&&!out.matches("(?s).*(?:蛋|卵).*"))||
           (FIVE_SOURCE.matcher(in).find()&&!out.contains("五辛")))
            throw new IOException("คำแปลตกข้อมูลเกี่ยวกับอาหาร กรุณาลองอีกครั้ง");
        if(STRICT_TARGET.matcher(out).find()||
            (!FIVE_SOURCE.matcher(in).find() && !in.contains("ฉุน") && out.contains("五辛"))||
            (!in.matches("(?s).*(?:แต่|ทว่า|อย่างไรก็ตาม|ถึงอย่างนั้น|แม้|ทั้งที่|กลับ).*") &&
              out.matches("(?s).*(?:但(?:是)?|不过|然而|可是).*"))||
            (!in.matches("(?s).*(?:เท่านั้น|กินแต่|กินแค่|กินเฉพาะ|ทานแต่|ทานแค่|ทานเฉพาะ|เพียง|อย่างเดียว).*") &&
              out.matches("(?s).*(?:只吃|仅吃|只能吃|只食用).*")))
            throw new IOException("คำแปลเปลี่ยนความหมายหรือเติมข้อจำกัดเรื่องอาหาร กรุณาลองอีกครั้ง");
    }

    static String dietaryStatement(String direction, String s) {
        if (!"th".equals(direction)) return null;
        final String raw = s.trim();
        String composed=dietWithDairyEggs(raw);
        if(composed==null)composed=dietClauses(raw);
        if(composed!=null)return composed;
        if (!SAFE_DIET.matcher(raw).matches()) return null;
        final String subject = raw.startsWith("เรา") || raw.startsWith("พวกเรา") ? "我们" : "我";
        return subject + "吃蛋奶素，可以吃鸡蛋和奶制品。";
    }
    private static final Pattern MENU_REQUEST = Pattern.compile(
        "^(สวัสดี(?:ค่ะ|คะ|ครับ)?)?(?:ขอโทษ(?:นะ)?(?:ค่ะ|คะ|ครับ)?|ขอถามหน่อย(?:นะ)?(?:ค่ะ|คะ|ครับ)?|ขอสอบถาม)?"
        + "(พวกเรา|ฉัน|ดิฉัน|ผม|เรา|หนู|ชั้น)?(?:กิน|ทาน|รับประทาน)(?:อาหาร)?(เจ|มังสวิรัติ|วีแกน)"
        + "(?:นะคะ|ค่ะ|คะ|ครับ|นะ)?(?:(?:ที่นี่|ในร้านนี้|ในร้าน|ร้านนี้|ที่ร้านนี้|ร้านคุณ|ที่ร้านคุณ))?"
        + "(?:พอจะ|มีไหม|มีหรือเปล่า)?มี(?:เมนู|อาหาร)(เจ|มังสวิรัติ|วีแกน)"
        + "(?:ให้(?:ฉัน|ดิฉัน|ผม|เรา|หนู|ชั้น)?(?:เลือก|กิน|ทาน|รับประทาน))?"
        + "(?:อะไร|อะไรบ้าง|บ้าง)?(?:มั้ย|ไหม|หรือเปล่า|หรือไม่|บ้าง)(?:นะคะ|ค่ะ|คะ|ครับ|ฮะ)?[?？.。!！]*$");
    private static final Pattern MENU_ONLY = Pattern.compile(
        "^(ขอถามหน่อย|ขอสอบถาม|ขอโทษ(?:นะ)?(?:ค่ะ|คะ|ครับ)?)?"
        + "(ในร้านนี้|ร้านนี้|ที่ร้านนี้|ที่นี่|ร้านคุณ|ที่ร้านคุณ)?(?:พอจะ|พอ)?มี(?:เมนู|อาหาร)"
        + "(เจ|มังสวิรัติ|วีแกน)(?:อะไรบ้าง|บ้าง)?(?:ไหม|มั้ย|หรือเปล่า|หรือไม่)(?:นะคะ|ค่ะ|คะ|ครับ|ฮะ)?[?？!！]*$");
    private static final Pattern TH_DIET_TERM = Pattern.compile(
        "(?:เมนู|อาหาร|กิน|ทาน|รับประทาน)\\s*เจ(?!อ)|มังสวิรัติ|วีแกน");
    private static final Pattern TH_VEGAN = Pattern.compile("วีแกน");
    private static final Pattern KANA = Pattern.compile("[\\u3041-\\u3096\\u30A1-\\u30FA\\uFF66-\\uFF9F]+");
    private static void verifyNoAddedKana(String input, String output) throws IOException {
        // Preserve a literal Japanese name/quotation written in the source; reject new kana in either target.
        Map<String,Integer> counts = new HashMap<>();
        Matcher a = KANA.matcher(input);
        while (a.find()) counts.merge(a.group(), 1, Integer::sum);
        Matcher b = KANA.matcher(output);
        while (b.find()) {
            int remaining = counts.getOrDefault(b.group(), 0);
            if (remaining == 0) throw new IOException("คำแปลมีอักษรญี่ปุ่นที่ไม่มีในต้นฉบับ กรุณาลองแปลใหม่");
            counts.put(b.group(), remaining - 1);
        }
    }

    static String restaurantMenu(String from, String source) {
        if (!"th".equals(from)) return null;
        // Match the whole affirmative + question, not fragments inside negations or reports.
        String key = source.replaceAll("[\\s\\p{Z}\\u200B\\u200C\\u200D,，.。]", "");
        Matcher shortMenu = MENU_ONLY.matcher(key);
        if (shortMenu.matches()) {
            String venue = shortMenu.group(2);
            String place = venue == null ? "" : venue.contains("ร้านคุณ") ? "你们店"
                    : venue.equals("ที่นี่") ? "这里" : "这家店";
            String term = shortMenu.group(3).equals("วีแกน") ? "纯素" : "素食";
            boolean justFood = key.matches(".*มีอาหาร(?:เจ|มังสวิรัติ|วีแกน).*");
            return (shortMenu.group(1) == null ? "" : "请问") + place + "有"
                    + term + (justFood ? "" : "菜单") + "吗？";
        }
        Matcher m = MENU_REQUEST.matcher(key);
        if (!m.matches()) return null;
        String diet = m.group(3), menu = m.group(4);
        String subject = "พวกเรา".equals(m.group(2)) || "เรา".equals(m.group(2)) ? "我们" : "我";
        String first = diet.equals("เจ") ? subject + "食素"
                : diet.equals("วีแกน") ? subject + "吃纯素" : subject + "吃素食";
        String second = menu.equals("เจ")
                ? "素食菜单"
                : menu.equals("วีแกน") ? "纯素菜" : "素食菜";
        String venue = key.contains("ร้านคุณ") ? "你们店" : (key.contains("ร้าน") ? "这家店" : (key.contains("ที่นี่")?"这里":""));
        String greeting = m.group(1)!=null ? "你好，" : "";
        String polite = key.startsWith("ขอถาม") || key.startsWith("ขอสอบถาม") || key.startsWith("ขอโทษ") ? "请问" : "";
        return greeting + first + "，" + polite + venue + "有" + second + "吗？";
    }
    static String neutralizeControlSyntax(String s) {
        return s.replace("<｜hy_", "〈｜hy_").replace("<|hy_", "〈|hy_")
                .replace("ZXAMOUNT", "ＺＸＡＭＯＵＮＴ");
    }
    private static final String ARABIC = "(?<![0-9.,])(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\\.[0-9]+)?";
    private static final String CH = "[零〇一二两兩三四五六七八九十百千万萬亿億点\\.]+";
    private static final String ZNUM = "(?:" + ARABIC + "|" + CH + ")";
    private static final Pattern TH_CURRENCY = Pattern.compile("(" + ARABIC + ")\\s*(ดอลลาร์ฮ่องกง|ดอลลาร์สหรัฐ|หยวน(?:จีน)?|เหรินหมินปี้|บาท|HKD|USD|CNY|RMB|THB)", Pattern.CASE_INSENSITIVE);
    private static final Pattern ZH_CURRENCY = Pattern.compile("(" + ZNUM + ")\\s*(人民币|港元|港币|港幣|泰铢|泰銖|美元|元|块钱|塊錢|块|塊|圆|圓)"
        + "(?:(?:零)?([0-9零一二两兩三四五六七八九])(?:角|毛))?(?:(?:零)?([0-9零一二两兩三四五六七八九])分)?");
    private static final Pattern MARKER = Pattern.compile("ZXAMOUNT[0-9]{3}XZ", Pattern.CASE_INSENSITIVE);
    static final class Protected {
        final String text; final List<String> markers;
        Protected(String text,List<String> markers){this.text=text;this.markers=markers;}
    }
    static Protected protect(String source, String text) {
        String normalized = text;
        for (int i=0;i<10;i++) normalized = normalized.replace((char)('๐'+i),(char)('0'+i))
                .replace((char)('０'+i),(char)('0'+i));
        final boolean thai = "th".equals(source);
        Matcher matcher = (thai?TH_CURRENCY:ZH_CURRENCY).matcher(normalized);
        StringBuffer str = new StringBuffer();
        List<String> markers = new ArrayList<>();
        while (matcher.find()) {
            String amount = thai ? matcher.group(1).replace(",","") : chineseNumber(matcher.group(1));
            if (amount == null) continue;
            final String unit = matcher.group(2);
            if (!thai && (matcher.group(3)!=null || matcher.group(4)!=null)) {
                BigDecimal x = new BigDecimal(amount);
                if (matcher.group(3)!=null) x=x.add(BigDecimal.valueOf(chDigit(matcher.group(3).charAt(0)),1));
                if (matcher.group(4)!=null) x=x.add(BigDecimal.valueOf(chDigit(matcher.group(4).charAt(0)),2));
                amount=x.toPlainString();
            }
            String label;
            if (thai) {
                String key=unit.toLowerCase(Locale.ROOT);
                label=key.equals("hkd")||key.equals("ดอลลาร์ฮ่องกง")?"港元"
                    :key.equals("usd")||key.equals("ดอลลาร์สหรัฐ")?"美元"
                    :key.equals("thb")||key.equals("บาท")?"泰铢":"元";
            } else {
                label=unit.startsWith("港")?" ดอลลาร์ฮ่องกง":unit.startsWith("泰")?" บาท":unit.equals("美元")?" ดอลลาร์สหรัฐ":" หยวน";
            }
            String name=String.format(Locale.ROOT,"ZXAMOUNT%03dXZ",markers.size());
            markers.add(amount+label);
            matcher.appendReplacement(str,Matcher.quoteReplacement(name));
        }
        matcher.appendTail(str);
        return new Protected(str.toString(), markers);
    }
    private static int chDigit(char c) {
        if (c>='0'&&c<='9') return c-'0';
        if(c=='〇')return 0;
        if(c=='两'||c=='兩')return 2;
        return "零一二三四五六七八九".indexOf(c);
    }
    static String chineseNumber(String raw) {
        if (raw.matches("[0-9,]+(?:\\.[0-9]+)?")) return raw.replace(",","");
        String[] parts=raw.replace('点','.').split("\\.",-1);
        if (parts.length>2 || parts[0].isEmpty()) return null;
        String whole=parts[0];
        long total=0,section=0,unit=0;
        boolean have=false, scale=false;
        if (whole.chars().allMatch(c -> chDigit((char)c)>=0)) {
            for(char c:whole.toCharArray())total=total*10+chDigit(c);
        } else {
            for(char c:whole.toCharArray()){
                int digit=chDigit(c);
                if(digit>=0){unit=digit;have=true;continue;}
                int mul=c=='十'?10:c=='百'?100:c=='千'?1000:(c=='万'||c=='萬')?10000:(c=='亿'||c=='億')?100000000:0;
                if(mul==0)return null;
                if(mul>=10000){long value=section+(have?unit:0);total+=(value==0&&!have&&!scale?1:value)*mul;section=0;}
                else section+=(have?unit:1)*mul;
                have=false;unit=0;scale=true;
            }
            total+=section+(have?unit:0);
        }
        if(parts.length==1)return Long.toString(total);
        if(parts[1].isEmpty())return null;
        StringBuilder s=new StringBuilder().append(total).append('.');
        for(char c:parts[1].toCharArray()){int d=chDigit(c);if(d<0)return null;s.append(d);}
        return s.toString();
    }
    static String verifyNaturalAmounts(String source, Protected original, String translated) throws IOException {
        String target = "th".equals(source) ? "zh" : "th";
        // Compare amounts in the same canonical form in both texts. Preserve count
        // and order so a changed or silently omitted price never appears as verified.
        List<String> expected = new ArrayList<>();
        for (String amount : original.markers) expected.addAll(protect(target, amount).markers);
        if (expected.size() != original.markers.size()
                || !expected.equals(protect(target, translated).markers)) throw markerError();
        return translated;
    }

    static String instruction(String source,Protected input) {
        boolean thai="th".equals(source);
        StringBuilder prompt = new StringBuilder();
        // Context-sensitive glossary guidance, never a substring substitution.
        if(thai) {
            if(input.text.contains("ห้องน้ำ"))prompt.append("ห้องน้ำสาธารณะ = 公共洗手间; ห้องอาบน้ำ = 浴室.\n");
            if(input.text.matches("(?s).*(?:วีแกน|มังสวิรัติ|อาหารเจ|เมนูเจ|กินเจ|ทานเจ|ห้าฉุน|ไข่|นม).*"))
                prompt.append("References: วีแกน → 纯素; มังสวิรัติ → 素食; อาหารเจ → 素食; เมนูเจ → 素食菜单; กินเจ → 食素; ผักฉุนห้าชนิด → 五辛; someone who eats eggs and dairy without meat → 蛋奶素. Keep who can and cannot eat each ingredient and keep statements distinct from questions.\n");
        } else if(input.text.matches("(?s).*(?:五辛|纯素|蛋奶素|斋食|不含|过敏).*")) {
            prompt.append("Reference: 五辛 → ผักฉุนทั้งห้าชนิด; 蛋奶素 → มังสวิรัติแบบกินไข่และนม; 纯素 → วีแกน; 斋食 → อาหารเจ; 保留否定和过敏信息。\n");
        }
        if(!input.markers.isEmpty()) prompt.append("Keep each opaque ZXAMOUNT...XZ label exactly once, in source order. Do not replace it or add a currency unit next to it.\n");
        prompt.append("Translate the following text from ").append(thai?"Thai into Simplified Chinese":"Simplified Chinese into Thai")
            .append("; output only the translation, preserving amounts and meaning. Do not add explanations, assumptions, or details not stated in the source.\n\n")
            .append(input.text);
        return prompt.toString();
    }
    static String finish(String from,Protected input,String result) throws IOException {
        String out=result.trim();
        Matcher m=MARKER.matcher(out);
        StringBuffer restored=new StringBuffer();
        int i=0;
        while(m.find()){
            if(i>=input.markers.size()||!m.group().equalsIgnoreCase(String.format(Locale.ROOT,"ZXAMOUNT%03dXZ",i)))throw markerError();
            m.appendReplacement(restored,Matcher.quoteReplacement(input.markers.get(i++)));
        }
        m.appendTail(restored);
        if(i!=input.markers.size()||restored.toString().toUpperCase(Locale.ROOT).contains("ZXAMOUNT"))throw markerError();
        out=resolveExplicitPublicToilet(from, input.text, restored.toString());
        Pattern target=Pattern.compile("th".equals(from)?"\\p{IsHan}":"[\\u0E01-\\u0E5B]");
        if(out.isEmpty()||(!target.matcher(out).find() && input.text.matches("(?s).*\\p{L}.*")))throw new IOException("ตรวจภาษาในคำแปลไม่ได้ ลองแบ่งข้อความแล้วแปลใหม่");
        verifyNoAddedKana(input.text, out);
        verifyDietFidelity(from,input.text,out);
        if ("th".equals(from) && TH_DIET_TERM.matcher(input.text).find() && !out.matches("(?s).*[素斋齋].*"))
            throw new IOException("คำแปลตกคำเกี่ยวกับอาหารเจหรือมังสวิรัติ กรุณาลองแปลใหม่");
        if ("th".equals(from) && TH_VEGAN.matcher(input.text).find() && !out.matches("(?s).*(?:纯素|純素|全素|[Vv]egan).*"))
            throw new IOException("คำแปลตกคำว่าวีแกน กรุณาลองแปลใหม่");
        if(out.contains("\ufffd")||out.contains("<｜hy_"))throw new IOException("คำแปลไม่สมบูรณ์ กรุณาลองอีกครั้ง");
        return out;
    }

    // Thai explicitly names an accessible public toilet, rather than an unknown bathroom.
    // Correct a single wrong referent only when there is no competing bathing-room context.
    private static final Pattern PUBLIC_TOILET = Pattern.compile("ห้องน้ำสาธารณะ|สุขาสาธารณะ|ห้องสุขาสาธารณะ");
    private static final Pattern TH_BATHING = Pattern.compile("อาบน้ำ|ฝักบัว|อ่างอาบน้ำ|ชำระล้าง");
    private static final Pattern ZH_BATHROOM = Pattern.compile("(?:公共|公用)?(?:浴室|浴间|洗澡间)");
    private static String resolveExplicitPublicToilet(String from, String original, String chinese) {
        if (!"th".equals(from) || TH_BATHING.matcher(original).find()) return chinese;
        Matcher terms = PUBLIC_TOILET.matcher(original);
        if (!terms.find() || terms.find()) return chinese;
        if (chinese.contains("洗手间") || chinese.contains("卫生间") || chinese.contains("厕所")) return chinese;
        Matcher mistake = ZH_BATHROOM.matcher(chinese);
        if (!mistake.find()) return chinese;
        int start = mistake.start(), end = mistake.end();
        if (mistake.find()) return chinese;
        return chinese.substring(0,start) + "公共洗手间" + chinese.substring(end);
    }
    private static IOException markerError(){return new IOException("ตรวจสอบจำนวนเงินในคำแปลไม่ได้ ลองแบ่งข้อความเป็นประโยคสั้น ๆ");}
}
