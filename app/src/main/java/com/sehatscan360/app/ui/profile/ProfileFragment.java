package com.sehatscan360.app.ui.profile;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.sehatscan360.app.R;
import com.sehatscan360.app.data.local.AppDatabase;
import com.sehatscan360.app.data.remote.AccountCleaner;
import com.sehatscan360.app.sync.SyncWorker;
import com.sehatscan360.app.ui.auth.LoginActivity;
import com.sehatscan360.app.util.AuthErrors;
import com.sehatscan360.app.util.Net;
import com.sehatscan360.app.util.Prefs;
import com.sehatscan360.app.util.Session;
import com.sehatscan360.app.util.Validators;

import java.text.DateFormat;
import java.util.Date;

/** Profile: edit name, theme, change password, sync now, delete account, log out. */
public class ProfileFragment extends Fragment {
    private TextView tvName, tvUser, tvEmail, tvSince, tvCount, tvInitial;
    private com.google.android.material.materialswitch.MaterialSwitch swReminder;

    private final androidx.activity.result.ActivityResultLauncher<String> notifPermission =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (granted) {
                            enableReminder();
                        } else if (swReminder != null) {
                            swReminder.setChecked(false);
                            Toast.makeText(requireContext(), R.string.err_notif_permission, Toast.LENGTH_LONG).show();
                        }
                    });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle b) {
        return inflater.inflate(R.layout.fragment_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        tvName = v.findViewById(R.id.tvName);
        tvUser = v.findViewById(R.id.tvUser);
        tvEmail = v.findViewById(R.id.tvEmail);
        tvSince = v.findViewById(R.id.tvSince);
        tvCount = v.findViewById(R.id.tvCount);
        tvInitial = v.findViewById(R.id.tvInitial);

        boolean signedIn = Session.isSignedIn();
        bindProfile(signedIn);

        swReminder = v.findViewById(R.id.swReminder);
        swReminder.setChecked(Prefs.reminderOn(requireContext()));
        swReminder.setOnCheckedChangeListener((b, on) -> {
            if (!on) {
                Prefs.setReminderOn(requireContext(), false);
                com.sehatscan360.app.reminder.ReminderWorker.cancel(requireContext());
            } else if (android.os.Build.VERSION.SDK_INT >= 33 && androidx.core.content.ContextCompat
                    .checkSelfPermission(requireContext(), android.Manifest.permission.POST_NOTIFICATIONS)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS);
            } else {
                enableReminder();
            }
        });
        com.google.android.material.materialswitch.MaterialSwitch swExp = v.findViewById(R.id.swExpCough);
        swExp.setChecked(Prefs.expCough(requireContext()));
        swExp.setOnCheckedChangeListener((b, on) -> Prefs.setExpCough(requireContext(), on));
        v.findViewById(R.id.rowReminder).setOnClickListener(x -> swReminder.toggle());
        v.findViewById(R.id.rowExpCough).setOnClickListener(x -> swExp.toggle());
        v.findViewById(R.id.btnMedicalId).setOnClickListener(x ->
                startActivity(new Intent(requireContext(), com.sehatscan360.app.ui.tools.MedicalIdActivity.class)));
        v.findViewById(R.id.btnAchievements).setOnClickListener(x ->
                startActivity(new Intent(requireContext(), com.sehatscan360.app.ui.achievements.AchievementsActivity.class)));
        v.findViewById(R.id.btnAiLang).setOnClickListener(x -> chooseAiLanguage());
        v.findViewById(R.id.btnSmartMode).setOnClickListener(x ->
                com.sehatscan360.app.ui.assistant.AssistantSettingsDialog.show(requireContext(), null, null));
        v.findViewById(R.id.btnPrivacy).setOnClickListener(x ->
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.pf_privacy)
                        .setMessage(R.string.pf_privacy_text)
                        .setPositiveButton(android.R.string.ok, null)
                        .show());
        TextView tvVersion = v.findViewById(R.id.tvVersion);
        tvVersion.setText(getString(R.string.pf_version, com.sehatscan360.app.BuildConfig.VERSION_NAME));
        v.findViewById(R.id.btnDeletedScans).setOnClickListener(x ->
                startActivity(new Intent(requireContext(), com.sehatscan360.app.ui.history.DeletedScansActivity.class)));

        v.findViewById(R.id.btnAboutAi).setOnClickListener(x ->
                startActivity(new Intent(requireContext(), com.sehatscan360.app.ui.about.AboutAiActivity.class)));

        AppDatabase.get(requireContext()).scanDao().observe(Session.uid())
                .observe(getViewLifecycleOwner(), l ->
                        tvCount.setText(getString(R.string.scan_count, l == null ? 0 : l.size())));

        View accountCard = v.findViewById(R.id.rowAccountOnly);
        accountCard.setVisibility(signedIn ? View.VISIBLE : View.GONE);
        ViewGroup accountParent = (ViewGroup) accountCard.getParent();
        View accountTitle = accountParent.getChildAt(accountParent.indexOfChild(accountCard) - 1);
        accountTitle.setVisibility(signedIn ? View.VISIBLE : View.GONE); // the "ACCOUNT" heading
        v.findViewById(R.id.btnLoginGuest).setVisibility(signedIn ? View.GONE : View.VISIBLE);
        v.findViewById(R.id.btnLogout).setVisibility(signedIn ? View.VISIBLE : View.GONE);

        v.findViewById(R.id.btnEditName).setOnClickListener(x -> editName());
        v.findViewById(R.id.btnTheme).setOnClickListener(x -> chooseTheme());
        v.findViewById(R.id.btnLang).setOnClickListener(x -> com.sehatscan360.app.ui.common.LanguageDialog.show(requireActivity()));
        v.findViewById(R.id.btnPassword).setOnClickListener(x -> changePassword());
        v.findViewById(R.id.btnSyncNow).setOnClickListener(x -> {
            if (!signedIn) { Toast.makeText(requireContext(), R.string.sync_guest, Toast.LENGTH_SHORT).show(); return; }
            SyncWorker.enqueue(requireContext());
            Toast.makeText(requireContext(), Net.isOnline(requireContext())
                    ? R.string.sync_started : R.string.sync_queued, Toast.LENGTH_SHORT).show();
            if (Net.isOnline(requireContext())) {
                final android.content.Context appCtx = requireContext().getApplicationContext();
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                    String err = com.sehatscan360.app.util.Prefs.str(appCtx, "syncErr");
                    Toast.makeText(appCtx, err.isEmpty() ? appCtx.getString(R.string.sync_finished)
                            : appCtx.getString(R.string.sync_problem, err), Toast.LENGTH_LONG).show();
                }, 7000);
            }
        });
        v.findViewById(R.id.btnDelete).setOnClickListener(x -> deleteAccount());
        v.findViewById(R.id.btnLogout).setOnClickListener(x ->
                new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.logout_title)
                        .setMessage(R.string.logout_msg)
                        .setPositiveButton(R.string.logout_yes, (d, w) -> logout())
                        .setNegativeButton(R.string.cancel, null)
                        .show());
        v.findViewById(R.id.btnLoginGuest).setOnClickListener(x -> {
            Prefs.setGuest(requireContext(), false);
            goLogin();
        });
        v.findViewById(R.id.btnDelete).setVisibility(signedIn ? View.VISIBLE : View.GONE);
    }

    private void enableReminder() {
        Prefs.setReminderOn(requireContext(), true);
        com.sehatscan360.app.reminder.ReminderWorker.schedule(requireContext());
        Toast.makeText(requireContext(), R.string.reminder_on, Toast.LENGTH_SHORT).show();
    }

    private void bindProfile(boolean signedIn) {
        String name = Prefs.str(requireContext(), "name");
        if (!signedIn) {
            tvName.setText(R.string.guest_name);
            tvUser.setText(R.string.guest_hint);
            tvEmail.setText("");
            tvSince.setText("");
            tvInitial.setText("G");
            return;
        }
        tvName.setText(name);
        tvUser.setText("@" + Prefs.str(requireContext(), "username"));
        tvEmail.setText(Prefs.str(requireContext(), "email"));
        long since = Prefs.lng(requireContext(), "memberSince");
        tvSince.setText(since == 0 ? "" : getString(R.string.member_since,
                DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(since))));
        tvInitial.setText(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase());
    }

    private EditText field(int hintRes, boolean password) {
        EditText e = new EditText(requireContext());
        e.setHint(hintRes);
        e.setInputType(password ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD
                : InputType.TYPE_CLASS_TEXT);
        return e;
    }

    /** Dialog body: every field gets a clear label above it (a hint alone disappears once you type). */
    private LinearLayout box(EditText... fields) {
        LinearLayout l = new LinearLayout(requireContext());
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(56, 24, 56, 0);
        for (EditText e : fields) {
            CharSequence label = e.getHint();
            if (label != null) addLabel(l, label.toString(), null);
            l.addView(e);
        }
        return l;
    }

    private void addLabel(LinearLayout l, String label, String help) {
        TextView t = new TextView(requireContext());
        t.setText(label);
        t.setTextSize(13);
        t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        t.setTextColor(com.sehatscan360.app.ui.common.CardUi.colorAttr(requireContext(), com.google.android.material.R.attr.colorPrimary));
        t.setPadding(0, 16, 0, 0);
        l.addView(t);
        if (help != null) {
            TextView h = new TextView(requireContext());
            h.setText(help);
            h.setTextSize(12);
            h.setTextColor(com.sehatscan360.app.ui.common.CardUi.colorAttr(requireContext(), com.google.android.material.R.attr.colorOnSurfaceVariant));
            l.addView(h);
        }
    }

    private void editName() {
        if (!Session.isSignedIn()) return;
        FirebaseFirestore.getInstance().collection("users").document(Session.uid()).get()
                .addOnCompleteListener(t -> {
                    if (!isAdded()) return;
                    String phone = t.isSuccessful() && t.getResult() != null && t.getResult().getString("phone") != null
                            ? t.getResult().getString("phone") : "";
                    showEditDialog(phone);
                });
    }

    private void showEditDialog(String phone) {
        EditText e = field(R.string.full_name, false);
        e.setHint(R.string.edit_name_example);
        e.setText(Prefs.str(requireContext(), "name"));
        EditText ph = field(R.string.phone_optional, false);
        ph.setHint(R.string.edit_phone_example);
        ph.setInputType(InputType.TYPE_CLASS_PHONE);
        ph.setText(phone);
        LinearLayout form = new LinearLayout(requireContext());
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(56, 24, 56, 0);
        TextView info = new TextView(requireContext());
        info.setText(getString(R.string.edit_account_info, Prefs.str(requireContext(), "username"), Prefs.str(requireContext(), "email")));
        info.setTextSize(13);
        form.addView(info);
        addLabel(form, getString(R.string.full_name), getString(R.string.edit_name_help));
        form.addView(e);
        addLabel(form, getString(R.string.phone_optional), getString(R.string.edit_phone_help));
        form.addView(ph);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.edit_profile)
                .setView(form)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String n = e.getText().toString().trim();
                    String p = ph.getText().toString().trim();
                    if (Validators.fullName(n) != 0) {
                        Toast.makeText(requireContext(), R.string.err_name, Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (Validators.phoneOptional(p) != 0) {
                        Toast.makeText(requireContext(), R.string.err_phone, Toast.LENGTH_LONG).show();
                        return;
                    }
                    Prefs.put(requireContext(), "name", n);
                    java.util.Map<String, Object> upd = new java.util.HashMap<>();
                    upd.put("fullName", n);
                    upd.put("phone", p);
                    FirebaseFirestore.getInstance().collection("users").document(Session.uid())
                            .update(upd); // queued automatically when offline
                    bindProfile(Session.isSignedIn());
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void chooseAiLanguage() {
        String[] opts = getResources().getStringArray(R.array.ai_lang_options);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.pf_ai_lang)
                .setSingleChoiceItems(opts, Prefs.aiLang(requireContext()), (d, which) -> {
                    Prefs.setAiLang(requireContext(), which);
                    d.dismiss();
                })
                .show();
    }

    private void chooseTheme() {
        String[] opts = getResources().getStringArray(R.array.theme_options);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.theme)
                .setSingleChoiceItems(opts, Prefs.themeMode(requireContext()), (d, which) -> {
                    Prefs.setThemeMode(requireContext(), which);
                    AppCompatDelegate.setDefaultNightMode(Prefs.nightMode(requireContext()));
                    d.dismiss();
                })
                .show();
    }

    private void changePassword() {
        EditText cur = field(R.string.current_password, true);
        EditText nw = field(R.string.new_password, true);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.change_password)
                .setView(box(cur, nw))
                .setPositiveButton(R.string.save, (d, w) -> {
                    FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
                    if (u == null || u.getEmail() == null) return;
                    String newPass = nw.getText().toString();
                    if (Validators.password(newPass) != 0) {
                        Toast.makeText(requireContext(), R.string.err_password, Toast.LENGTH_LONG).show();
                        return;
                    }
                    AuthCredential cred = EmailAuthProvider.getCredential(u.getEmail(), cur.getText().toString());
                    u.reauthenticate(cred)
                            .addOnSuccessListener(r -> u.updatePassword(newPass)
                                    .addOnSuccessListener(x -> Toast.makeText(requireContext(),
                                            R.string.password_changed, Toast.LENGTH_LONG).show())
                                    .addOnFailureListener(e -> Toast.makeText(requireContext(),
                                            AuthErrors.map(e), Toast.LENGTH_LONG).show()))
                            .addOnFailureListener(e -> Toast.makeText(requireContext(),
                                    AuthErrors.map(e), Toast.LENGTH_LONG).show());
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /** S47: re-login, type DELETE, remove Firestore data, free the username, remove Auth user. */
    private void deleteAccount() {
        EditText pass = field(R.string.current_password, true);
        EditText confirm = field(R.string.type_delete, false);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.delete_account)
                .setMessage(R.string.delete_account_warning)
                .setView(box(pass, confirm))
                .setPositiveButton(R.string.delete, (d, w) -> {
                    if (!"DELETE".equals(confirm.getText().toString().trim())) {
                        Toast.makeText(requireContext(), R.string.err_type_delete, Toast.LENGTH_LONG).show();
                        return;
                    }
                    if (!Net.isOnline(requireContext())) {
                        Toast.makeText(requireContext(), R.string.err_network, Toast.LENGTH_LONG).show();
                        return;
                    }
                    runDelete(pass.getText().toString());
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void runDelete(String password) {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u == null || u.getEmail() == null) return;
        Toast.makeText(requireContext(), R.string.deleting, Toast.LENGTH_SHORT).show();
        u.reauthenticate(EmailAuthProvider.getCredential(u.getEmail(), password))
                .addOnSuccessListener(r -> {
                    SyncWorker.cancel(requireContext());
                    String uid = u.getUid();
                    String uname = Prefs.str(requireContext(), "username");
                    android.content.Context app = requireContext().getApplicationContext();
                    AppDatabase.IO.execute(() -> {
                        try {
                            AccountCleaner.deleteAllData(uid, uname);
                            AppDatabase.get(app).scanDao().purgeOwner(uid);
                            u.delete().addOnCompleteListener(t -> {
                                Prefs.clearSession(app);
                                if (isAdded()) requireActivity().runOnUiThread(this::goLogin);
                            });
                        } catch (Exception e) {
                            if (isAdded()) requireActivity().runOnUiThread(() ->
                                    Toast.makeText(requireContext(), R.string.err_generic, Toast.LENGTH_LONG).show());
                        }
                    });
                })
                .addOnFailureListener(e -> Toast.makeText(requireContext(),
                        AuthErrors.map(e), Toast.LENGTH_LONG).show());
    }

    private void logout() {
        SyncWorker.cancel(requireContext());
        FirebaseAuth.getInstance().signOut();
        Prefs.clearSession(requireContext());
        goLogin();
    }

    private void goLogin() {
        Intent i = new Intent(requireContext(), LoginActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
    }
}
