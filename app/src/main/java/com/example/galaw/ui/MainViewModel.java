package com.example.galaw.ui;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import com.example.galaw.sync.TokenStore;

public class MainViewModel extends AndroidViewModel {

    private final MutableLiveData<String> activeUserId;

    public MainViewModel(@NonNull Application application) {
        super(application);
        activeUserId = new MutableLiveData<>(new TokenStore(application).getActiveUserId());
    }

    public LiveData<String> getActiveUserId() {
        return activeUserId;
    }
}
