package com.example.galaw.ui.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import com.example.galaw.R;
import com.example.galaw.databinding.FragmentSettingsBinding;
import com.example.galaw.ui.common.UnitPreferences;

public class SettingsFragment extends Fragment {

    private FragmentSettingsBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        binding.btnBack.setOnClickListener(v -> Navigation.findNavController(v).navigateUp());

        String[] options = {
                getString(R.string.unit_kg_option),
                getString(R.string.unit_lbs_option)
        };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_spinner_item,
                options
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        binding.spinnerWeightUnit.setAdapter(adapter);
        binding.spinnerWeightUnit.setSelection(UnitPreferences.isLbs(requireContext()) ? 1 : 0, false);

        binding.spinnerWeightUnit.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View itemView, int position, long id) {
                boolean wantLbs = position == 1;
                if (wantLbs == UnitPreferences.isLbs(requireContext())) {
                    return;
                }
                binding.llUnitUpdating.setVisibility(View.VISIBLE);
                UnitPreferences.setUseLbs(requireContext(), wantLbs);
                binding.getRoot().postDelayed(() -> {
                    if (binding != null && isAdded()) {
                        binding.llUnitUpdating.setVisibility(View.GONE);
                    }
                }, 380L);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
