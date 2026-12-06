package com.wawahk.chinatravel;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

final class DirectTranslator implements AutoCloseable {
    private long handle;
    private static boolean loaded;
    private static synchronized void ensureLibrary() {
        if (!loaded) { System.loadLibrary("chinatravel_hymt"); loaded = true; }
    }
    synchronized String translate(File model, String source, String text) throws IOException {
        if (!"th".equals(source) && !"zh".equals(source)) throw new IOException("Unsupported source language");
        if (text == null || text.trim().isEmpty()) return "";
        if (text.codePointCount(0, text.length()) > 1300) throw new IOException("ข้อความยาวเกินไป ให้แบ่งเป็นช่วงสั้น ๆ แล้วลองใหม่");
        String scoped = TranslationGuard.restaurantMenu(source, text);
        if (scoped == null) scoped = TranslationGuard.dietaryStatement(source, text);
        if (scoped != null) return scoped;
        if (!model.isFile()) throw new IOException("ยังไม่มีชุดแปลไทย–จีน ดาวน์โหลด 1.13 GB ในหน้าตั้งค่าก่อน");
        ensureLibrary();
        if (handle == 0) handle = nativeOpen(model.getAbsolutePath());
        String prepared = TranslationGuard.neutralizeControlSyntax(text);
        TranslationGuard.Protected input = TranslationGuard.protect(source, prepared);
        if (!input.markers.isEmpty()) {
            // Keep natural language and validate currency outside the model.
            TranslationGuard.Protected natural = new TranslationGuard.Protected(
                    prepared, java.util.Collections.emptyList());
            String out = TranslationGuard.finish(source, natural,
                    generate("Translate the following text into " + ("zh".equals(source) ? "Thai" : "Simplified Chinese")
                            + ". Only output the translation. Do not add details.\n\n" + prepared));
            return TranslationGuard.verifyNaturalAmounts(source, input, out);
        }
        return TranslationGuard.finish(source, input,
                generate(TranslationGuard.instruction(source, input)));
    }
    private String generate(String instruction) throws IOException {
        byte[] out = nativeTranslate(handle, instruction.getBytes(StandardCharsets.UTF_8));
        if (out == null) throw new IOException("ไม่ได้รับคำแปล ลองอีกครั้ง");
        return new String(out, StandardCharsets.UTF_8);
    }
    @Override public synchronized void close() {
        if (handle != 0) { nativeClose(handle); handle = 0; }
    }
    private static native long nativeOpen(String file) throws IOException;
    private static native byte[] nativeTranslate(long context, byte[] prompt) throws IOException;
    private static native void nativeClose(long context);
}
