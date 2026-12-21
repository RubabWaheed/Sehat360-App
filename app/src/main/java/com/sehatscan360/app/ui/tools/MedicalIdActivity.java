package com.sehatscan360.app.ui.tools;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.sehatscan360.app.R;
import com.sehatscan360.app.ui.common.Actions;
import com.sehatscan360.app.util.Prefs;

/** Emergency facts kept on this phone only: blood group, allergies, conditions, medicines, a contact. */
public class MedicalIdActivity extends AppCompatActivity {
    private static final String[] KEYS = {"med_blood", "med_age", "med_allergies", "med_conditions",
            "med_medicines", "med_cname", "med_cphone"};
    private EditText[] fields;
    private Button btnCallContact;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_medical_id);
        fields = new EditText[]{
                findViewById(R.id.etBlood), findViewById(R.id.etAge), findViewById(R.id.etAllergies),
                findViewById(R.id.etConditions), findViewById(R.id.etMedicines), findViewById(R.id.etCName),
                findViewById(R.id.etCPhone)};
        for (int i = 0; i < fields.length; i++) fields[i].setText(Prefs.str(this, KEYS[i]));
        btnCallContact = findViewById(R.id.btnCallContact);
        Button b1122 = findViewById(R.id.btnCall1122);
        b1122.setText(getString(R.string.call_emergency_n, getString(R.string.emergency_number)));
        b1122.setOnClickListener(v -> Actions.dial(this, getString(R.string.emergency_number)));
        findViewById(R.id.btnBackMed).setOnClickListener(v -> finish());
        findViewById(R.id.btnMedSave).setOnClickListener(v -> {
            for (int i = 0; i < fields.length; i++) Prefs.put(this, KEYS[i], fields[i].getText().toString().trim());
            Toast.makeText(this, R.string.medid_saved, Toast.LENGTH_SHORT).show();
            updateContactButton();
        });
        btnCallContact.setOnClickListener(v -> Actions.dial(this, Prefs.str(this, "med_cphone")));
        updateContactButton();
    }

    private void updateContactButton() {
        String phone = Prefs.str(this, "med_cphone");
        String name = Prefs.str(this, "med_cname");
        boolean has = !phone.isEmpty();
        btnCallContact.setEnabled(has);
        btnCallContact.setText(has ? getString(R.string.medid_call_contact, name.isEmpty() ? phone : name)
                : getString(R.string.medid_no_contact));
    }
}
