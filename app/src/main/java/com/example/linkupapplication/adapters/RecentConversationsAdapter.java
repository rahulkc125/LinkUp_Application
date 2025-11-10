package com.example.linkupapplication.adapters;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.linkupapplication.Utilities.Constants;
import com.example.linkupapplication.Utilities.PreferenceManager;
import com.example.linkupapplication.databinding.ItemContainerRecentConversionBinding;
import com.example.linkupapplication.listeners.ConversionListener;
import com.example.linkupapplication.models.ChatMessage;
import com.example.linkupapplication.models.User;

import java.util.List;

public class RecentConversationsAdapter extends RecyclerView.Adapter<RecentConversationsAdapter.ConversionViewHolder> {

    private final List<ChatMessage> chatMessages;
    private final ConversionListener conversionListener;
    private final PreferenceManager preferenceManager;

    public RecentConversationsAdapter(List<ChatMessage> chatMessages, ConversionListener conversionListener, PreferenceManager preferenceManager) {
        this.chatMessages = chatMessages;
        this.conversionListener = conversionListener;
        this.preferenceManager = preferenceManager;
    }

    @NonNull
    @Override
    public ConversionViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ConversionViewHolder(
                ItemContainerRecentConversionBinding.inflate(
                        LayoutInflater.from(parent.getContext()),
                        parent,
                        false
                )
        );
    }

    @Override
    public void onBindViewHolder(@NonNull RecentConversationsAdapter.ConversionViewHolder holder, int position) {
        holder.setData(chatMessages.get(position));
    }

    @Override
    public int getItemCount() {
        return chatMessages.size();
    }

    class ConversionViewHolder extends RecyclerView.ViewHolder {
        ItemContainerRecentConversionBinding binding;

        ConversionViewHolder(ItemContainerRecentConversionBinding itemContainerRecentConversionBinding) {
            super(itemContainerRecentConversionBinding.getRoot());
            binding = itemContainerRecentConversionBinding;
        }

        void setData(ChatMessage chatMessage) {
            binding.imageProfile.setImageBitmap(getConversionImage(chatMessage.conversionImage));
            binding.textName.setText(chatMessage.conversionName);
            binding.textRecentMessage.setText(chatMessage.message);

            String currentUserId = preferenceManager.getString(Constants.KEY_USER_ID);
            // Show the unread count badge only if the last message was NOT from the current user
            if (chatMessage.unreadCount > 0 && chatMessage.lastMessageSenderId != null && !chatMessage.lastMessageSenderId.equals(currentUserId)) {
                binding.unreadCountBadge.setText(String.valueOf(chatMessage.unreadCount));
                binding.unreadCountBadge.setVisibility(View.VISIBLE);
            } else {
                binding.unreadCountBadge.setVisibility(View.GONE);
            }

            binding.getRoot().setOnClickListener(v -> {
                User user = new User();
                user.id = chatMessage.conversionId;
                user.name = chatMessage.conversionName;
                user.image = chatMessage.conversionImage;
                conversionListener.onConversationClicked(user);
            });
        }
    }

    private Bitmap getConversionImage(String encodedImage) {
        if (encodedImage == null) return null;
        byte[] bytes = Base64.decode(encodedImage, Base64.DEFAULT);
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
    }
}