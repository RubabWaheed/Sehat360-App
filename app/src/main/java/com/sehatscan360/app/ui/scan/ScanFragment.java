package com.sehatscan360.app.ui.scan;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.sehatscan360.app.R;

/** The Scan tab: the four health scans and the quick tests, with the bottom bar always visible. */
public class ScanFragment extends Fragment {
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle b) {
        return inflater.inflate(R.layout.fragment_scan, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        ScanTiles.fill((GridLayout) v.findViewById(R.id.tileGrid), requireContext());
        ScanTiles.fillTests((GridLayout) v.findViewById(R.id.testGrid), requireContext());
        ScanTiles.fillMore((GridLayout) v.findViewById(R.id.moreGrid), requireContext());
    }
}
