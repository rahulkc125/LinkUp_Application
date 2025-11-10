package com.example.linkupapplication.activities;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;

import com.example.linkupapplication.R;
import com.example.linkupapplication.Utilities.Constants;
import com.example.linkupapplication.Utilities.PreferenceManager;
import com.example.linkupapplication.adapters.ChatAdapter;
import com.example.linkupapplication.databinding.ActivityChatBinding;
import com.example.linkupapplication.models.ChatMessage;
import com.example.linkupapplication.models.User;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentChange;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.EventListener;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

public class ChatActivity extends BaseActivity {

    private ActivityChatBinding binding;
    private User receiverUser;
    private List<ChatMessage> chatMessages;
    private ChatAdapter chatAdapter;
    private PreferenceManager preferenceManager;
    private FirebaseFirestore database;
    private String conversionId = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityChatBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        loadReceiverDetails();
        if (receiverUser == null) {
            finish();
            return;
        }
        setListeners();
        init();
        listenMessages();
        listenForReceiverStatus();
        listenForConversion();
    }

    private void init() {
        preferenceManager = new PreferenceManager(getApplicationContext());
        chatMessages = new ArrayList<>();
        chatAdapter = new ChatAdapter(
                chatMessages,
                getBitmapFromEncodedString(receiverUser.image),
                preferenceManager.getString(Constants.KEY_USER_ID)
        );
        binding.chatRecyclerView.setAdapter(chatAdapter);
        database = FirebaseFirestore.getInstance();
    }

    // This is the new, simplified listener that only checks for the lastSeen timestamp
    private void listenForReceiverStatus() {
        database.collection(Constants.KEY_COLLECTION_USERS).document(receiverUser.id)
                .addSnapshotListener(ChatActivity.this, (value, error) -> {
                    if (error != null) {
                        return;
                    }
                    if (value != null) {
                        if (value.contains(Constants.KEY_LAST_SEEN)) {
                            Timestamp lastSeenTimestamp = value.getTimestamp(Constants.KEY_LAST_SEEN);
                            if (lastSeenTimestamp != null) {
                                binding.textAvailability.setText(formatLastSeen(lastSeenTimestamp));
                            }
                        }
                    }
                });
    }

    // This helper method formats the timestamp into a user-friendly string
    private String formatLastSeen(Timestamp timestamp) {
        if (timestamp == null) {
            return "";
        }
        Date lastSeenDate = timestamp.toDate();
        long timeAgoMillis = new Date().getTime() - lastSeenDate.getTime();

        long seconds = timeAgoMillis / 1000;
        long minutes = seconds / 60;

        if (minutes < 1) {
            return "last seen just now";
        }
        if (minutes < 60) {
            return "last seen " + minutes + " minute" + (minutes > 1 ? "s" : "") + " ago";
        }

        Calendar now = Calendar.getInstance();
        Calendar lastSeenCal = Calendar.getInstance();
        lastSeenCal.setTime(lastSeenDate);

        if (now.get(Calendar.YEAR) == lastSeenCal.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == lastSeenCal.get(Calendar.DAY_OF_YEAR)) {
            return "last seen today at " + new SimpleDateFormat("h:mm a", Locale.getDefault()).format(lastSeenDate);
        }

        now.add(Calendar.DAY_OF_YEAR, -1);
        if (now.get(Calendar.YEAR) == lastSeenCal.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == lastSeenCal.get(Calendar.DAY_OF_YEAR)) {
            return "last seen yesterday at " + new SimpleDateFormat("h:mm a", Locale.getDefault()).format(lastSeenDate);
        }

        return "last seen on " + new SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(lastSeenDate);
    }

    // All your other methods below remain the same
    private void sendMessage() {
        if (binding.inputMessage.getText().toString().trim().isEmpty()) {
            return;
        }
        HashMap<String, Object> message = new HashMap<>();
        String currentUserId = preferenceManager.getString(Constants.KEY_USER_ID);
        message.put(Constants.KEY_SENDER_ID, currentUserId);
        message.put(Constants.KEY_RECEIVER_ID, receiverUser.id);
        message.put(Constants.KEY_MESSAGE, binding.inputMessage.getText().toString());
        message.put(Constants.KEY_TIMESTAMP, new Date());
        database.collection(Constants.KEY_COLLECTION_CHAT).add(message);

        if (conversionId != null) {
            updateConversion(binding.inputMessage.getText().toString(), currentUserId);
        } else {
            HashMap<String, Object> conversion = new HashMap<>();
            conversion.put(Constants.KEY_SENDER_ID, currentUserId);
            conversion.put(Constants.KEY_SENDER_NAME, preferenceManager.getString(Constants.KEY_NAME));
            conversion.put(Constants.KEY_SENDER_IMAGE, preferenceManager.getString(Constants.KEY_IMAGE));
            conversion.put(Constants.KEY_RECEIVER_ID, receiverUser.id);
            conversion.put(Constants.KEY_RECEIVER_NAME, receiverUser.name);
            conversion.put(Constants.KEY_RECEIVER_IMAGE, receiverUser.image);
            conversion.put(Constants.KEY_LAST_MESSAGE, binding.inputMessage.getText().toString());
            conversion.put(Constants.KEY_LAST_MESSAGE_SENDER_ID, currentUserId);
            conversion.put(Constants.KEY_UNREAD_COUNT, 1);
            conversion.put(Constants.KEY_TIMESTAMP, new Date());
            addConversion(conversion);
        }
        binding.inputMessage.setText(null);
    }

    private void listenMessages() {
        database.collection(Constants.KEY_COLLECTION_CHAT)
                .whereEqualTo(Constants.KEY_SENDER_ID, preferenceManager.getString(Constants.KEY_USER_ID))
                .whereEqualTo(Constants.KEY_RECEIVER_ID, receiverUser.id)
                .addSnapshotListener(eventListener);

        database.collection(Constants.KEY_COLLECTION_CHAT)
                .whereEqualTo(Constants.KEY_SENDER_ID, receiverUser.id)
                .whereEqualTo(Constants.KEY_RECEIVER_ID, preferenceManager.getString(Constants.KEY_USER_ID))
                .addSnapshotListener(eventListener);
    }

    private final EventListener<QuerySnapshot> eventListener = (value, error) -> {
        if (error != null) {
            return;
        }
        if (value != null) {
            int oldSize = chatMessages.size();
            for (DocumentChange documentChange : value.getDocumentChanges()) {
                if (documentChange.getType() == DocumentChange.Type.ADDED) {
                    ChatMessage chatMessage = new ChatMessage();
                    chatMessage.senderId = documentChange.getDocument().getString(Constants.KEY_SENDER_ID);
                    chatMessage.receiverId = documentChange.getDocument().getString(Constants.KEY_RECEIVER_ID);
                    chatMessage.message = documentChange.getDocument().getString(Constants.KEY_MESSAGE);
                    chatMessage.dateObject = documentChange.getDocument().getDate(Constants.KEY_TIMESTAMP);
                    chatMessage.dateTime = getReadableDateTime(chatMessage.dateObject);
                    chatMessages.add(chatMessage);
                }
            }
            Collections.sort(chatMessages, (obj1, obj2) -> obj1.dateObject.compareTo(obj2.dateObject));
            if (oldSize == 0) {
                chatAdapter.notifyDataSetChanged();
            } else {
                chatAdapter.notifyItemRangeInserted(oldSize, chatMessages.size() - oldSize);
            }
            if (!chatMessages.isEmpty()) {
                binding.chatRecyclerView.smoothScrollToPosition(chatMessages.size() - 1);
            }
            binding.chatRecyclerView.setVisibility(View.VISIBLE);
            binding.progressBar.setVisibility(View.GONE);
        }
    };

    private void listenForConversion() {
        database.collection(Constants.KEY_COLLECTION_CONVERSATIONS)
                .whereEqualTo(Constants.KEY_SENDER_ID, preferenceManager.getString(Constants.KEY_USER_ID))
                .whereEqualTo(Constants.KEY_RECEIVER_ID, receiverUser.id)
                .get().addOnCompleteListener(conversionOnCompleteListener);

        database.collection(Constants.KEY_COLLECTION_CONVERSATIONS)
                .whereEqualTo(Constants.KEY_SENDER_ID, receiverUser.id)
                .whereEqualTo(Constants.KEY_RECEIVER_ID, preferenceManager.getString(Constants.KEY_USER_ID))
                .get().addOnCompleteListener(conversionOnCompleteListener);
    }

    private final OnCompleteListener<QuerySnapshot> conversionOnCompleteListener = task -> {
        if (task.isSuccessful() && task.getResult() != null && !task.getResult().getDocuments().isEmpty()) {
            DocumentSnapshot documentSnapshot = task.getResult().getDocuments().get(0);
            conversionId = documentSnapshot.getId();
            resetUnreadCount();
        }
    };

    private void resetUnreadCount() {
        if (conversionId != null) {
            DocumentReference documentReference = database.collection(Constants.KEY_COLLECTION_CONVERSATIONS).document(conversionId);
            documentReference.get().addOnSuccessListener(documentSnapshot -> {
                if (documentSnapshot.exists()) {
                    String lastSenderId = documentSnapshot.getString(Constants.KEY_LAST_MESSAGE_SENDER_ID);
                    String currentUserId = preferenceManager.getString(Constants.KEY_USER_ID);
                    if (lastSenderId != null && !lastSenderId.equals(currentUserId)) {
                        documentReference.update(Constants.KEY_UNREAD_COUNT, 0);
                    }
                }
            });
        }
    }

    private Bitmap getBitmapFromEncodedString(String encodedImage) {
        if (encodedImage == null) return null;
        try {
            byte[] bytes = Base64.decode(encodedImage, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private void loadReceiverDetails() {
        receiverUser = (User) getIntent().getSerializableExtra(Constants.KEY_USER);
        if (receiverUser != null) {
            binding.textName.setText(receiverUser.name);
            binding.imageProfile.setImageBitmap(getBitmapFromEncodedString(receiverUser.image));
        } else {
            finish();
        }
    }

    private void setListeners() {
        binding.imageBack.setOnClickListener(v -> onBackPressed());
        binding.layoutSend.setOnClickListener(v -> sendMessage());
    }

    private String getReadableDateTime(Date date) {
        return new SimpleDateFormat("MMMM dd, hh:mm a", Locale.getDefault()).format(date);
    }

    private void addConversion(HashMap<String, Object> conversion) {
        database.collection(Constants.KEY_COLLECTION_CONVERSATIONS)
                .add(conversion)
                .addOnSuccessListener(documentReference -> conversionId = documentReference.getId());
    }

    private void updateConversion(String message, String lastMessageSenderId) {
        DocumentReference documentReference =
                database.collection(Constants.KEY_COLLECTION_CONVERSATIONS).document(conversionId);
        documentReference.update(
                Constants.KEY_LAST_MESSAGE, message,
                Constants.KEY_TIMESTAMP, new Date(),
                Constants.KEY_LAST_MESSAGE_SENDER_ID, lastMessageSenderId,
                Constants.KEY_UNREAD_COUNT, FieldValue.increment(1)
        );
    }
}