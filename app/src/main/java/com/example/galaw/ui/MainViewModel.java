package com.example.galaw.ui;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

public class MainViewModel extends ViewModel {

    private final MutableLiveData<String> activeUserId = new MutableLiveData<>("local_guest");

    public LiveData<String> getActiveUserId() {
        return activeUserId;
    }
}
