package com.example.galaw.ui.assistant;

import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.galaw.R;
import com.example.galaw.databinding.ItemChatMessageBinding;
import java.util.ArrayList;
import java.util.List;

public class AssistantChatAdapter extends RecyclerView.Adapter<AssistantChatAdapter.MsgVH> {

    private final List<AssistantViewModel.ChatEntry> items = new ArrayList<>();

    public void submitList(@NonNull List<AssistantViewModel.ChatEntry> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public MsgVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new MsgVH(ItemChatMessageBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull MsgVH holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class MsgVH extends RecyclerView.ViewHolder {
        private final ItemChatMessageBinding binding;

        MsgVH(ItemChatMessageBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(@NonNull AssistantViewModel.ChatEntry entry) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) binding.tvChatBubble.getLayoutParams();
            lp.gravity = entry.fromUser ? Gravity.END : Gravity.START;
            binding.tvChatBubble.setLayoutParams(lp);
            binding.tvChatBubble.setBackgroundResource(
                    entry.fromUser ? R.drawable.bg_badge_red : R.drawable.bg_card_surface
            );
            binding.tvChatBubble.setText(entry.text);
        }
    }
}
