package com.example.linkupapplication.activities;

import android.os.Bundle;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.linkupapplication.Utilities.Constants;
import com.example.linkupapplication.Utilities.PreferenceManager;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Date;

public class BaseActivity extends AppCompatActivity {

    private DocumentReference documentReference;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        PreferenceManager preferenceManager = new PreferenceManager(getApplicationContext());
        FirebaseFirestore database = FirebaseFirestore.getInstance();
        String userId = preferenceManager.getString(Constants.KEY_USER_ID);
        if (userId != null && !userId.isEmpty()) {
            documentReference = database.collection(Constants.KEY_COLLECTION_USERS)
                    .document(userId);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        // When any activity is paused (user leaves the screen or app),
        // update their last seen timestamp in Firestore.
        if (documentReference != null) {
            documentReference.update(Constants.KEY_LAST_SEEN, new Date());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // We no longer set the status to "online" here.
    }
}