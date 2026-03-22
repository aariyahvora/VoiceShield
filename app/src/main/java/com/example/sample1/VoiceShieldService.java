package com.example.sample1;

import android.Manifest;
import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.*;
import android.media.audiofx.AutomaticGainControl;
import android.media.audiofx.AcousticEchoCanceler;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class VoiceShieldService extends Service {

    private static final String TAG = "VoiceShieldService";
    private static final String CHANNEL_ID = "VoiceShieldChannel";

    private AudioRecord recorder;
    private AtomicBoolean isRecording = new AtomicBoolean(false);
    private WebSocketManager socketManager;
    private File tempDir;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {

        Log.d(TAG, "🔥 SERVICE STARTED");

        if (isRecording.get()) return START_STICKY;

        enableSpeaker();
        connectWebSocket();
        setupStorage();
        startForegroundMode();

        new Handler().postDelayed(this::startRecording, 1500);

        return START_STICKY;
    }

    // 🔊 Speaker ON
    private void enableSpeaker() {
        AudioManager audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);

        if (audioManager != null) {
            audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);
            audioManager.setSpeakerphoneOn(true);

            int max = audioManager.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL);
            audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, max, 0);

            Log.d(TAG, "🔊 Speaker ON");
        }
    }

    private void connectWebSocket() {
        socketManager = new WebSocketManager();
        socketManager.connect();
    }

    private void setupStorage() {
        tempDir = new File(getExternalFilesDir(null), "chunks");

        if (!tempDir.exists()) tempDir.mkdirs();

        Log.d(TAG, "📁 Saving to: " + tempDir.getAbsolutePath());
    }

    private void startForegroundMode() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "VoiceShield",
                    NotificationManager.IMPORTANCE_LOW
            );

            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }

        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("VoiceShield Active")
                .setContentText("Recording call audio")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .build();

        startForeground(1, notification);
    }

    private void startRecording() {

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {

            Log.e(TAG, "❌ Permission missing");
            stopSelf();
            return;
        }

        int sampleRate = 16000;

        int bufferSize = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
        );

        recorder = new AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize * 2
        );

        recorder.startRecording();
        isRecording.set(true);

        Log.d(TAG, "🎙️ RECORDING STARTED");

        // Audio enhancement
        if (AutomaticGainControl.isAvailable()) {
            AutomaticGainControl.create(recorder.getAudioSessionId()).setEnabled(true);
        }

        if (AcousticEchoCanceler.isAvailable()) {
            AcousticEchoCanceler.create(recorder.getAudioSessionId()).setEnabled(true);
        }

        new Thread(() -> recordLoop(bufferSize)).start();
    }

    private void recordLoop(int bufferSize) {

        byte[] buffer = new byte[bufferSize];
        ByteArrayOutputStream chunkBuffer = new ByteArrayOutputStream();

        while (isRecording.get()) {

            int read = recorder.read(buffer, 0, buffer.length);

            if (read > 0) {

                chunkBuffer.write(buffer, 0, read);

                if (chunkBuffer.size() >= 96000) {

                    byte[] chunk = chunkBuffer.toByteArray();

                    checkAudio(chunk);

                    if (socketManager != null && socketManager.isConnected()) {
                        socketManager.sendAudio(chunk);
                    }

                    saveChunk(chunk);

                    chunkBuffer.reset();
                }
            }
        }
    }

    private void checkAudio(byte[] chunk) {

        boolean silent = true;

        for (byte b : chunk) {
            if (b != 0) {
                silent = false;
                break;
            }
        }

        if (silent) {
            Log.e(TAG, "⚠️ ZERO AUDIO");
        } else {
            Log.d(TAG, "✅ REAL AUDIO");
        }
    }

    private void saveChunk(byte[] data) {

        try {
            File file = new File(tempDir,
                    "chunk_" + System.currentTimeMillis() + ".pcm");

            FileOutputStream fos = new FileOutputStream(file);
            fos.write(data);
            fos.close();

            Log.d(TAG, "💾 Saved: " + file.getAbsolutePath());

        } catch (Exception e) {
            Log.e(TAG, "Save error", e);
        }
    }

    @Override
    public void onDestroy() {

        isRecording.set(false);

        if (recorder != null) {
            recorder.stop();
            recorder.release();
        }

        if (socketManager != null) {
            socketManager.close();
        }

        Log.d(TAG, "🛑 SERVICE STOPPED");

        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}