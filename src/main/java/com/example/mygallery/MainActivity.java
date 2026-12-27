package com.example.mygallery;

import android.Manifest;
import android.content.ContentUris;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final String ALL = "All photos";
    private static final String FAVORITES = "Favourites";
    private int sort = 0;

    private final List<Photo> allPhotos = new ArrayList<>();
    private final List<Photo> shown = new ArrayList<>();
    private final List<String> albums = new ArrayList<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private String selectedAlbum = ALL;
    private PhotoAdapter adapter;
    private ArrayAdapter<String> albumAdapter;
    private Spinner spinner;

    private final ActivityResultLauncher<String[]> permissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {
                        if (hasPermission()) {
                            loadPhotos();
                        } else {
                            Toast.makeText(this, "Permission is needed to show photos",
                                    Toast.LENGTH_LONG).show();
                        }
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        RecyclerView recyclerView = findViewById(R.id.recyclerView);
        recyclerView.setLayoutManager(new GridLayoutManager(this, 3));
        adapter = new PhotoAdapter(this, shown);
        recyclerView.setAdapter(adapter);

        String album = getIntent().getStringExtra("album");
        if (album != null) selectedAlbum = album;

        Spinner sortSpinner = findViewById(R.id.sortSpinner);
        sortSpinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Newest", "Oldest", "Name"}));
        sortSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (sort == position) return;
                sort = position;
                if (hasPermission()) loadPhotos();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        spinner = findViewById(R.id.albumSpinner);
        albumAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, albums);
        spinner.setAdapter(albumAdapter);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedAlbum = albums.get(position);
                showAlbum();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        if (!hasPermission()) {
            permissionLauncher.launch(neededPermissions());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (hasPermission()) {
            loadPhotos();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }

    private String[] neededPermissions() {
        if (Build.VERSION.SDK_INT >= 34) {
            return new String[]{Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED};
        } else if (Build.VERSION.SDK_INT >= 33) {
            return new String[]{Manifest.permission.READ_MEDIA_IMAGES};
        }
        return new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
    }

    private boolean hasPermission() {
        for (String permission : neededPermissions()) {
            if (ContextCompat.checkSelfPermission(this, permission)
                    == PackageManager.PERMISSION_GRANTED) {
                return true;
            }
        }
        return false;
    }

    private void loadPhotos() {
        executor.execute(() -> {
            List<Photo> result = new ArrayList<>();
            TreeSet<String> names = new TreeSet<>();
            Uri collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
            String[] projection = {MediaStore.Images.Media._ID,
                    MediaStore.Images.Media.BUCKET_DISPLAY_NAME};
            String order = sort == 2
                    ? MediaStore.Images.Media.DISPLAY_NAME + " COLLATE NOCASE ASC"
                    : MediaStore.Images.Media.DATE_ADDED + (sort == 1 ? " ASC" : " DESC");

            try (Cursor cursor = getContentResolver()
                    .query(collection, projection, null, null, order)) {
                while (cursor != null && cursor.moveToNext()) {
                    Uri uri = ContentUris.withAppendedId(collection, cursor.getLong(0));
                    String album = cursor.getString(1);
                    if (album == null) album = "Other";
                    result.add(new Photo(uri, album));
                    names.add(album);
                }
            }

            runOnUiThread(() -> {
                allPhotos.clear();
                allPhotos.addAll(result);
                albums.clear();
                albums.add(ALL);
                albums.add(FAVORITES);
                albums.addAll(names);
                albumAdapter.notifyDataSetChanged();
                if (!albums.contains(selectedAlbum)) selectedAlbum = ALL;
                spinner.setSelection(albums.indexOf(selectedAlbum));
                showAlbum();
            });
        });
    }

    private void showAlbum() {
        shown.clear();
        for (Photo photo : allPhotos) {
            if (selectedAlbum.equals(ALL) || photo.album.equals(selectedAlbum)
                    || (selectedAlbum.equals(FAVORITES)
                    && Favorites.contains(this, photo.uri))) {
                shown.add(photo);
            }
        }
        adapter.notifyDataSetChanged();
    }
}