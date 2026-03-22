package com.example.sample1;

import android.util.Log;

import okhttp3.*;
import okio.ByteString;

public class WebSocketManager {

    private static final String TAG = "VoiceShieldWS";

    // 🔥 USE YOUR NGROK URL HERE
    private static final String SERVER_URL =
            "wss://underhandedly-deposable-pattie.ngrok-free.dev/listen";

    private WebSocket webSocket;
    private boolean connected = false;

    public void connect() {

        OkHttpClient client = new OkHttpClient();

        Request request = new Request.Builder()
                .url(SERVER_URL)
                .build();

        webSocket = client.newWebSocket(request, new WebSocketListener() {

            @Override
            public void onOpen(WebSocket webSocket, Response response) {
                connected = true;
                Log.d(TAG, "✅ CONNECTED");
            }

            @Override
            public void onFailure(WebSocket webSocket, Throwable t, Response response) {

                connected = false;

                if (response != null) {
                    Log.e(TAG, "❌ Code: " + response.code());
                    Log.e(TAG, "❌ Message: " + response.message());
                }

                Log.e(TAG, "❌ ERROR FULL", t);
            }
            @Override
            public void onClosed(WebSocket webSocket, int code, String reason) {
                connected = false;
                Log.d(TAG, "Closed: " + reason);
            }
        });
    }

    public void sendAudio(byte[] chunk) {

        if (webSocket != null && connected) {

            webSocket.send(ByteString.of(chunk));

            Log.d(TAG, "📡 SENT: " + chunk.length + " bytes");

            StringBuilder preview = new StringBuilder();
            for (int i = 0; i < Math.min(10, chunk.length); i++) {
                preview.append(chunk[i]).append(" ");
            }

            Log.d(TAG, "🔍 Packet Preview: " + preview.toString());

        } else {
            Log.e(TAG, "❌ NOT CONNECTED");
        }
    }

    public boolean isConnected() {
        return connected;
    }

    public void close() {
        if (webSocket != null) webSocket.close(1000, "Closed");
        connected = false;
    }
}