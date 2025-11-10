package com.example.linkupapplication.activities;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.widget.Toast;

import com.example.linkupapplication.Utilities.Constants;
import com.example.linkupapplication.Utilities.PreferenceManager;
import com.example.linkupapplication.adapters.RecentConversationsAdapter;
import com.example.linkupapplication.databinding.ActivityMainBinding;
import com.example.linkupapplication.listeners.ConversionListener;
import com.example.linkupapplication.models.ChatMessage;
import com.example.linkupapplication.models.User;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.firestore.DocumentChange;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.EventListener;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.messaging.FirebaseMessaging;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends BaseActivity implements ConversionListener {

    private ActivityMainBinding binding;
    private PreferenceManager preferenceManager;
    private List<ChatMessage> conversations;
    private RecentConversationsAdapter conversationsAdapter;
    private FirebaseFirestore database;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        preferenceManager = new PreferenceManager(getApplicationContext());
        init();
        loadUserDetails();
        getToken();
        setListeners();
        listenConversations();
    }

    private void init() {
        conversations = new ArrayList<>();
        conversationsAdapter = new RecentConversationsAdapter(conversations, this, preferenceManager);
        binding.conversationsRecyclerView.setAdapter(conversationsAdapter);
        database = FirebaseFirestore.getInstance();
    }

    private void setListeners() {
        binding.imageSignOut.setOnClickListener(v -> signOut());
        binding.fabNewChat.setOnClickListener(v ->
                startActivity(new Intent(getApplicationContext(), UsersActivity.class)));
    }

    private void loadUserDetails() {
        binding.textName.setText(preferenceManager.getString(Constants.KEY_NAME));
        byte[] bytes = Base64.decode(preferenceManager.getString(Constants.KEY_IMAGE), Base64.DEFAULT);
        Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        binding.imageProfile.setImageBitmap(bitmap);
    }

    private void showToast(String message) {
        Toast.makeText(getApplicationContext(), message, Toast.LENGTH_SHORT).show();
    }

    private void listenConversations() {
        database.collection(Constants.KEY_COLLECTION_CONVERSATIONS)
                .whereEqualTo(Constants.KEY_SENDER_ID, preferenceManager.getString(Constants.KEY_USER_ID))
                .addSnapshotListener(eventListener);
        database.collection(Constants.KEY_COLLECTION_CONVERSATIONS)
                .whereEqualTo(Constants.KEY_RECEIVER_ID, preferenceManager.getString(Constants.KEY_USER_ID))
                .addSnapshotListener(eventListener);
    }

// In MainActivity.java

    private final EventListener<QuerySnapshot> eventListener = (value, error) -> {
        if (error != null) {
            return;
        }
        if (value != null) {
            for (DocumentChange documentChange : value.getDocumentChanges()) {
                // --- START OF NEW LOGIC ---
                String senderId = documentChange.getDocument().getString(Constants.KEY_SENDER_ID);
                String receiverId = documentChange.getDocument().getString(Constants.KEY_RECEIVER_ID);
                int existingConversationIndex = -1;

                // Search the list to see if a conversation between these two users already exists
                for (int i = 0; i < conversations.size(); i++) {
                    // Check both directions (e.g., A to B and B to A)
                    if ((conversations.get(i).senderId.equals(senderId) && conversations.get(i).receiverId.equals(receiverId)) ||
                            (conversations.get(i).senderId.equals(receiverId) && conversations.get(i).receiverId.equals(senderId))) {
                        existingConversationIndex = i;
                        break;
                    }
                }

                // If a conversation was found, update it. Otherwise, add it as a new one.
                if (existingConversationIndex != -1) {
                    conversations.set(existingConversationIndex, parseConversation(documentChange));
                } else {
                    conversations.add(parseConversation(documentChange));
                }
                // --- END OF NEW LOGIC ---
            }
            Collections.sort(conversations, (obj1, obj2) -> obj2.dateObject.compareTo(obj1.dateObject));
            conversationsAdapter.notifyDataSetChanged();
            binding.conversationsRecyclerView.smoothScrollToPosition(0);
            binding.conversationsRecyclerView.setVisibility(View.VISIBLE);
            binding.progressBar.setVisibility(View.GONE);
        }
    };

    private ChatMessage parseConversation(DocumentChange documentChange) {
        String currentUserId = preferenceManager.getString(Constants.KEY_USER_ID);
        String senderId = documentChange.getDocument().getString(Constants.KEY_SENDER_ID);
        String receiverId = documentChange.getDocument().getString(Constants.KEY_RECEIVER_ID);

        ChatMessage chatMessage = new ChatMessage();
        // --- START OF CHANGE: Store the document ID ---
        chatMessage.id = documentChange.getDocument().getId();
        // --- END OF CHANGE ---
        chatMessage.senderId = senderId;
        chatMessage.receiverId = receiverId;

        if (currentUserId.equals(senderId)) {
            chatMessage.conversionImage = documentChange.getDocument().getString(Constants.KEY_RECEIVER_IMAGE);
            chatMessage.conversionName = documentChange.getDocument().getString(Constants.KEY_RECEIVER_NAME);
            chatMessage.conversionId = receiverId;
        } else {
            chatMessage.conversionImage = documentChange.getDocument().getString(Constants.KEY_SENDER_IMAGE);
            chatMessage.conversionName = documentChange.getDocument().getString(Constants.KEY_SENDER_NAME);
            chatMessage.conversionId = senderId;
        }

        String lastMessage = documentChange.getDocument().getString(Constants.KEY_LAST_MESSAGE);
        String lastMessageSenderId = documentChange.getDocument().getString(Constants.KEY_LAST_MESSAGE_SENDER_ID);
        chatMessage.lastMessageSenderId = lastMessageSenderId;

        if (lastMessageSenderId != null && lastMessageSenderId.equals(currentUserId)) {
            chatMessage.message = "You: " + lastMessage;
        } else {
            chatMessage.message = lastMessage;
        }

        Number unreadCount = documentChange.getDocument().getLong(Constants.KEY_UNREAD_COUNT);
        chatMessage.unreadCount = unreadCount != null ? unreadCount.intValue() : 0;
        chatMessage.dateObject = documentChange.getDocument().getDate(Constants.KEY_TIMESTAMP);

        return chatMessage;
    }

    private void getToken() {
        FirebaseMessaging.getInstance().getToken().addOnSuccessListener(this::updateToken);
    }

    private void updateToken(String token) {
        DocumentReference documentReference =
                database.collection(Constants.KEY_COLLECTION_USERS).document(
                        preferenceManager.getString(Constants.KEY_USER_ID)
                );
        documentReference.update(Constants.KEY_FCM_TOKEN, token)
                .addOnFailureListener(e -> showToast("Unable to update token"));
    }

    private void signOut() {
        showToast("Signing Out...");
        String userId = preferenceManager.getString(Constants.KEY_USER_ID);
        if (userId == null) return;

        DocumentReference documentReference = database.collection(Constants.KEY_COLLECTION_USERS).document(userId);
        DatabaseReference statusReference = FirebaseDatabase.getInstance().getReference("/status/" + userId);

        HashMap<String, Object> updates = new HashMap<>();
        updates.put(Constants.KEY_FCM_TOKEN, FieldValue.delete());
        updates.put(Constants.KEY_AVAILABILITY, 0);

        documentReference.update(updates)
                .addOnSuccessListener(unused -> {
                    Map<String, Object> offlineStatus = new HashMap<>();
                    offlineStatus.put("state", "offline");
                    offlineStatus.put("last_changed", com.google.firebase.database.ServerValue.TIMESTAMP);
                    statusReference.setValue(offlineStatus);

                    preferenceManager.clear();
                    startActivity(new Intent(getApplicationContext(), SignInActivity.class));
                    finish();
                })
                .addOnFailureListener(e -> showToast("Unable to sign out"));
    }

    @Override
    public void onConversationClicked(User user) {
        Intent intent = new Intent(getApplicationContext(), ChatActivity.class);
        intent.putExtra(Constants.KEY_USER, user);
        startActivity(intent);
    }
}