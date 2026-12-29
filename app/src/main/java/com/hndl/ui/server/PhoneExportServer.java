package com.hndl.ui.server;

import java.io.BufferedInputStream;
import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Read-only, single-interface share. Request paths only select entries in this snapshot. */
public final class PhoneExportServer implements Closeable {
    private final Map<String, File> logs = new LinkedHashMap<>();
    private final Set<Socket> clients = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final ServerSocket listener;
    private final String path = "/" + UUID.randomUUID().toString().replace("-", "") + "/";
    // The PIN is shared by the fleet. Keep both the invitation and download URLs session-specific.
    public static final String PIN = "123456";
    private final String ticket = UUID.randomUUID().toString() + "/";
    private final String csvName;
    private final byte[] csv, page;

    public PhoneExportServer(InetAddress address, File dir, String chosen, int stage, String table)
            throws IOException {
        if (address == null || address.isAnyLocalAddress() || address.isMulticastAddress())
            throw new IOException("请选择本地网络地址");
        csvName = "calib_round_" + stage + ".csv";
        csv = table == null ? null : table.getBytes(StandardCharsets.UTF_8);
        File[] list = dir.getCanonicalFile().listFiles();
        if (list != null) {
            Arrays.sort(list, Collections.reverseOrder());
            for (File f : list) {
                String name = f.getName();
                if (chosen != null && !chosen.equals(name)) continue;
                if (name.matches("CAN_[0-9]{8}_[0-9]{6}_[0-9]{3}\\.asc(\\.part)?")
                        && (chosen != null || !name.endsWith(".part"))
                        && f.isFile() && f.length() > 0 && f.getCanonicalFile().equals(f.getAbsoluteFile()))
                    logs.put(name.replace(".asc.part", "_partial.asc"), f);
            }
        }
        if (logs.isEmpty() && (chosen != null || csv == null)) throw new IOException("找不到已保存的报文");
        StringBuilder html = new StringBuilder("<!doctype html><html lang=zh><meta charset=utf-8>"
                + "<meta name=viewport content='width=device-width,initial-scale=1'><title>骏通 · 采集文件</title>"
                + "<style>body{margin:24px auto;padding:0 16px;max-width:540px;background:#f3f6fa;"
                + "color:#142944;font:16px sans-serif}a{display:block;background:white;padding:18px;"
                + "border-radius:12px;color:#075ac2;text-decoration:none;margin:12px 0;overflow-wrap:anywhere}"
                + "small{display:block;color:#526479;margin-top:6px}</style><h2>骏通 · 采集文件</h2>"
                + "<p>点文件下载，请保持车载屏导出窗口打开。</p>");
        if (csv != null) html.append("<a download href='").append(ticket).append(csvName).append("'>第 ")
                .append(stage).append(" 轮 · 五 / 六节采集列表 CSV<small>含空钩、带载及删除标记</small></a>");
        html.append("<h3>CAN 报文 · ").append(logs.size()).append(" 份</h3>");
        for (Map.Entry<String, File> entry : logs.entrySet()) {
            String name = entry.getKey();
            html.append("<a download href='").append(ticket).append(name).append("'>").append(name).append("<small>")
                    .append(name.endsWith("_partial.asc") ? "中断记录，可能不完整 · " : "")
                    .append((entry.getValue().length() + 1023) / 1024).append(" KB</small></a>");
        }
        page = html.append("</html>").toString().getBytes(StandardCharsets.UTF_8);
        listener = new ServerSocket(0, 4, address);
        new Thread(this::accept, "phone-export").start();
    }

    public String url() {
        return "http://" + listener.getInetAddress().getHostAddress() + ":" + listener.getLocalPort() + path;
    }

    private void accept() {
        try {
            while (!listener.isClosed()) {
                Socket socket = listener.accept();
                if (clients.size() >= 4) { socket.close(); continue; }
                clients.add(socket);
                if (listener.isClosed()) { socket.close(); clients.remove(socket); break; }
                new Thread(() -> serve(socket), "phone-download").start();
            }
        } catch (IOException stopped) {
            close();
        }
    }

    private static void header(OutputStream out, String status, String name, long length) throws IOException {
        String type = name == null ? "text/html; charset=utf-8" :
                name.endsWith(".csv") ? "text/csv; charset=utf-8" : "application/octet-stream";
        String disposition = name == null ? "" : "Content-Disposition: attachment; filename=\"" + name + "\"\r\n";
        out.write(("HTTP/1.1 " + status + "\r\nContent-Type: " + type + "\r\n" + disposition +
                "Content-Length: " + length + "\r\nConnection: close\r\nCache-Control: no-store\r\n" +
                "Referrer-Policy: no-referrer\r\nX-Content-Type-Options: nosniff\r\n\r\n")
                .getBytes(StandardCharsets.US_ASCII));
    }

    private static void login(OutputStream out, boolean failed, boolean body) throws IOException {
        byte[] data = ("<!doctype html><html lang=zh><meta charset=utf-8>"
                + "<meta name=viewport content='width=device-width,initial-scale=1'><title>骏通 · 手机导出</title>"
                + "<style>body{padding:24px;color:#142944;background:#f3f6fa;font:18px sans-serif}"
                + "input,button{box-sizing:border-box;width:100%;font-size:20px;padding:14px;margin:12px 0;"
                + "border:1px solid #aabbd0;border-radius:12px}button{background:#075ac2;color:white}</style>"
                + "<h2>骏通 · 手机导出</h2>" + (failed ? "<p>口令错误，请核对屏幕上的六位口令。</p>" : "")
                + "<form method=post><label>下载口令<input name=pin type=password autocomplete=off "
                + "inputmode=numeric required pattern='[0-9]{6}' maxlength=6></label>"
                + "<button>查看采集文件</button></form></html>").getBytes(StandardCharsets.UTF_8);
        header(out, failed ? "403 Forbidden" : "200 OK", null, data.length);
        if (body) out.write(data);
    }

    private static boolean validPin(String request, InputStream in) throws IOException {
        byte[] expected = ("pin=" + PIN).getBytes(StandardCharsets.US_ASCII);
        int length = -1;
        for (String field : request.split("\r\n")) {
            if (field.regionMatches(true, 0, "Transfer-Encoding:", 0, 18)) return false;
            if (!field.regionMatches(true, 0, "Content-Length:", 0, 15)) continue;
            if (length != -1 || !field.substring(15).trim().equals(Integer.toString(expected.length)))
                return false;
            length = expected.length;
        }
        if (length != expected.length) return false;
        byte[] bytes = new byte[length];
        for (int i = 0; i < length; i++) {
            int value = in.read();
            if (value < 0) return false;
            bytes[i] = (byte)value;
        }
        return Arrays.equals(bytes, expected);
    }

    private void serve(Socket client) {
        try (Socket socket = client) {
            socket.setSoTimeout(5000);
            BufferedInputStream in = new BufferedInputStream(socket.getInputStream());
            OutputStream out = socket.getOutputStream();
            StringBuilder request = new StringBuilder();
            for (int i = 0; i < 8192; ++i) {
                int c = in.read();
                if (c < 0) return;
                request.append((char)c);
                int n = request.length();
                if (n >= 4 && c == '\n' && request.substring(n - 4).equals("\r\n\r\n")) break;
            }
            int end = request.indexOf("\r\n");
            if (end < 0 || request.indexOf("\r\n\r\n") < 0) { header(out, "400 Bad Request", null, 0); return; }
            String[] line = request.substring(0, end).split(" ", 3);
            if (line.length != 3 || !line[1].startsWith(path)) {
                header(out, "404 Not Found", null, 0);
                return;
            }
            boolean get = line[0].equals("GET");
            boolean read = get || line[0].equals("HEAD");
            String key = line[1].substring(path.length());
            if (key.isEmpty() && read) { login(out, false, get); return; }
            if (key.isEmpty() && line[0].equals("POST")) {
                if (!validPin(request.toString(), in)) { login(out, true, true); return; }
                header(out, "200 OK", null, page.length);
                out.write(page);
                return;
            }
            if (!read || !key.startsWith(ticket)) { header(out, "404 Not Found", null, 0); return; }
            key = key.substring(ticket.length());
            if (csv != null && csvName.equals(key)) {
                header(out, "200 OK", csvName, csv.length);
                if (get) out.write(csv);
                return;
            }
            File f = logs.get(key);
            if (f == null || !f.isFile() || !f.getCanonicalFile().equals(f.getAbsoluteFile())) {
                header(out, "404 Not Found", null, 0);
                return;
            }
            try (FileInputStream source = new FileInputStream(f)) {
                header(out, "200 OK", key, source.getChannel().size());
                if (get) {
                    byte[] buf = new byte[32768];
                    int n;
                    while ((n = source.read(buf)) != -1) out.write(buf, 0, n);
                }
            }
        } catch (IOException ignored) {
            // A cancelled phone download must not delete or change the original.
        } finally {
            clients.remove(client);
        }
    }

    @Override public void close() {
        try { listener.close(); } catch (IOException ignored) {}
        for (Socket c : clients) try { c.close(); } catch (IOException ignored) {}
    }
}
