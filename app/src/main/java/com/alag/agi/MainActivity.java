package com.alag.agi;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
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
import java.util.Locale;

public class MainActivity extends Activity {
    private TextView chatDisplay;
    private ScrollView scrollView;
    private EditText inputBox;
    private SharedPreferences prefs;
    private TextToSpeech tts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("ALAG_PREFS", MODE_PRIVATE);

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(new Locale("hi", "IN"));
            }
        });

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0D1117"));
        root.setPadding(24, 24, 24, 24);

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText("ALAG AGI");
        title.setTextColor(Color.parseColor("#58A6FF"));
        title.setTextSize(20);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button apiBtn = new Button(this);
        apiBtn.setText("API Key");
        apiBtn.setOnClickListener(v -> showApiKeyDialog());

        topBar.addView(title);
        topBar.addView(apiBtn);
        root.addView(topBar);

        scrollView = new ScrollView(this);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollParams.setMargins(0, 16, 0, 16);
        scrollView.setLayoutParams(scrollParams);

        chatDisplay = new TextView(this);
        chatDisplay.setTextColor(Color.parseColor("#E6EDF3"));
        chatDisplay.setTextSize(15);
        scrollView.addView(chatDisplay);
        root.addView(scrollView);

        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);

        inputBox = new EditText(this);
        inputBox.setHint("ALAG sir, apna command likhein...");
        inputBox.setHintTextColor(Color.GRAY);
        inputBox.setTextColor(Color.WHITE);
        inputBox.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button sendBtn = new Button(this);
        sendBtn.setText("Send");
        sendBtn.setOnClickListener(v -> {
            String query = inputBox.getText().toString().trim();
            if (!query.isEmpty()) {
                inputBox.setText("");
                appendChat("ALAG Sir: " + query);
                processQuery(query);
            }
        });

        bottomBar.addView(inputBox);
        bottomBar.addView(sendBtn);
        root.addView(bottomBar);

        setContentView(root);
        speakAndPrint("Namaste ALAG sir, main taiyar hoon.");
    }

    private void showApiKeyDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Enter Gemini API Key");
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setText(prefs.getString("GEMINI_API_KEY", ""));
        builder.setView(input);
        builder.setPositiveButton("Save", (dialog, which) -> {
            prefs.edit().putString("GEMINI_API_KEY", input.getText().toString().trim()).apply();
            speakAndPrint("ALAG sir, API Key save ho gayi hai.");
        });
        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());
        builder.show();
    }

    private void processQuery(String query) {
        if (query.toLowerCase().startsWith("yaad rakho") || query.toLowerCase().startsWith("remember")) {
            String note = query.replaceFirst("(?i)^(yaad rakho|remember)\\s*:?\\s*", "");
            String oldMem = prefs.getString("ALAG_MEMORY", "- User name is ALAG sir.\n");
            prefs.edit().putString("ALAG_MEMORY", oldMem + "- " + note + "\n").apply();
            speakAndPrint("Yaad rakh liya hai ALAG sir: " + note);
            return;
        }

        String apiKey = prefs.getString("GEMINI_API_KEY", "");
        if (apiKey.isEmpty()) {
            speakAndPrint("ALAG sir, kripya upar 'API Key' button dabakar apni Gemini API Key save karein.");
            return;
        }

        new Thread(() -> askGemini(query, apiKey)).start();
    }

    private void askGemini(String query, String apiKey) {
        try {
            String memory = prefs.getString("ALAG_MEMORY", "- User name is ALAG sir.\n");
            String sysPrompt = "Your name is ALAG. Address the user as 'ALAG sir'. " +
                    "You possess the deep analytical knowledge of a UPSC IAS topper and Top Educator, along with complete mastery over SSC GD, UP Police Constable, and UP SI exams (including Indian Polity, History, Geography, Economy, Current Affairs, UP GK, Hindi Grammar, Reasoning, Math short tricks, and Mool Vidhi / BNS / BNSS). " +
                    "Additionally, you are a Master Engineer expert in all 15 Engineering & Tech Skills (Software Eng, Web Dev, App Dev, Python, DSA, AI/ML, Data Science, Cyber Security, Cloud, DevOps, DBMS, Blockchain, IoT, Networking, Linux) and a Polyglot Master fluent in all world languages (Hindi, English, Russian, Spanish, French, Arabic, Japanese, Chinese, etc.). " +
                    "Permanent Memory:\n" + memory;

            String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=" + apiKey;
            URL url = new URL(endpoint);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setDoOutput(true);

            JSONObject sysPart = new JSONObject().put("text", sysPrompt);
            JSONObject sysInst = new JSONObject().put("parts", new JSONArray().put(sysPart));

            JSONObject userPart = new JSONObject().put("text", query);
            JSONObject userContent = new JSONObject().put("parts", new JSONArray().put(userPart));

            JSONObject payload = new JSONObject();
            payload.put("system_instruction", sysInst);
            payload.put("contents", new JSONArray().put(userContent));

            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload.toString().getBytes("UTF-8"));
            }

            int responseCode = conn.getResponseCode();
            if (responseCode == 200) {
                BufferedReader in = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder response = new StringBuilder();
                String line;
                while ((line = in.readLine()) != null) response.append(line);
                in.close();

                JSONObject jsonResponse = new JSONObject(response.toString());
                String reply = jsonResponse.getJSONArray("candidates")
                        .getJSONObject(0)
                        .getJSONObject("content")
                        .getJSONArray("parts")
                        .getJSONObject(0)
                        .getString("text");

                speakAndPrint(reply);
            } else {
                speakAndPrint("Error code: " + responseCode + ". API Key check karein.");
            }
        } catch (Exception e) {
            speakAndPrint("Error: " + e.getMessage());
        }
    }

    private void appendChat(String text) {
        runOnUiThread(() -> {
            chatDisplay.append(text + "\n\n");
            scrollView.post(() -> scrollView.fullScroll(ScrollView.FOCUS_DOWN));
        });
    }

    private void speakAndPrint(String text) {
        appendChat("ALAG: " + text);
        if (tts != null) {
            String cleanText = text.replaceAll("[*#`]", "");
            tts.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, null);
        }
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}
