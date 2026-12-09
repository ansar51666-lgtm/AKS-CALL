package com.aks.call;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.telephony.PhoneStateListener;
import android.telephony.TelephonyManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final int PERM_REQUEST_CODE = 101;

    private EditText etNumbers, etDelaySec;
    private Button btnStart, btnStop;
    private TextView tvStatus;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<String> queue = new ArrayList<>();
    private int currentIndex = 0;
    private boolean isCampaignRunning = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        etNumbers = findViewById(R.id.etNumbers);
        etDelaySec = findViewById(R.id.etDelaySec);
        btnStart = findViewById(R.id.btnStart);
        btnStop = findViewById(R.id.btnStop);
        tvStatus = findViewById(R.id.tvStatus);

        checkAndRequestPermissions();
        listenCallState();

        btnStart.setOnClickListener(v -> startCampaign());
        btnStop.setOnClickListener(v -> stopCampaign("Campaign stopped by user."));
    }

    private void checkAndRequestPermissions() {
        String[] perms = {
                Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.RECORD_AUDIO
        };
        List<String> needed = new ArrayList<>();
        for (String p : perms) {
            if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) {
                needed.add(p);
            }
        }
        if (!needed.isEmpty()) {
            ActivityCompat.requestPermissions(this, needed.toArray(new String[0]), PERM_REQUEST_CODE);
        }
    }

    private void listenCallState() {
        TelephonyManager tm = (TelephonyManager) getSystemService(TELEPHONY_SERVICE);
        if (tm == null) return;
        tm.listen(new PhoneStateListener() {
            @Override
            public void onCallStateChanged(int state, String phoneNumber) {
                if (state == TelephonyManager.CALL_STATE_OFFHOOK) {
                    tvStatus.setText("Status: Call connected / active");
                } else if (state == TelephonyManager.CALL_STATE_IDLE && isCampaignRunning && currentIndex > 0) {
                    int delaySec = getDelaySeconds();
                    tvStatus.setText("Status: Call ended. Next call in " + delaySec + "s...");
                    handler.removeCallbacksAndMessages(null);
                    handler.postDelayed(() -> dialNextNumber(), delaySec * 1000L);
                }
            }
        }, PhoneStateListener.LISTEN_CALL_STATE);
    }

    private int getDelaySeconds() {
        String raw = etDelaySec.getText().toString().trim();
        if (raw.isEmpty()) return 5;
        try {
            int val = Integer.parseInt(raw);
            return Math.max(1, val);
        } catch (NumberFormatException e) {
            return 5;
        }
    }

    private void startCampaign() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE)
                != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "CALL_PHONE permission required", Toast.LENGTH_SHORT).show();
            checkAndRequestPermissions();
            return;
        }

        queue.clear();
        String raw = etNumbers.getText().toString();
        String[] parts = raw.split("[,\\n]+");
        for (String item : parts) {
            String clean = item.trim();
            if (!clean.isEmpty()) {
                queue.add(clean);
            }
        }

        if (queue.isEmpty()) {
            Toast.makeText(this, "Please enter at least one phone number", Toast.LENGTH_SHORT).show();
            return;
        }

        currentIndex = 0;
        isCampaignRunning = true;
        btnStart.setEnabled(false);
        btnStop.setEnabled(true);
        dialNextNumber();
    }

    private void dialNextNumber() {
        if (!isCampaignRunning) return;
        if (currentIndex >= queue.size()) {
            stopCampaign("All calls completed (" + queue.size() + ").");
            return;
        }

        String number = queue.get(currentIndex);
        currentIndex++;
        tvStatus.setText("Status: Dialing (" + currentIndex + "/" + queue.size() + ") -> " + number);

        Intent callIntent = new Intent(Intent.ACTION_CALL);
        callIntent.setData(Uri.parse("tel:" + Uri.encode(number)));
        callIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(callIntent);
        } catch (SecurityException e) {
            stopCampaign("Permission denied while dialing.");
        }
    }

    private void stopCampaign(String message) {
        isCampaignRunning = false;
        handler.removeCallbacksAndMessages(null);
        btnStart.setEnabled(true);
        btnStop.setEnabled(false);
        tvStatus.setText("Status: " + message);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERM_REQUEST_CODE) {
            Toast.makeText(this, "Permissions updated", Toast.LENGTH_SHORT).show();
        }
    }
}
