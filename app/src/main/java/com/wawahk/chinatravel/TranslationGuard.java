package com.wawahk.chinatravel;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;
import java.util.regex.*;

final class TranslationGuard {
    private static final Pattern SAFE_DIET = Pattern.compile(
        "^(?:(?:พวกเรา|เรา|ฉัน|ดิฉัน|ผม|หนู|ชั้น)\\s*)?(?:ทาน|กิน|รับประทาน)\\s*(?:วีแกน|มังสวิรัติ|อาหารเจ|เจ)(?:\\s*(?:เป็น|แบบ|สูตร)\\s*(?:วีแกน|มังสวิรัติ|อาหารเจ|เจ)?)?(?:\\s*ที่)?\\s*(?:สามารถ\\s*)?(?:กิน|ทาน|รับประทาน)\\s*(?:ไข่(?:ไก่)?\\s*(?:กับ|และ|และก็)\\s*(?:นม|ผลิตภัณฑ์นม)|(?:นม|ผลิตภัณฑ์นม)\\s*(?:กับ|และ|และก็)\\s*ไข่(?:ไก่)?)\\s*(?:ได้|ด้วย)?\\s*(?:ค่ะ|คะ|ครับ|นะคะ)?[.!。！]?$");
    private static final String FIVE_PUNGENT = "(?:(?:ผัก|ผัด)\\s*ฉุน\\s*(?:ทั้ง\\s*)?(?:5|๕|ห้า)\\s*(?:อย่าง|ชนิด|ประเภท)|(?:ผัก\\s*)?ห้าฉุน)";
    private static final Pattern FIVE_SOURCE = Pattern.compile(FIVE_PUNGENT);
    private static final Pattern STRICT_TARGET = Pattern.compile("纯素|純素|全素|严格素食|严格的素食");
    private static final Pattern JAY = Pattern.compile("(?:กิน|ทาน|รับประทาน)(?:\\s*อาหาร)?\\s*เจ(?!อ)");

    static String normalizedDietInput(String source, String text) {
        if(!"th".equals(source))return text;
        String normalized=FIVE_SOURCE.matcher(text).replaceAll("ผักฉุน 5 อย่าง");
        if(JAY.matcher(normalized).find()){
            // Separate joined list words from speech transcription; all source
            // words still go to the engine, including the yes/no in each clause.
            normalized=normalized.replaceAll("((?:กิน|ทาน|ดื่ม|รับประทาน)\\s*นม)\\s*(?=ไข่)", "$1และ")
                .replaceAll("(เจ)\\s*(?=(?:ในร้านนี้|ร้านนี้|ในร้าน|ที่นี่|ร้านคุณ)\\s*(?:พอจะ)?\\s*มี)", "$1, ");
        }
        return normalized;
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
        if(!out.contains("食素") || STRICT_TARGET.matcher(out).find()||
            (!FIVE_SOURCE.matcher(in).find() && !in.contains("ฉุน") && out.contains("五辛"))||
            (!in.matches("(?s).*(?:แต่|ทว่า|อย่างไรก็ตาม|ถึงอย่างนั้น|แม้|ทั้งที่|กลับ).*") &&
              out.matches("(?s).*(?:但(?:是)?|不过|然而|可是).*"))||
            (!in.matches("(?s).*(?:เท่านั้น|กินแต่|กินแค่|กินเฉพาะ|ทานแต่|ทานแค่|ทานเฉพาะ|เพียง|อย่างเดียว).*") &&
              out.matches("(?s).*(?:只吃|仅吃|只能吃|只食用).*")))
            throw new IOException("คำแปลเปลี่ยนความหมายหรือเติมข้อจำกัดเรื่องอาหาร กรุณาลองอีกครั้ง");
    }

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
            if(TH_RESTROOM.matcher(input.text).find())prompt.append("For ห้องน้ำ as a restroom use 洗手间; for a public restroom use 公共洗手间 only if stated. A separate bathing room is 浴室.\n");
            if(TH_TOILET.matcher(input.text).find())prompt.append("For สุขา or ห้องสุขา use 厕所, without adding details.\n");
            if(JAY.matcher(input.text).find())prompt.append("For an explicit eating-เจ expression use 食素, keeping its subject and whether it is negated.\n");
            if(FIVE_SOURCE.matcher(input.text).find())prompt.append("Translate the five pungent plants as 五辛.\n");
            if(input.text.contains("เมนูเจ"))prompt.append("For เมนูเจ use 素食菜单 only where stated.\n");
        } else if(input.text.matches("(?s).*(?:五辛|纯素|蛋奶素|斋食|不含|过敏).*")) {
            prompt.append("Reference: 五辛 → ผักฉุนทั้งห้าชนิด; 蛋奶素 → มังสวิรัติแบบกินไข่และนม; 纯素 → วีแกน; 斋食 → อาหารเจ; 保留否定和过敏信息。\n");
        }
        if(thai)prompt.append("Use natural everyday Mandarin, not formal or literal calques. Keep the same details and politeness as the original.\n");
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
        if ("th".equals(from)) out=spokenMandarin(input.text,preferRestroomTerm(input.text,out));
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

    // Adjust register after translation, never substitute a memorized answer
    // for the original. Whole-utterance patterns intentionally exclude clauses
    // with extra detail, where a short rewrite could discard information.
    static String spokenMandarin(String original,String chinese) {
        String out=chinese;
        // Treat an explicit currency as a unit, not a duplicated classifier.
        boolean contrastingCurrencies=original.matches("(?si).*(?:ดอลลาร์|บาท|HKD|USD|THB|港[币幣元]|美[刀元]|泰[铢銖]).*")
                ||out.matches("(?s).*(?:港[币幣元]|美元|泰[铢銖]).*");
        String yuanUnit=contrastingCurrencies?"元人民币":"元";
        out=out.replaceAll("(("+ZNUM+"))[\\p{Z}\\t]*人民币元", "$1"+yuanUnit)
               .replaceAll("人民币[\\p{Z}\\t]*("+ZNUM+")元", "$1"+yuanUnit);
        String punctuated="[。？?！!]?$";
        if (original.matches("(?s).*(?:ราคา|เท่าไหร่|เท่าไร).*")) {
            out=out.replaceFirst("^(请问[，, ]*)?(这个|那个|这件|那件|这份|那份)(?:的)?价格(?:是|为)?(?:多少(?:钱|元)?|几元)"+punctuated,"$1$2多少钱？")
                   .replaceFirst("^(请问[，, ]*)?价格(?:是|为)?多少(?:钱|元)?"+punctuated,"$1多少钱？")
                   .replaceFirst("^(请问[，, ]*)?(这个|那个|这件|那件|这份|那份)多少钱"+punctuated,"$1$2多少钱？");
            if (!contrastingCurrencies) {
                out=out.replaceFirst("^(这个|那个|这件|那件|这份|那份)(?:的)?价格(?:是|为)?\\s*("+ZNUM+")\\s*元[。.]?$","$1$2元。");
            }
        }
        if (original.matches("(?s).*(?:ห้องน้ำ|ห้องสุขา|สุขา).*(?:ไปทางไหน|ไปยังไง|ไปอย่างไร|ทางไป).*")
                && !TH_BATHING.matcher(original).find()) {
            out=out.replaceFirst("^((?:你好|您好)[，, ]*)?(请问[，, ]*)?(?:去)?((?:公共|公用)?(?:洗手间|卫生间|厕所))(?:怎么走|(?:该)?往哪(?:儿|里|边)?走|该怎么走)"+punctuated,"$1$2$3怎么走？");
        }
        // Keep the separate verbs when someone explicitly says they consume both.
        if(JAY.matcher(original).find()&&original.matches("(?s).*(?:กิน|ดื่ม|ทาน)\\s*นม\\s*(?:กับ|และ)?\\s*ไข่.*")
                && !original.matches("(?s).*(?:ไม่|ห้าม|งด)\\s*(?:กิน|ทาน|ดื่ม)\\s*(?:นม|ไข่).*")) {
            out=out.replaceAll("喝(牛奶|奶)(?:和|与|跟|及|、)(鸡蛋|蛋)(?=[，,。；;]|$)","喝$1、吃$2");
        }
        return out;
    }

    private static final Pattern TH_RESTROOM = Pattern.compile("ห้องน้ำ");
    private static final Pattern TH_TOILET = Pattern.compile("ห้องสุขา|สุขา(?!ภิบาล)");
    private static final Pattern ZH_RESTROOM = Pattern.compile("洗手[间間]|[卫衛]生[间間]|[厕廁]所");
    private static String preferRestroomTerm(String source, String target) {
        boolean restroom=TH_RESTROOM.matcher(source).find(), toilet=TH_TOILET.matcher(source).find();
        // Do not collapse two distinct referents, names quoted in Chinese, or bath/toilet ambiguity.
        if(restroom==toilet || TH_BATHING.matcher(source).find() || ZH_RESTROOM.matcher(source).find()) return target;
        return ZH_RESTROOM.matcher(target).replaceAll(restroom?"洗手间":"厕所");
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
