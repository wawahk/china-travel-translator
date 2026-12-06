package com.wawahk.chinatravel;

import android.content.Context;
import android.net.ConnectivityManager;
import android.os.StatFs;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.Locale;

final class DirectModelPack {
    static final long BYTES = 1348432160L;
    static final String SHA = "bae6e591103654ff43ef0de7d1492f6e6df1f955505f6bb2cc52e86fc399a942";
    private static final String URL = "https://huggingface.co/tencent/Hy-MT3-1.8B-GGUF/resolve/main/Hy-MT3-1.8B-Q4_K_M.gguf";
    final File directory, model;
    DirectModelPack(Context context) {
        directory = new File(context.getNoBackupFilesDir(), "direct-th-zh");
        model = new File(directory, "hymt3-" + SHA.substring(0, 12) + ".gguf");
    }
    boolean ready() { return model.isFile() && model.length() == BYTES; }
    File forTranslation() {
        if (ready()) return model;
        File installedV2=new File(directory,"hymt2-dc5f44fcf1fa.gguf");
        return installedV2.isFile()&&installedV2.length()==1133080448L?installedV2:model;
    }
    interface Progress { void report(int percent); }
    synchronized void download(Progress progress) throws Exception {
        if (ready()) return;
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("เปิดพื้นที่เก็บชุดภาษาไม่ได้");
        File part = new File(directory, ".hymt3-download");
        long offset = part.length();
        if (offset > BYTES) { if (!part.delete()) throw new IOException("ล้างไฟล์ที่ดาวน์โหลดไม่ครบไม่ได้"); offset = 0; }
        if (new StatFs(directory.getPath()).getAvailableBytes() < BYTES - offset + 100_000_000L)
            throw new IOException("พื้นที่ไม่พอ ต้องมีพื้นที่สำหรับชุดภาษา 1.35 GB");
        if (offset < BYTES) {
            HttpURLConnection c = (HttpURLConnection) new URL(URL).openConnection();
            c.setConnectTimeout(20000); c.setReadTimeout(45000);
            c.setRequestProperty("Accept-Encoding", "identity");
            if (offset > 0) c.setRequestProperty("Range", "bytes=" + offset + "-");
            try {
                int code = c.getResponseCode();
                if (code == 200) offset = 0;
                else if (code == 206 && offset > 0) {
                    String expect = "bytes " + offset + "-" + (BYTES - 1) + "/" + BYTES;
                    if (!expect.equals(c.getHeaderField("Content-Range"))) throw new IOException("ช่วงไฟล์ไม่ถูกต้อง");
                } else throw new IOException("ดาวน์โหลดชุดภาษาไม่สำเร็จ (HTTP " + code + ")");
                try (InputStream in = c.getInputStream();
                     OutputStream out = new BufferedOutputStream(new FileOutputStream(part, offset > 0))) {
                    byte[] buf = new byte[256 * 1024]; int n, last = -1;
                    long total = offset;
                    while ((n = in.read(buf)) != -1) {
                        if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
                        total += n;
                        if (total > BYTES) throw new IOException("ขนาดไฟล์ไม่ตรงกับชุดภาษา");
                        out.write(buf, 0, n);
                        int percent = (int)(100 * total / BYTES);
                        if (percent != last) { last = percent; progress.report(percent); }
                    }
                    if (total != BYTES) throw new IOException("ดาวน์โหลดชุดภาษาไม่ครบ ลองต่อได้โดยไม่เริ่มใหม่");
                }
            } finally { c.disconnect(); }
        }
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new BufferedInputStream(new FileInputStream(part))) {
            byte[] buf = new byte[256 * 1024]; int n;
            while ((n = in.read(buf)) != -1) md.update(buf, 0, n);
        }
        StringBuilder hash = new StringBuilder();
        for (byte b : md.digest()) hash.append(String.format(Locale.ROOT, "%02x", b & 255));
        if (!SHA.contentEquals(hash)) { part.delete(); throw new IOException("ไฟล์ชุดภาษาเสียหาย กรุณาดาวน์โหลดใหม่"); }
        if (!part.renameTo(model)) throw new IOException("ย้ายชุดภาษาเข้าพื้นที่แอปไม่ได้");
    }
}
