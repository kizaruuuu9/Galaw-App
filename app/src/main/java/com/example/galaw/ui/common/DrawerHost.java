package com.example.galaw.ui.common;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

public interface DrawerHost {

    void openNavigationDrawer();

    static void open(@NonNull Fragment fragment) {
        if (fragment.getActivity() instanceof DrawerHost) {
            ((DrawerHost) fragment.getActivity()).openNavigationDrawer();
        }
    }
}
