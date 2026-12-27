package com.example.mygallery;

import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@RequiresApi(30)
public class TrashActivity extends AppCompatActivity {

    private final List<Uri> items = new ArrayList<>();
    private BaseAdapter adapter;

    private final ActivityResultLauncher<IntentSenderRequest> launcher =
            registerForActivityResult(
                    new ActivityResultContracts.StartIntentSenderForResult(),
                    result -> load());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle("Recently deleted");

        GridView grid = new GridView(this);
        grid.setNumColumns(3);
        grid.setFitsSystemWindows(true);
        adapter = new BaseAdapter() {
            @Override
            public int getCount() {
                return items.size();
            }

            @Override
            public Object getItem(int i) {
                return items.get(i);
            }

            @Override
            public long getItemId(int i) {
                return i;
            }

            @Override
            public View getView(int i, View old, ViewGroup parent) {
                ImageView image = (ImageView) old;
                if (image == null) {
                    image = new ImageView(TrashActivity.this);
                    int size = getResources().getDisplayMetrics().widthPixels / 3;
                    image.setLayoutParams(new GridView.LayoutParams(size, size));
                }
                Glide.with(image).load(items.get(i)).centerCrop().into(image);
                return image;
            }
        };
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((parent, view, i, id) -> choose(items.get(i)));
        setContentView(grid);
        load();
    }

    private void load() {
        items.clear();
        Uri base = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
        Bundle args = new Bundle();
        args.putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY);
        args.putString(ContentResolver.QUERY_ARG_SQL_SORT_ORDER,
                MediaStore.Images.Media.DATE_MODIFIED + " DESC");
        try (Cursor c = getContentResolver().query(base,
                new String[]{MediaStore.Images.Media._ID}, args, null)) {
            while (c != null && c.moveToNext()) {
                items.add(ContentUris.withAppendedId(base, c.getLong(0)));
            }
        }
        adapter.notifyDataSetChanged();
        if (items.isEmpty()) {
            Toast.makeText(this, "No deleted photos found", Toast.LENGTH_SHORT).show();
        }
    }

    private void choose(Uri uri) {
        new AlertDialog.Builder(this)
                .setTitle("Deleted photo")
                .setPositiveButton("Restore", (d, w) -> launch(MediaStore.createTrashRequest(
                        getContentResolver(), Collections.singletonList(uri), false)))
                .setNegativeButton("Delete forever", (d, w) -> launch(
                        MediaStore.createDeleteRequest(
                                getContentResolver(), Collections.singletonList(uri))))
                .setNeutralButton("Cancel", null)
                .show();
    }

    private void launch(PendingIntent request) {
        launcher.launch(
                new IntentSenderRequest.Builder(request.getIntentSender()).build());
    }
}