package com.sehatscan360.app.ui.admin;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.sehatscan360.app.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class UserAdapter extends RecyclerView.Adapter<UserAdapter.VH> {
    public static class UserItem {
        public String uid, fullName, username, email, status, role;
    }

    public interface OnClick { void on(UserItem u); }

    private final List<UserItem> all = new ArrayList<>();
    private final List<UserItem> shown = new ArrayList<>();
    private final OnClick onClick;

    public UserAdapter(OnClick onClick) { this.onClick = onClick; }

    public void setAll(List<UserItem> list) {
        all.clear();
        all.addAll(list);
        filter("");
    }

    /** Search by name, username or email. */
    public void filter(String q) {
        String s = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        shown.clear();
        for (UserItem u : all) {
            if (s.isEmpty() || has(u.fullName, s) || has(u.username, s) || has(u.email, s)) shown.add(u);
        }
        notifyDataSetChanged();
    }

    private static boolean has(String v, String q) {
        return v != null && v.toLowerCase(Locale.ROOT).contains(q);
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup p, int t) {
        return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_user, p, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int i) {
        UserItem u = shown.get(i);
        h.name.setText(u.fullName);
        h.user.setText("@" + u.username + " · " + u.email);
        h.status.setText(u.role.equals("admin") ? "admin" : u.status);
        h.initial.setText(u.fullName == null || u.fullName.isEmpty() ? "?" : u.fullName.substring(0, 1).toUpperCase());
        h.itemView.setOnClickListener(v -> onClick.on(u));
    }

    @Override
    public int getItemCount() { return shown.size(); }

    static class VH extends RecyclerView.ViewHolder {
        final TextView name, user, status, initial;

        VH(View v) {
            super(v);
            name = v.findViewById(R.id.tvUName);
            user = v.findViewById(R.id.tvUSub);
            status = v.findViewById(R.id.tvUStatus);
            initial = v.findViewById(R.id.tvUInitial);
        }
    }
}
