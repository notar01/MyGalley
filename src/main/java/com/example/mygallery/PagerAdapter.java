package com.example.mygallery;

import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.github.chrisbanes.photoview.PhotoView;

public class PagerAdapter extends RecyclerView.Adapter<PagerAdapter.PageHolder> {

    static class PageHolder extends RecyclerView.ViewHolder {
        PageHolder(PhotoView view) {
            super(view);
        }
    }

    @NonNull
    @Override
    public PageHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        PhotoView view = new PhotoView(parent.getContext());
        view.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return new PageHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PageHolder holder, int position) {
        PhotoView view = (PhotoView) holder.itemView;
        Glide.with(view).load(PhotoStore.current.get(position).uri).into(view);
    }

    @Override
    public int getItemCount() {
        return PhotoStore.current.size();
    }
}