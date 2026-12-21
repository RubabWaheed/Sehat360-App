package com.sehatscan360.app.ui.auth;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.sehatscan360.app.R;
import com.sehatscan360.app.util.Net;
import com.sehatscan360.app.util.Validators;

public class ForgotActivity extends AppCompatActivity {
    private TextInputLayout tilEmail;
    private TextInputEditText etEmail;
    private Button btnSend;
    private TextView tvDone;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot);
        tilEmail = findViewById(R.id.tilEmail);
        etEmail = findViewById(R.id.etEmail);
        btnSend = findViewById(R.id.btnSend);
        tvDone = findViewById(R.id.tvDone);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        btnSend.setOnClickListener(v -> send());
    }

    private void send() {
        tilEmail.setError(null);
        String email = etEmail.getText() == null ? "" : etEmail.getText().toString().trim().toLowerCase();
        if (Validators.email(email) != 0) {
            tilEmail.setError(getString(R.string.err_email));
            return;
        }
        if (!Net.isOnline(this)) {
            tilEmail.setError(getString(R.string.err_reset_offline));
            return;
        }
        btnSend.setEnabled(false);
        // The same neutral message is shown whether or not the email exists.
        FirebaseAuth.getInstance().sendPasswordResetEmail(email).addOnCompleteListener(t -> {
            tvDone.setVisibility(View.VISIBLE);
            btnSend.setEnabled(true);
        });
    }
}
