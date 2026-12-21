package com.hndl.ui.activity;
import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
public class BrowserActivity extends Activity {
    private WebView web;
    private EditText addr;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        LinearLayout bar = new LinearLayout(this);
        addr = new EditText(this);
        addr.setText("https://www.baidu.com");
        addr.setSingleLine(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        bar.addView(addr, lp);
        Button go = new Button(this); go.setText("打开");
        Button back = new Button(this); back.setText("返回");
        bar.addView(go); bar.addView(back);
        root.addView(bar);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        web.setWebViewClient(new WebViewClient());
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1f));
        setContentView(root);
        go.setOnClickListener(v -> {
            String u = addr.getText().toString().trim();
            if (!u.startsWith("http")) u = "https://" + u;
            web.loadUrl(u);
        });
        back.setOnClickListener(v -> finish());
        web.loadUrl("https://www.baidu.com");
    }
    @Override public boolean onKeyDown(int k, KeyEvent e) {
        if (k == KeyEvent.KEYCODE_BACK && web.canGoBack()) { web.goBack(); return true; }
        return super.onKeyDown(k, e);
    }
}
