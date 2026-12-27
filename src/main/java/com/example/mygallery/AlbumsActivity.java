package com.example.mygallery;

import android.Manifest;
import android.content.ContentUris;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.bitmap.CenterCrop;
import com.bumptech.glide.load.resource.bitmap.RoundedCorners;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AlbumsActivity extends AppCompatActivity {

    static class Album {
        String name;
        Uri cover;
        int count;
    }

    private final List<Album> albums = new ArrayList<>();
    private RecyclerView list;

    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> load());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_albums);

        list = findViewById(R.id.albumList);
        GridLayoutManager grid = new GridLayoutManager(this, 6);
        // First 4 albums are large (2 per row), the rest small (3 per row)
        grid.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                return position < 4 ? 3 : 2;
            }
        });
        list.setLayoutManager(grid);
        list.setAdapter(new AlbumAdapter());

        findViewById(R.id.trashButton).setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= 30) {
                startActivity(new Intent(this, TrashActivity.class));
            }
        });
        findViewById(R.id.hiddenButton).setOnClickListener(v ->
                startActivity(new Intent(this, HiddenActivity.class)));
        if (!allowed()) permissionLauncher.launch(permissions());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (allowed()) load();
    }

    private String[] permissions() {
        if (Build.VERSION.SDK_INT >= 34) {
            return new String[]{Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED};
        }
        if (Build.VERSION.SDK_INT >= 33) {
            return new String[]{Manifest.permission.READ_MEDIA_IMAGES};
        }
        return new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
    }

    private boolean allowed() {
        for (String p : permissions()) {
            if (checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED) return true;
        }
        return false;
    }

    private void load() {
        new Thread(() -> {
            Map<String, Album> map = new LinkedHashMap<>();
            Uri base = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
            String[] columns = {MediaStore.Images.Media._ID,
                    MediaStore.Images.Media.BUCKET_DISPLAY_NAME};
            try (Cursor c = getContentResolver().query(base, columns, null, null,
                    MediaStore.Images.Media.DATE_ADDED + " DESC")) {
                while (c != null && c.moveToNext()) {
                    String name = c.getString(1) == null ? "Other" : c.getString(1);
                    Album album = map.get(name);
                    if (album == null) {
                        album = new Album();
                        album.name = name;
                        album.cover = ContentUris.withAppendedId(base, c.getLong(0));
                        map.put(name, album);
                    }
                    album.count++;
                }
            }
            List<Album> result = new ArrayList<>(map.values());
            result.sort((a, b) -> rank(a) != rank(b) ? rank(a) - rank(b) : b.count - a.count);
            runOnUiThread(() -> {
                albums.clear();
                albums.addAll(result);
                list.getAdapter().notifyDataSetChanged();
            });
        }).start();
    }

    private int rank(Album a) {
        if (a.name.equals("Camera")) return 0;
        if (a.name.equals("Screenshots")) return 1;
        return 2;
    }

    class AlbumAdapter extends RecyclerView.Adapter<AlbumAdapter.Holder> {
        class Holder extends RecyclerView.ViewHolder {
            Holder(View v) {
                super(v);
            }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            return new Holder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_album, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            Album album = albums.get(position);
            float dp = getResources().getDisplayMetrics().density;
            h.itemView.getLayoutParams().height = (int) ((position < 4 ? 190 : 125) * dp);
            h.itemView.requestLayout();

            ((TextView) h.itemView.findViewById(R.id.albumName))
                    .setText(album.name + "\n" + album.count);
            ImageView cover = h.itemView.findViewById(R.id.cover);
            Glide.with(cover).load(album.cover)
                    .transform(new CenterCrop(), new RoundedCorners((int) (18 * dp)))
                    .into(cover);

            h.itemView.setOnClickListener(v -> startActivity(
                    new Intent(AlbumsActivity.this, MainActivity.class)
                            .putExtra("album", album.name)));
        }

        @Override
        public int getItemCount() {
            return albums.size();
        }
    }
}
