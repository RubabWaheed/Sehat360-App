package com.sehatscan360.app.ui.care;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.sehatscan360.app.R;
import com.sehatscan360.app.ui.scan.ScanTiles;

/** Wellness tab: food, guides, body tools and safety tools. Everything works offline. */
public class CareFragment extends Fragment {
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle b) {
        return inflater.inflate(R.layout.fragment_care, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        ScanTiles.fillFood((GridLayout) v.findViewById(R.id.foodGrid), requireContext());
        ScanTiles.fillGuides((GridLayout) v.findViewById(R.id.guideGrid), requireContext());
        ScanTiles.fillBody((GridLayout) v.findViewById(R.id.bodyGrid), requireContext());
        ScanTiles.fillSafety((GridLayout) v.findViewById(R.id.safeGrid), requireContext());
    }
}
