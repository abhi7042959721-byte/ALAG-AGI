package com.alag.agi;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {
    private TextView chat;
    private ScrollView scroll;
    private EditText input;
    private SharedPreferences prefs;
    private TextToSpeech tts;
    private SpeechRecognizer sr;
    private ArrayList<JSONObject> hist = new ArrayList<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("ALAG", MODE_PRIVATE);
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
        }
        tts = new TextToSpeech(this, s -> {
            if (s == TextToSpeech.SUCCESS) {
                tts.setLanguage(new Locale("hi", "IN"));
                tts.setSpeechRate(1.35f);
            }
        });
        if (SpeechRecognizer.isRecognitionAvailable(this)) {
            sr = SpeechRecognizer.createSpeechRecognizer(this);
            sr.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle p) { add("[Sun raha hoon...]"); }
                @Override public void onResults(Bundle r) {
                    ArrayList<String> m = r.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (m != null && !m.isEmpty()) {
                        add("ALAG Sir: " + m.get(0));
                        runQuery(m.get(0));
                    }
                }
                @Override public void onError(int e) { add("[Mic Error: " + e + "]"); }
                @Override public void onBeginningOfSpeech() {}
                @Override public void onRmsChanged(float v) {}
                @Override public void onBufferReceived(byte[] b) {}
                @Override public void onEndOfSpeech() {}
                @Override public void onPartialResults(Bundle p) {}
                @Override public void onEvent(int t, Bundle p) {}
            });
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0D1117"));
        root.setPadding(24, 24, 24, 24);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("ALAG AGI ULTRA");
        title.setTextColor(Color.parseColor("#58A6FF"));
        title.setTextSize(20);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button clr = new Button(this);
        clr.setText("Clear");
        clr.setOnClickListener(v -> {
            hist.clear();
            chat.setText("");
            speak("Saaf kar diya ALAG sir.");
        });

        Button keyBtn = new Button(this);
        keyBtn.setText("API Key");
        keyBtn.setOnClickListener(v -> keyDialog());

        top.addView(title);
        top.addView(clr);
        top.addView(keyBtn);
        root.addView(top);

        scroll = new ScrollView(this);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        sp.setMargins(0, 16, 0, 16);
        scroll.setLayoutParams(sp);

        chat = new TextView(this);
        chat.setTextColor(Color.WHITE);
        chat.setTextSize(15);
        chat.setTextIsSelectable(true);
        scroll.addView(chat);
        root.addView(scroll);

        LinearLayout bot = new LinearLayout(this);
        Button mic = new Button(this);
        mic.setText("Mic");
        mic.setOnClickListener(v -> {
            if (sr != null) {
                Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN");
                sr.startListening(i);
            }
        });

        input = new EditText(this);
        input.setHint("ALAG sir, likhein...");
        input.setHintTextColor(Color.GRAY);
        input.setTextColor(Color.WHITE);
        input.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button send = new Button(this);
        send.setText("Send");
        send.setOnClickListener(v -> {
            String q = input.getText().toString().trim();
            if (!q.isEmpty()) {
                input.setText("");
                add("ALAG Sir: " + q);
                runQuery(q);
            }
        });

        bot.addView(mic);
        bot.addView(input);
        bot.addView(send);
        root.addView(bot);

        setContentView(root);
        speak("Namaste ALAG sir, Ultra AI taiyar hai.");
    }

    private void keyDialog() {
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("Gemini API Key");
        EditText ed = new EditText(this);
        ed.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        ed.setText(prefs.getString("KEY", ""));
        b.setView(ed);
        b.setPositiveButton("Save", (d, w) -> {
            prefs.edit().putString("KEY", ed.getText().toString().trim()).apply();
            speak("API Key save ho gayi ALAG sir.");
        });
        b.setNegativeButton("Cancel", (d, w) -> d.cancel());
        b.show();
    }

    private void runQuery(String q) {
        if (q.toLowerCase().startsWith("yaad rakho") || q.toLowerCase().startsWith("remember")) {
            String n = q.replaceFirst("(?i)^(yaad rakho|remember)\\s*:?\\s*", "");
            prefs.edit().putString("MEM", prefs.getString("MEM", "- User is ALAG sir.\n") + "- " + n + "\n").apply();
            speak("Yaad rakh liya ALAG sir: " + n);
            return;
        }
        String k = prefs.getString("KEY", "");
        if (k.isEmpty()) {
            speak("ALAG sir, pehle upar API Key button dabakar key save karein.");
            return;
        }
        new Thread(() -> ask(q, k)).start();
    }

    private void ask(String q, String k) {
        try {
            String sys = "Your name is ALAG. Address user as ALAG sir. Be ultra-fast, direct, and concise. Expert in UPSC, SSC GD, UP Police, UP SI, Mool Vidhi/BNS, all 15 Engineering skills, and all languages. Understand typos automatically. Memory:\n" + prefs.getString("MEM", "- User is ALAG sir.\n");
            String host = "https://" + "generativelanguage." + "googleapis.com";
            String path = "/v1beta/models/" + "gemini-2.5-flash:generateContent?key=" + k;
            HttpURLConnection c = (HttpURLConnection) new URL(host + path).openConnection();
            c.setRequestMethod("POST");
            c.setRequestProperty("Content-Type", "application/json");
            c.setConnectTimeout(8000);
            c.setDoOutput(true);

            hist.add(new JSONObject().put("role", "user").put("parts", new JSONArray().put(new JSONObject().put("text", q))));
            if (hist.size() > 6) hist.remove(0);

            JSONArray arr = new JSONArray();
            for (JSONObject item : hist) arr.put(item);

            JSONObject pay = new JSONObject()
                .put("system_instruction", new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text", sys))))
                .put("contents", arr)
                .put("generationConfig", new JSONObject().put("thinkingConfig", new JSONObject().put("thinkingBudget", 0)));

            try (OutputStream os = c.getOutputStream()) {
                os.write(pay.toString().getBytes("UTF-8"));
            }
            if (c.getResponseCode() == 200) {
                BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String l;
                while ((l = r.readLine()) != null) sb.append(l);
                String rep = new JSONObject(sb.toString()).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text");
                hist.add(new JSONObject().put("role", "model").put("parts", new JSONArray().put(new JSONObject().put("text", rep))));
                speak(rep);
            } else {
                speak("Error " + c.getResponseCode() + ": API Key check karein.");
            }
        } catch (Exception e) {
            speak("Error: " + e.getMessage());
        }
    }

    private void add(String t) {
        runOnUiThread(() -> {
            chat.append(t + "\n-------------------\n");
            scroll.post(() -> scroll.fullScroll(ScrollView.FOCUS_DOWN));
        });
    }

    private void speak(String t) {
        String clean = t.replace("**", "");
        add("ALAG:\n" + clean);
        if (tts != null) {
            String s = clean.replace("`", "").replace("#", "").replace("*", "").replace("\n", " ");
            if (t.contains("```") || s.length() > 280) {
                s = s.substring(0, Math.min(200, s.length())) + "... Poora jawab screen par likh diya hai ALAG sir.";
            }
            tts.speak(s, TextToSpeech.QUEUE_FLUSH, null, null);
        }
    }
}
