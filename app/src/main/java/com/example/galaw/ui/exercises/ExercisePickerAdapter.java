package com.example.galaw.ui.exercises;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;
import com.example.galaw.R;
import com.example.galaw.data.local.entity.ExerciseEntity;
import com.example.galaw.databinding.ItemExercisePickerBinding;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class ExercisePickerAdapter extends RecyclerView.Adapter<ExercisePickerAdapter.VH> {

    public interface Listener {
        void onExerciseSelected(@NonNull ExerciseEntity exercise);
    }

    public interface SelectionChangedListener {
        void onSelectionChanged(int count);
    }

    private final boolean multiSelect;
    private final Listener listener;
    @Nullable
    private Listener editCustomListener;
    @Nullable
    private SelectionChangedListener selectionChangedListener;
    private final List<ExerciseEntity> items = new ArrayList<>();
    private final Set<String> selectedIds = new LinkedHashSet<>();

    public ExercisePickerAdapter(boolean multiSelect, @NonNull Listener listener) {
        this.multiSelect = multiSelect;
        this.listener = listener;
    }

    public void setEditCustomListener(@Nullable Listener editCustomListener) {
        this.editCustomListener = editCustomListener;
    }

    public void setSelectionChangedListener(@Nullable SelectionChangedListener listener) {
        this.selectionChangedListener = listener;
    }

    public void setSelectedIds(@NonNull List<String> ids) {
        selectedIds.clear();
        selectedIds.addAll(ids);
        notifyDataSetChanged();
        notifySelectionCount();
    }

    public void selectId(@NonNull String id) {
        if (selectedIds.add(id)) {
            notifyDataSetChanged();
            notifySelectionCount();
        }
    }

    @NonNull
    public ArrayList<String> getSelectedIds() {
        return new ArrayList<>(selectedIds);
    }

    public int getSelectedCount() {
        return selectedIds.size();
    }

    public void submitList(@NonNull List<ExerciseEntity> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemExercisePickerBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false
        ));
    }

    @Override
    public void onBindViewHolder(@NonNull VH holder, int position) {
        ExerciseEntity ex = items.get(position);
        holder.binding.tvPickerName.setText(ex.name);
        String meta = ex.equipment != null && !ex.equipment.isEmpty()
                ? ex.category + " • " + ex.equipment
                : ex.category;
        holder.binding.tvPickerMeta.setText(meta);
        holder.binding.tvCustomBadge.setVisibility(ex.isCustom == 1 ? View.VISIBLE : View.GONE);

        if (multiSelect) {
            holder.binding.flSelectionCircle.setVisibility(View.VISIBLE);
            holder.binding.btnEditCustom.setVisibility(View.GONE);
            holder.binding.ivPickerChevron.setVisibility(View.GONE);
            bindSelectionCircle(holder, selectedIds.contains(ex.id));

            View.OnClickListener toggle = v -> {
                if (selectedIds.contains(ex.id)) {
                    selectedIds.remove(ex.id);
                } else {
                    selectedIds.add(ex.id);
                }
                bindSelectionCircle(holder, selectedIds.contains(ex.id));
                notifySelectionCount();
            };
            holder.binding.flSelectionCircle.setOnClickListener(toggle);
            holder.binding.getRoot().setOnClickListener(toggle);
        } else {
            holder.binding.flSelectionCircle.setVisibility(View.GONE);
            holder.binding.ivPickerChevron.setVisibility(View.VISIBLE);
            Listener editListener = this.editCustomListener;
            boolean showEdit = editListener != null && ex.isCustom == 1;
            holder.binding.btnEditCustom.setVisibility(showEdit ? View.VISIBLE : View.GONE);
            holder.binding.btnEditCustom.setOnClickListener(showEdit
                    ? v -> editListener.onExerciseSelected(ex)
                    : null);
            holder.binding.getRoot().setOnClickListener(v -> listener.onExerciseSelected(ex));
        }
    }

    private void bindSelectionCircle(@NonNull VH holder, boolean selected) {
        holder.binding.flSelectionCircle.setBackgroundResource(
                selected ? R.drawable.bg_selection_circle_checked : R.drawable.bg_selection_circle_unchecked
        );
        holder.binding.ivSelectionCheck.setVisibility(selected ? View.VISIBLE : View.GONE);
    }

    private void notifySelectionCount() {
        if (selectionChangedListener != null) {
            selectionChangedListener.onSelectionChanged(selectedIds.size());
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemExercisePickerBinding binding;

        VH(ItemExercisePickerBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
