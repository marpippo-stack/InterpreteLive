package it.interpretlive;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Prototipo iniziale: avvio manuale della direzione per testare ASR, traduzione ML Kit e TTS.
 * Non implementa ancora ascolto simultaneo automatico né rilevamento affidabile del parlante.
 */
public class MainActivity extends Activity {
    private TextView status, sourceText, translatedText;
    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private Translator itToAr, arToIt;
    private boolean readyItAr = false, readyArIt = false;
    private boolean listeningItalian = true;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 10);
        if (SpeechRecognizer.isRecognitionAvailable(this)) recognizer = SpeechRecognizer.createSpeechRecognizer(this);
        tts = new TextToSpeech(this, result -> {
            if (result == TextToSpeech.SUCCESS) { tts.setSpeechRate(0.85f); }
        });
        prepareTranslators();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(28, 36, 28, 28);
        scroll.addView(root);
        TextView title = new TextView(this); title.setText("INTERPRETE LIVE"); title.setTextSize(26); title.setGravity(Gravity.CENTER); root.addView(title);
        status = new TextView(this); status.setText("Preparazione dei modelli linguistici…"); status.setTextSize(14); status.setPadding(0, 18, 0, 18); root.addView(status);
        Button it = new Button(this); it.setText("🎙  PARLO IO – ITALIANO → DERJA/ARABO"); root.addView(it);
        it.setOnClickListener(v -> { listeningItalian = true; startListening("it-IT"); });
        Button ar = new Button(this); ar.setText("🎙  INTERLOCUTORE – ARABO → ITALIANO"); root.addView(ar);
        ar.setOnClickListener(v -> { listeningItalian = false; startListening("ar-TN"); });
        TextView a = new TextView(this); a.setText("TESTO RICONOSCIUTO"); a.setTextSize(12); a.setPadding(0, 22, 0, 4); root.addView(a);
        sourceText = new TextView(this); sourceText.setText("In attesa…"); sourceText.setTextSize(19); root.addView(sourceText);
        TextView b = new TextView(this); b.setText("TRADUZIONE"); b.setTextSize(12); b.setPadding(0, 22, 0, 4); root.addView(b);
        translatedText = new TextView(this); translatedText.setText("La traduzione apparirà qui."); translatedText.setTextSize(21); root.addView(translatedText);
        Button stop = new Button(this); stop.setText("INTERROMPI ASCOLTO"); root.addView(stop); stop.setOnClickListener(v -> { if (recognizer != null) recognizer.cancel(); status.setText("In pausa"); });
        setContentView(scroll);
    }

    private void prepareTranslators() {
        TranslatorOptions one = new TranslatorOptions.Builder().setSourceLanguage(TranslateLanguage.ITALIAN).setTargetLanguage(TranslateLanguage.ARABIC).build();
        TranslatorOptions two = new TranslatorOptions.Builder().setSourceLanguage(TranslateLanguage.ARABIC).setTargetLanguage(TranslateLanguage.ITALIAN).build();
        itToAr = Translation.getClient(one); arToIt = Translation.getClient(two);
        itToAr.downloadModelIfNeeded().addOnSuccessListener(v -> { readyItAr = true; updateReady(); }).addOnFailureListener(e -> status.setText("Download modello IT→AR non riuscito: " + e.getLocalizedMessage()));
        arToIt.downloadModelIfNeeded().addOnSuccessListener(v -> { readyArIt = true; updateReady(); }).addOnFailureListener(e -> status.setText("Download modello AR→IT non riuscito: " + e.getLocalizedMessage()));
    }
    private void updateReady() { if (readyItAr && readyArIt) status.setText("Modelli pronti. Scegli chi sta parlando."); }

    private void startListening(String languageTag) {
        if (recognizer == null) { status.setText("Riconoscimento vocale non disponibile sul dispositivo."); return; }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 10); return; }
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag);
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
        recognizer.setRecognitionListener(new RecognitionListener() {
            public void onReadyForSpeech(Bundle p) { status.setText("Ascolto…"); }
            public void onBeginningOfSpeech() { status.setText("Voce rilevata…"); }
            public void onRmsChanged(float r) {} public void onBufferReceived(byte[] b) {}
            public void onEndOfSpeech() { status.setText("Elaborazione…"); }
            public void onError(int e) { status.setText("Ascolto terminato (codice " + e + "). Premi di nuovo la direzione."); }
            public void onResults(Bundle results) { ArrayList<String> list = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION); if (list != null && !list.isEmpty()) translate(list.get(0)); }
            public void onPartialResults(Bundle p) {} public void onEvent(int e, Bundle p) {}
        });
        recognizer.startListening(intent);
    }

    private void translate(String text) {
        sourceText.setText(text);
        Translator translator = listeningItalian ? itToAr : arToIt;
        boolean ready = listeningItalian ? readyItAr : readyArIt;
        if (!ready) { status.setText("Modello di traduzione ancora in preparazione."); return; }
        translator.translate(text).addOnSuccessListener(result -> {
            translatedText.setText(result); status.setText("Traduzione completata");
            if (tts != null) { tts.setLanguage(listeningItalian ? new Locale("ar") : Locale.ITALIAN); tts.speak(result, TextToSpeech.QUEUE_FLUSH, null, "translation"); }
        }).addOnFailureListener(e -> status.setText("Traduzione non riuscita: " + e.getLocalizedMessage()));
    }

    @Override protected void onDestroy() {
        if (recognizer != null) { recognizer.destroy(); recognizer = null; }
        if (tts != null) { tts.stop(); tts.shutdown(); }
        if (itToAr != null) itToAr.close(); if (arToIt != null) arToIt.close();
        super.onDestroy();
    }
}
