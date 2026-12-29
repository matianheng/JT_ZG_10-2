package com.hndl.ui.server;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Random;

public final class PhoneExportServerTest {
    private static byte[] get(String url, String method, int expected) throws IOException {
        HttpURLConnection c = (HttpURLConnection)new URL(url).openConnection();
        c.setConnectTimeout(3000);
        c.setReadTimeout(3000);
        if (method.startsWith("pin=")) {
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            try (java.io.OutputStream output = c.getOutputStream()) {
                output.write(method.getBytes(StandardCharsets.US_ASCII));
            }
        } else c.setRequestMethod(method);
        try {
            assert c.getResponseCode() == expected : c.getResponseCode();
            if (expected != 200) return new byte[0];
            assert "no-store".equals(c.getHeaderField("Cache-Control"));
            if (!url.endsWith("/")) assert c.getHeaderField("Content-Disposition").contains("attachment");
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream data = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) != -1) data.write(buf, 0, n);
                assert data.size() == (method.equals("HEAD") ? 0 : c.getContentLength());
                return data.toByteArray();
            }
        } finally { c.disconnect(); }
    }

    public static void main(String[] args) throws Exception {
        InetAddress address = InetAddress.getByName("127.0.0.1");
        File dir = Files.createTempDirectory(new File(args[0]).toPath(), "logs").toFile();
        String a = "CAN_20261228_163012_123.asc", b = "CAN_20261229_183054_789.asc";
        String csv = "\uFEFF序号,臂节,砝码\n159,5,0\n162,6,0\n";
        byte[] data = new byte[1048591];
        new Random(42).nextBytes(data);
        Files.write(new File(dir, a).toPath(), data);
        Files.write(new File(dir, b + ".part").toPath(), data);
        Files.write(new File(dir, "other.asc").toPath(), data);
        Files.createSymbolicLink(new File(dir, b).toPath(), new File(dir, a).toPath());
        String base, first;
        try (PhoneExportServer server = new PhoneExportServer(address, dir, null, 2, csv)) {
            base = server.url();
            String form = new String(get(base, "GET", 200), StandardCharsets.UTF_8);
            assert form.contains("name=pin") && !form.contains("123456") && !form.contains(a);
            get(base + a, "GET", 404);
            get(base + "calib_round_2.csv", "GET", 404);
            get(base, "pin=000000", 403);
            get(base, "pin=1234567", 403);
            String home = new String(get(base, "pin=123456", 200), StandardCharsets.UTF_8);
            first = home.split("href='")[1].split("/")[0] + "/";
            base += first;
            assert home.contains(a) && home.contains("calib_round_2.csv") && !home.contains(b);
            assert !home.contains("other.asc") && !home.contains("partial");
            assert Arrays.equals(csv.getBytes(StandardCharsets.UTF_8), get(base + "calib_round_2.csv", "GET", 200));
            assert Arrays.equals(data, get(base + a, "GET", 200));
            get(base + a, "HEAD", 200);
            get(new URL(new URL(base), "/").toString(), "GET", 404);
            get(base, "POST", 404);
            for (String path : new String[]{"other.asc", "../" + a, "%2e%2e/" + a, b, b + ".part", "calib_round_1.csv"})
                get(base + path, "GET", 404);
        }
        try { get(base, "GET", 200); throw new AssertionError("still open"); }
        catch (IOException closed) { /* expected */ }
        try (PhoneExportServer server = new PhoneExportServer(address, dir, b + ".part", 0, null)) {
            get(server.url() + first + b.replace(".asc", "_partial.asc"), "GET", 404);
            String home = new String(get(server.url(), "pin=123456", 200), StandardCharsets.UTF_8);
            String link = server.url() + home.split("href='")[1].split("/")[0] + "/";
            assert Arrays.equals(data, get(link + b.replace(".asc", "_partial.asc"), "GET", 200));
            get(link + a, "GET", 404);
        }
        assert Arrays.equals(Files.readAllBytes(new File(dir, a).toPath()), data);
        System.out.println("Phone export PASS: CSV, ASC, partial, read-only paths, close, source integrity");
    }
}
