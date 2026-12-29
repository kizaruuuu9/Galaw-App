package com.example.galaw.ui.stats;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import com.example.galaw.R;
import com.example.galaw.data.local.entity.WorkoutSessionEntity;
import com.example.galaw.data.local.model.LoggedSetWithExercise;
import com.example.galaw.databinding.FragmentStatsBinding;
import com.example.galaw.ui.common.UnitPreferences;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.LineData;
import com.github.mikephil.charting.data.LineDataSet;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class StatsFragment extends Fragment {

    private FragmentStatsBinding binding;
    private StatsViewModel viewModel;
    private List<LoggedSetWithExercise> latestSets = Collections.emptyList();
    private final List<String> exerciseNames = new ArrayList<>();
    private final DateFormat dateFormat = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentStatsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.btnMenu.setOnClickListener(v -> com.example.galaw.ui.common.DrawerHost.open(this));
        viewModel = new ViewModelProvider(this).get(StatsViewModel.class);

        styleCharts();

        viewModel.observeCompletedSessions().observe(getViewLifecycleOwner(), sessions -> {
            List<WorkoutSessionEntity> list = sessions != null ? sessions : Collections.emptyList();
            binding.tvTotalSessions.setText(String.valueOf(list.size()));
            renderRecentSessions(list);
        });

        viewModel.observeAllCompletedSets().observe(getViewLifecycleOwner(), sets -> {
            latestSets = sets != null ? sets : Collections.emptyList();
            updateTotalsAndCharts();
        });

        UnitPreferences.observeIsLbs(requireContext()).observe(getViewLifecycleOwner(), useLbs -> {
            if (binding != null) {
                updateTotalsAndCharts();
            }
        });

        binding.spinnerExerciseChart.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int position, long id) {
                if (position >= 0 && position < exerciseNames.size()) {
                    renderE1rmChart(exerciseNames.get(position));
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null && !latestSets.isEmpty()) {
            updateTotalsAndCharts();
        }
    }

    private void styleCharts() {
        int textSecondary = ContextCompat.getColor(requireContext(), R.color.text_secondary);
        int borderColor = ContextCompat.getColor(requireContext(), R.color.border_subtle);

        binding.chartE1rm.getDescription().setEnabled(false);
        binding.chartE1rm.getLegend().setEnabled(false);
        binding.chartE1rm.setNoDataText("Log completed sets to view 1RM progress");
        binding.chartE1rm.setNoDataTextColor(textSecondary);
        binding.chartE1rm.getAxisRight().setEnabled(false);
        binding.chartE1rm.getAxisLeft().setTextColor(textSecondary);
        binding.chartE1rm.getAxisLeft().setGridColor(borderColor);
        binding.chartE1rm.getXAxis().setPosition(XAxis.XAxisPosition.BOTTOM);
        binding.chartE1rm.getXAxis().setTextColor(textSecondary);
        binding.chartE1rm.getXAxis().setGridColor(borderColor);

        binding.chartCategorySets.getDescription().setEnabled(false);
        binding.chartCategorySets.getLegend().setEnabled(false);
        binding.chartCategorySets.setNoDataText("Complete sets to view category volume");
        binding.chartCategorySets.setNoDataTextColor(textSecondary);
        binding.chartCategorySets.getAxisRight().setEnabled(false);
        binding.chartCategorySets.getAxisLeft().setTextColor(textSecondary);
        binding.chartCategorySets.getAxisLeft().setGridColor(borderColor);
        binding.chartCategorySets.getXAxis().setPosition(XAxis.XAxisPosition.BOTTOM);
        binding.chartCategorySets.getXAxis().setGranularity(1f);
        binding.chartCategorySets.getXAxis().setTextColor(textSecondary);
        binding.chartCategorySets.getXAxis().setDrawGridLines(false);
    }

    private void updateTotalsAndCharts() {
        boolean useLbs = UnitPreferences.isLbs(requireContext());
        double totalKgVolume = 0.0;
        Map<String, Integer> categoryCounts = new LinkedHashMap<>();
        exerciseNames.clear();

        for (LoggedSetWithExercise item : latestSets) {
            totalKgVolume += item.set.weightKg * item.set.reps;
            categoryCounts.put(
                    item.exerciseCategory,
                    categoryCounts.getOrDefault(item.exerciseCategory, 0) + 1
            );
            if (!exerciseNames.contains(item.exerciseName)) {
                exerciseNames.add(item.exerciseName);
            }
        }

        binding.tvTotalSets.setText(String.valueOf(latestSets.size()));
        double displayVol = UnitPreferences.toDisplayWeight(totalKgVolume, useLbs);
        binding.tvTotalVolume.setText(String.format(
                Locale.US, "%,.0f %s", displayVol, UnitPreferences.weightUnitLabel(useLbs)
        ));

        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                exerciseNames
        );
        binding.spinnerExerciseChart.setAdapter(spinnerAdapter);
        if (!exerciseNames.isEmpty()) {
            renderE1rmChart(exerciseNames.get(0));
        } else {
            binding.chartE1rm.clear();
        }
        renderCategoryBarChart(categoryCounts);
    }

    private void renderE1rmChart(@NonNull String exerciseName) {
        boolean useLbs = UnitPreferences.isLbs(requireContext());
        List<Entry> entries = new ArrayList<>();
        int idx = 0;
        for (LoggedSetWithExercise item : latestSets) {
            if (exerciseName.equals(item.exerciseName)) {
                double e1rmKg = StatsViewModel.computeEpley1Rm(item.set.weightKg, item.set.reps);
                float val = (float) UnitPreferences.toDisplayWeight(e1rmKg, useLbs);
                entries.add(new Entry(idx++, val));
            }
        }
        if (entries.isEmpty()) {
            binding.chartE1rm.clear();
            return;
        }
        LineDataSet dataSet = new LineDataSet(entries, "e1RM");
        int red = ContextCompat.getColor(requireContext(), R.color.red_highlight);
        int softRed = ContextCompat.getColor(requireContext(), R.color.red_badge_bg);
        dataSet.setColor(red);
        dataSet.setCircleColor(red);
        dataSet.setLineWidth(2.4f);
        dataSet.setCircleRadius(4f);
        dataSet.setDrawFilled(true);
        dataSet.setFillColor(softRed);
        dataSet.setValueTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
        dataSet.setValueTextSize(10f);

        binding.chartE1rm.setData(new LineData(dataSet));
        binding.chartE1rm.invalidate();
    }

    private void renderCategoryBarChart(@NonNull Map<String, Integer> categoryCounts) {
        if (categoryCounts.isEmpty()) {
            binding.chartCategorySets.clear();
            return;
        }
        List<BarEntry> entries = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        int i = 0;
        for (Map.Entry<String, Integer> entry : categoryCounts.entrySet()) {
            entries.add(new BarEntry(i++, entry.getValue()));
            labels.add(entry.getKey());
        }
        BarDataSet dataSet = new BarDataSet(entries, "Sets");
        dataSet.setColor(ContextCompat.getColor(requireContext(), R.color.red_primary));
        dataSet.setValueTextColor(ContextCompat.getColor(requireContext(), R.color.text_primary));
        dataSet.setValueTextSize(11f);

        binding.chartCategorySets.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        binding.chartCategorySets.setData(new BarData(dataSet));
        binding.chartCategorySets.invalidate();
    }

    private void renderRecentSessions(@NonNull List<WorkoutSessionEntity> sessions) {
        binding.recentSessionsContainer.removeAllViews();
        if (sessions.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText("No completed workout sessions yet.");
            empty.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_muted));
            empty.setPadding(0, 16, 0, 16);
            binding.recentSessionsContainer.addView(empty);
            return;
        }
        int limit = Math.min(10, sessions.size());
        for (int i = 0; i < limit; i++) {
            WorkoutSessionEntity s = sessions.get(i);
            View card = LayoutInflater.from(requireContext())
                    .inflate(R.layout.item_set_history, binding.recentSessionsContainer, false);
            TextView title = card.findViewById(R.id.tv_history_weight_reps);
            TextView date = card.findViewById(R.id.tv_history_date);
            long mins = s.endedAtMs != null ? Math.max(1L, (s.endedAtMs - s.startedAtMs) / 60000L) : 0L;
            title.setText(s.name + " • " + mins + " min");
            date.setText(dateFormat.format(new Date(s.startedAtMs)));
            card.setOnLongClickListener(v -> {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Delete session?")
                        .setMessage("Remove \"" + s.name + "\" from history?")
                        .setPositiveButton("Delete", (d, w) -> viewModel.deleteSession(s.id))
                        .setNegativeButton("Cancel", null)
                        .show();
                return true;
            });
            binding.recentSessionsContainer.addView(card);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
