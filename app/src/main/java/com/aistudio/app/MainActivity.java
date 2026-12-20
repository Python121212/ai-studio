package com.aistudio.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.text.InputType;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public class MainActivity extends Activity {
    private static final int BG = Color.rgb(247, 248, 252);
    private static final int INK = Color.rgb(32, 35, 57);
    private static final int MUTED = Color.rgb(129, 134, 155);
    private static final int PURPLE = Color.rgb(98, 88, 232);
    private static final String DEFAULT_MODEL = "gpt-4o-mini";
    private static final String KEY_ALIAS = "ai_studio_api_key";
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private JSONArray messages = new JSONArray();
    private LinearLayout content;
    private ScrollView scroll;
    private EditText input;
    private TextView send, newChat, settings, status;
    private boolean busy = false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("ai_studio", MODE_PRIVATE);
        try { messages = new JSONArray(prefs.getString("messages", "[]")); }
        catch (Exception ignored) { messages = new JSONArray(); }
        buildScreen();
        render();
    }

    private int dp(float value) { return (int) (value * getResources().getDisplayMetrics().density + .5f); }
    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private GradientDrawable outlined(int color, int radius, int border) {
        GradientDrawable d = shape(color, radius); d.setStroke(dp(1), border); return d;
    }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setIncludeFontPadding(true); return t;
    }
    private LinearLayout vertical() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout horizontal() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private void pad(View v, int l, int t, int r, int b) { v.setPadding(dp(l), dp(t), dp(r), dp(b)); }
    private LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w < 0 ? w : dp(w), h < 0 ? h : dp(h)); }

    private void buildScreen() {
        LinearLayout root = vertical(); root.setBackgroundColor(BG); setContentView(root);
        LinearLayout header = horizontal(); pad(header, 20, 12, 20, 12);
        TextView logo = text("✳", 25, Color.WHITE, true); logo.setGravity(Gravity.CENTER); logo.setBackground(shape(PURPLE, 14));
        header.addView(logo, lp(44, 44));
        LinearLayout title = vertical(); pad(title, 11, 0, 0, 0);
        title.addView(text("AI Studio", 18, INK, true));
        TextView subtitle = text("YOUR EVERYDAY ASSISTANT", 9, MUTED, true); subtitle.setLetterSpacing(.08f); title.addView(subtitle);
        header.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        settings = text("⚙", 23, INK, false); settings.setGravity(Gravity.CENTER); settings.setContentDescription("設定");
        settings.setBackground(outlined(Color.WHITE, 14, 0xFFE9EAF1)); header.addView(settings, lp(42, 42)); settings.setOnClickListener(v -> showSettings());
        root.addView(header);
        View line = new View(this); line.setBackgroundColor(0xFFEBECF2); root.addView(line, lp(-1, 1));

        LinearLayout section = horizontal(); pad(section, 22, 18, 22, 6);
        TextView sectionTitle = text("✦   チャット", 13, INK, true); section.addView(sectionTitle, new LinearLayout.LayoutParams(0, -2, 1));
        newChat = text("＋ 新しい会話", 12, PURPLE, true); pad(newChat, 11, 8, 11, 8); newChat.setBackground(shape(0xFFEEECFF, 12));
        section.addView(newChat); newChat.setOnClickListener(v -> confirmClear()); root.addView(section);

        scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setClipToPadding(false);
        content = vertical(); pad(content, 20, 6, 20, 16); scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bottom = vertical(); pad(bottom, 16, 6, 16, 9); bottom.setBackgroundColor(BG);
        status = text("", 12, MUTED, false); pad(status, 7, 0, 7, 5); status.setVisibility(View.GONE); bottom.addView(status);
        LinearLayout composer = horizontal(); pad(composer, 14, 7, 7, 7); composer.setBackground(outlined(Color.WHITE, 22, 0xFFE7E8F0));
        input = new EditText(this); input.setTextSize(15); input.setTextColor(INK); input.setHintTextColor(0xFFA8ACBD); input.setHint("メッセージを入力...");
        input.setBackgroundColor(Color.TRANSPARENT); input.setSingleLine(false); input.setMaxLines(4);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setPadding(0, dp(7), dp(8), dp(7)); composer.addView(input, new LinearLayout.LayoutParams(0, -2, 1));
        send = text("↑", 25, Color.WHITE, true); send.setGravity(Gravity.CENTER); send.setContentDescription("送信"); send.setBackground(shape(PURPLE, 15));
        composer.addView(send, lp(44, 44)); send.setOnClickListener(v -> sendMessage()); bottom.addView(composer);
        TextView disclaimer = text("AIの回答は不正確な場合があります。大切な情報は確認しましょう。", 10, MUTED, false);
        disclaimer.setGravity(Gravity.CENTER); pad(disclaimer, 0, 8, 0, 0); bottom.addView(disclaimer); root.addView(bottom);
    }

    private void render() {
        content.removeAllViews();
        if (messages.length() == 0) { showWelcome(); return; }
        for (int i = 0; i < messages.length(); i++) {
            JSONObject m = messages.optJSONObject(i); if (m == null) continue;
            boolean user = "user".equals(m.optString("role"));
            LinearLayout row = horizontal(); row.setGravity(user ? Gravity.RIGHT | Gravity.TOP : Gravity.LEFT | Gravity.TOP);
            LinearLayout.LayoutParams rowParams = lp(-1, -2); rowParams.bottomMargin = dp(16);
            if (!user) {
                TextView avatar = text("✳", 18, Color.WHITE, true); avatar.setGravity(Gravity.CENTER); avatar.setBackground(shape(PURPLE, 11));
                LinearLayout.LayoutParams av = lp(34, 34); av.rightMargin = dp(9); row.addView(avatar, av);
            }
            LinearLayout bubbleWrap = vertical();
            TextView label = text(user ? "あなた" : "AI STUDIO", 10, MUTED, true); pad(label, 3, 0, 3, 5); bubbleWrap.addView(label);
            TextView bubble = text(m.optString("content"), 15, user ? Color.WHITE : INK, false);
            bubble.setMaxWidth(getResources().getDisplayMetrics().widthPixels - dp(130));
            bubble.setTextIsSelectable(true); bubble.setLineSpacing(dp(3), 1f); pad(bubble, 15, 12, 15, 12);
            bubble.setBackground(user ? shape(PURPLE, 18) : outlined(Color.WHITE, 18, 0xFFEDEEF4)); bubbleWrap.addView(bubble);
            row.addView(bubbleWrap); content.addView(row, rowParams);
        }
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    private void showWelcome() {
        LinearLayout spacer = vertical(); content.addView(spacer, new LinearLayout.LayoutParams(1, 0, .7f));
        TextView badge = text("✦  AI-POWERED ASSISTANT", 10, PURPLE, true); badge.setLetterSpacing(.06f); pad(badge, 11, 7, 11, 7); badge.setBackground(shape(0xFFEEECFF, 20));
        LinearLayout.LayoutParams badgeLp = lp(-2, -2); badgeLp.bottomMargin = dp(18); content.addView(badge, badgeLp);
        TextView hello = text("こんにちは、\n今日は何をしますか？", 27, INK, true); hello.setLineSpacing(dp(2), 1f); content.addView(hello);
        TextView intro = text("アイデア出しから日々のちょっとした疑問まで。\nあなたの「考える」をお手伝いします。", 13, MUTED, false); intro.setLineSpacing(dp(4), 1f); pad(intro, 0, 12, 0, 24); content.addView(intro);
        TextView promptTitle = text("こんなことを聞いてみる", 12, INK, true); pad(promptTitle, 0, 0, 0, 10); content.addView(promptTitle);
        suggestion("✎", "文章を整える", "丁寧で分かりやすい文章にしたい");
        suggestion("✧", "アイデアを考える", "新しいアイデアを一緒に考えて");
        suggestion("☼", "わかりやすく教えて", "難しいことをやさしく説明して");
        LinearLayout spacer2 = vertical(); content.addView(spacer2, new LinearLayout.LayoutParams(1, 0, 1));
    }
    private void suggestion(String icon, String title, String prompt) {
        LinearLayout row = horizontal(); pad(row, 14, 12, 14, 12); row.setBackground(outlined(Color.WHITE, 16, 0xFFECEEF4));
        TextView symbol = text(icon, 20, PURPLE, false); symbol.setGravity(Gravity.CENTER); symbol.setBackground(shape(0xFFF1F0FF, 11)); row.addView(symbol, lp(38, 38));
        LinearLayout words = vertical(); pad(words, 12, 0, 0, 0); words.addView(text(title, 14, INK, true)); words.addView(text(prompt, 11, MUTED, false));
        row.addView(words, new LinearLayout.LayoutParams(0, -2, 1)); row.addView(text("↗", 17, MUTED, false));
        LinearLayout.LayoutParams p = lp(-1, -2); p.bottomMargin = dp(8); content.addView(row, p);
        row.setOnClickListener(v -> { input.setText(prompt); input.setSelection(input.length()); input.requestFocus(); ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(input, InputMethodManager.SHOW_IMPLICIT); });
    }

    private void confirmClear() {
        if (busy) return;
        if (messages.length() == 0) { input.setText(""); return; }
        new AlertDialog.Builder(this).setTitle("新しい会話を始めますか？").setMessage("現在の会話履歴はこの端末から削除されます。")
            .setNegativeButton("キャンセル", null).setPositiveButton("削除して始める", (d, w) -> { messages = new JSONArray(); saveMessages(); render(); }).show();
    }
    private void saveMessages() { prefs.edit().putString("messages", messages.toString()).apply(); }
    private void setBusy(boolean value) {
        busy = value; send.setEnabled(!value); send.setAlpha(value ? .45f : 1f); newChat.setEnabled(!value); settings.setEnabled(!value);
        status.setText(value ? "✦  AIが考えています..." : ""); status.setVisibility(value ? View.VISIBLE : View.GONE);
    }
    private void sendMessage() {
        if (busy) return;
        String prompt = input.getText().toString().trim(); if (prompt.isEmpty()) return;
        String key;
        try { key = loadKey(); } catch (Exception e) { toast("APIキーを読み込めません。設定し直してください。"); return; }
        if (key.isEmpty()) { toast("最初に設定からAPIキーを登録してください。"); showSettings(); return; }
        if (prompt.length() > 12000) { toast("メッセージは12,000文字以内で入力してください。"); return; }
        try { messages.put(new JSONObject().put("role", "user").put("content", prompt)); } catch (Exception ignored) { return; }
        input.setText(""); saveMessages(); render(); setBusy(true);
        String model = prefs.getString("model", DEFAULT_MODEL);
        String snapshot = messages.toString();
        executor.execute(() -> {
            String answer = null, error = null;
            try { answer = request(key, model, snapshot); }
            catch (Exception e) { error = e.getMessage() == null ? "通信に失敗しました。" : e.getMessage(); }
            final String response = answer, failure = error;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                setBusy(false);
                if (failure != null) { status.setVisibility(View.VISIBLE); status.setText(failure + " 入力内容を確認して再送してください。");
                    // A failed turn is removed so the next request does not silently include it.
                    if (messages.length() > 0) messages.remove(messages.length() - 1);
                    saveMessages(); render(); input.setText(prompt); input.setSelection(input.length()); return; }
                try { messages.put(new JSONObject().put("role", "assistant").put("content", response)); saveMessages(); render(); }
                catch (Exception ignored) { toast("回答を保存できませんでした。"); }
            });
        });
    }
    private String request(String key, String model, String snapshot) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL("https://api.openai.com/v1/chat/completions").openConnection();
        c.setRequestMethod("POST"); c.setConnectTimeout(20000); c.setReadTimeout(90000); c.setDoOutput(true);
        c.setRequestProperty("Authorization", "Bearer " + key); c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        try {
            JSONArray all = new JSONArray(snapshot); JSONArray recent = new JSONArray();
            // Keep recent turns bounded to avoid unbounded request size.
            int start = Math.max(0, all.length() - 21); if (start > 0 && start % 2 != 0) start++;
            for (int i = start; i < all.length(); i++) recent.put(all.get(i));
            byte[] data = new JSONObject().put("model", model).put("messages", recent).toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream out = c.getOutputStream()) { out.write(data); }
            int code = c.getResponseCode();
            if (code == 401 || code == 403) throw new Exception("認証できませんでした。APIキーを確認してください。");
            if (code == 429) throw new Exception("利用上限またはリクエスト制限に達しました。");
            if (code < 200 || code >= 300) throw new Exception("APIエラー（" + code + "）。モデル名や利用状況を確認してください。");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) { byte[] buffer = new byte[4096]; int n; while ((n = in.read(buffer)) != -1) { bytes.write(buffer, 0, n); if (bytes.size() > 2_000_000) throw new Exception("回答が大きすぎます。"); } }
            String result = new JSONObject(bytes.toString("UTF-8")).getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content", "").trim();
            if (result.isEmpty()) throw new Exception("回答を取得できませんでした。"); return result;
        } catch (java.io.IOException e) { throw new Exception("接続できませんでした。ネットワークを確認してください。"); }
        finally { c.disconnect(); }
    }

    private void showSettings() {
        if (busy) return;
        LinearLayout form = vertical(); pad(form, 24, 4, 24, 4);
        TextView description = text("OpenAI APIに接続します。APIの利用には別途料金がかかる場合があります。", 13, MUTED, false); description.setLineSpacing(dp(3), 1); form.addView(description);
        TextView keyLabel = text("APIキー", 13, INK, true); pad(keyLabel, 0, 20, 0, 4); form.addView(keyLabel);
        EditText keyField = new EditText(this); keyField.setSingleLine(true); keyField.setTextSize(14); keyField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD); keyField.setHint("sk-...（変更する場合のみ入力）");
        form.addView(keyField, lp(-1, -2));
        TextView keyInfo = text("キーは端末内で保護して保存されます。", 11, MUTED, false); form.addView(keyInfo);
        TextView modelLabel = text("モデル", 13, INK, true); pad(modelLabel, 0, 18, 0, 4); form.addView(modelLabel);
        EditText modelField = new EditText(this); modelField.setSingleLine(true); modelField.setTextSize(14); modelField.setText(prefs.getString("model", DEFAULT_MODEL)); form.addView(modelField);
        TextView note = text("会話は回答を生成するためOpenAIに送信されます。", 11, MUTED, false); pad(note, 0, 16, 0, 0); form.addView(note);
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("接続設定").setView(form).setNegativeButton("キャンセル", null)
            .setNeutralButton("キーを削除", null).setPositiveButton("保存", null).create();
        dialog.setOnShowListener(v -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
                String k = keyField.getText().toString().trim(), model = modelField.getText().toString().trim();
                if (model.isEmpty() || model.length() > 100 || !model.matches("[A-Za-z0-9._:-]+")) { modelField.setError("有効なモデル名を入力してください"); return; }
                if (!k.isEmpty() && (k.length() > 500 || k.contains("\n") || k.contains("\r"))) { keyField.setError("有効なAPIキーを入力してください"); return; }
                try { if (!k.isEmpty()) saveKey(k); prefs.edit().putString("model", model).apply(); dialog.dismiss(); toast("設定を保存しました"); }
                catch (Exception e) { toast("キーを保存できませんでした。端末の設定を確認してください。"); }
            });
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(x -> { prefs.edit().remove("key").remove("iv").apply(); dialog.dismiss(); toast("APIキーを削除しました"); });
        }); dialog.show();
    }
    private SecretKey secretKey() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore"); store.load(null);
        if (!store.containsAlias(KEY_ALIAS)) {
            KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build()); generator.generateKey();
        }
        return (SecretKey) store.getKey(KEY_ALIAS, null);
    }
    private void saveKey(String key) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE, secretKey());
        String encrypted = Base64.encodeToString(cipher.doFinal(key.getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP);
        prefs.edit().putString("key", encrypted).putString("iv", Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP)).apply();
    }
    private String loadKey() throws Exception {
        String encrypted = prefs.getString("key", ""), iv = prefs.getString("iv", ""); if (encrypted.isEmpty() || iv.isEmpty()) return "";
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.DECRYPT_MODE, secretKey(), new GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)));
        return new String(cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP)), StandardCharsets.UTF_8);
    }
    private void toast(String message) { Toast.makeText(this, message, Toast.LENGTH_LONG).show(); }
    @Override protected void onDestroy() { super.onDestroy(); executor.shutdown(); }
}
