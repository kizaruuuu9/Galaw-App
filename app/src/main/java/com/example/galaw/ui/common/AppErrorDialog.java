package com.example.galaw.ui.common;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.example.galaw.R;
import com.example.galaw.common.ErrorSanitizer;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Displays literal, copyable, sanitized error details directly on screen for debugging
 * without exposing URLs, hostnames, or backend/database internals.
 */
public final class AppErrorDialog {

    private AppErrorDialog() {
    }

    public static void show(@NonNull Context context, @NonNull String title, @Nullable Throwable throwable) {
        show(context, title, ErrorSanitizer.fromThrowable(throwable));
    }

    public static void show(@NonNull Context context, @NonNull String title, @Nullable String rawMessage) {
        String safeMessage = ErrorSanitizer.sanitize(rawMessage);
        String safeTitle = ErrorSanitizer.sanitize(title);

        int pad = (int) (20 * context.getResources().getDisplayMetrics().density);
        TextView tv = new TextView(context);
        tv.setText(safeMessage);
        tv.setTextIsSelectable(true);
        tv.setTextSize(14f);
        tv.setTextColor(context.getColor(R.color.text_primary));
        tv.setPadding(pad, pad / 2, pad, pad / 2);

        new MaterialAlertDialogBuilder(context)
                .setTitle(safeTitle)
                .setView(tv)
                .setNeutralButton("Copy Error", (dialog, which) -> {
                    ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("Galaw Error", safeMessage));
                        Toast.makeText(context, "Error copied", Toast.LENGTH_SHORT).show();
                    }
                })
                .setPositiveButton("OK", null)
                .show();
    }
}
