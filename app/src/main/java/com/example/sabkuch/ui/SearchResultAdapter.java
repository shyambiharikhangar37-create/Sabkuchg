package com.example.sabkuch.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.sabkuch.R;
import com.example.sabkuch.model.CategoryItem;
import com.example.sabkuch.model.VideoItem;

import java.util.ArrayList;
import java.util.List;

public class SearchResultAdapter extends RecyclerView.Adapter<SearchResultAdapter.ViewHolder> {

    public interface OnResultClickListener {
        void onResultClick(VideoItem video);
    }

    private final List<VideoItem> items = new ArrayList<>();
    private final OnResultClickListener listener;

    public SearchResultAdapter(OnResultClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<VideoItem> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_search_result, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        VideoItem item = items.get(position);
        holder.title.setText(item.title);
        holder.desc.setText(item.desc);
        holder.category.setText(CategoryItem.getDisplayName(item.category));
        holder.itemView.setOnClickListener(v -> listener.onResultClick(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView desc;
        final TextView category;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.searchItemTitle);
            desc = itemView.findViewById(R.id.searchItemDesc);
            category = itemView.findViewById(R.id.searchItemCategory);
        }
    }
}
