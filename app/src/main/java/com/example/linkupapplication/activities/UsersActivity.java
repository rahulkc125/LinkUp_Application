package com.example.linkupapplication.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.linkupapplication.Utilities.Constants;
import com.example.linkupapplication.Utilities.PreferenceManager;
import com.example.linkupapplication.adapters.UsersAdapter;
import com.example.linkupapplication.databinding.ActivityMainBinding;
import com.example.linkupapplication.databinding.ActivityUsersBinding;
import com.example.linkupapplication.listeners.UserListener;
import com.example.linkupapplication.models.User;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class UsersActivity extends AppCompatActivity implements UserListener {
       private ActivityUsersBinding binding;
       private PreferenceManager preferenceManager;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityUsersBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        preferenceManager = new PreferenceManager(getApplicationContext());
        setListener();
        getUsers();

    }

    private void setListener() {
        binding.imageBack.setOnClickListener(c ->onBackPressed());
    }

    private void getUsers() {
        loading(true);
        FirebaseFirestore database =FirebaseFirestore.getInstance();
        database.collection(Constants.KEY_COLLECTION_USERS)
                .get()
                .addOnCompleteListener(task -> {
            loading(false);
            String currentUserId = preferenceManager.getString(Constants.KEY_USER_ID);
        if (task.isSuccessful() && task.getResult()!= null) {
            List<User> users = new ArrayList<>();
            for(QueryDocumentSnapshot queryDocumentSnapshot : task.getResult()) {
                if(currentUserId.equals(queryDocumentSnapshot.getId())) {
                    continue;
                }
                User user = new User();
                user.name = queryDocumentSnapshot.getString(Constants.KEY_NAME);
                user.email = queryDocumentSnapshot.getString(Constants.KEY_EMAIL);
                user.image = queryDocumentSnapshot.getString(Constants.KEY_IMAGE);
                user.token = queryDocumentSnapshot.getString(Constants.KEY_FCM_TOKEN);
                user.id = queryDocumentSnapshot.getId();
                users.add(user);
            }
            if(users.size() > 0) {
                UsersAdapter usersAdapter = new UsersAdapter(users,this);
                binding.usersRecyclerView.setAdapter(usersAdapter);
                binding.usersRecyclerView.setVisibility(View.VISIBLE);
            } else {
                showErrorMessage();
            }
            } else {
                showErrorMessage();
            }

        });
    }
    private void showErrorMessage() {
        binding.textErrorMessage.setText(String.format("%s", "No user available "));
        binding.textErrorMessage.setVisibility(View.VISIBLE);
    }
    private  void loading(Boolean isLoading) {
        if(isLoading) {
            binding.progressBar.setVisibility(View.VISIBLE);
        } else {
            binding.progressBar.setVisibility(View.INVISIBLE);
        }
    }

    @Override
    public void onUserClicked(User user) {
        if (user == null) {
            Log.e("UsersActivity", "CRITICAL: Attempting to start ChatActivity with a NULL user object!");
            // Toast.makeText(this, "Error: User data not available.", Toast.LENGTH_SHORT).show();
            return; // Prevent starting ChatActivity with null data
        }
        Log.d("UsersActivity", "Starting ChatActivity with User Name: " + user.name + ", ID: " + user.id);
        Intent intent = new Intent(UsersActivity.this, ChatActivity.class);
        intent.putExtra(Constants.KEY_USER, user);
        startActivity(intent);

        finish();

    }
}