package com.sehatscan360.app.ui.scan;

import android.os.Bundle;
import android.widget.GridLayout;

import androidx.appcompat.app.AppCompatActivity;

import com.sehatscan360.app.R;

/** Scan Hub: choose which scan to take. */
public class ScanHubActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scan_hub);
        findViewById(R.id.btnBackHub).setOnClickListener(v -> finish());
        ScanTiles.fill(findViewById(R.id.tileGrid), this);
    }
}
