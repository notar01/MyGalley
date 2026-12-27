package com.example.mygallery;

import android.app.PendingIntent;
import android.content.ClipData;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.format.DateFormat;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager2.widget.ViewPager2;

import java.io.File;
import java.util.Collections;

public class FullImageActivity extends AppCompatActivity {

    private ViewPager2 pager;
    private PagerAdapter adapter;
    private Uri pending;
    private String hiddenCopy; // set while a photo is being hidden
    private boolean playing;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable nextPhoto = new Runnable() {
        @Override
        public void run() {
            if (PhotoStore.current.isEmpty()) return;
            pager.setCurrentItem((pager.getCurrentItem() + 1) % PhotoStore.current.size());
            handler.postDelayed(this, 3000);
        }
    };

    private final ActivityResultLauncher<IntentSenderRequest> launcher =
            registerForActivityResult(
                    new ActivityResultContracts.StartIntentSenderForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK) {
                            removePending();
                        } else if (hiddenCopy != null) {
                            new File(hiddenCopy).delete(); // hiding was cancelled
                        }
                        hiddenCopy = null;
                    });

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (PhotoStore.current.isEmpty()) {
            finish();
            return;
        }
        setContentView(R.layout.activity_full_image);

        int position = getIntent().getIntExtra("position", 0);
        if (state != null) {
            position = state.getInt("position");
            pending = state.getParcelable("pending");
            hiddenCopy = state.getString("hidden");
        }

        pager = findViewById(R.id.pager);
        adapter = new PagerAdapter();
        pager.setAdapter(adapter);
        pager.setCurrentItem(position, false);
        pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int page) {
                updateBars();
            }
        });

        findViewById(R.id.shareButton).setOnClickListener(v -> share());
        findViewById(R.id.deleteButton).setOnClickListener(v -> delete());
        findViewById(R.id.hideButton).setOnClickListener(v -> hide());
        findViewById(R.id.favoriteButton).setOnClickListener(v -> {
            Favorites.toggle(this, currentUri());
            updateBars();
        });
        findViewById(R.id.moreButton).setOnClickListener(v -> {
            PopupMenu menu = new PopupMenu(this, v);
            menu.getMenu().add("Info");
            menu.getMenu().add("Set as");
            menu.getMenu().add(playing ? "Stop slideshow" : "Slideshow");
            menu.setOnMenuItemClickListener(item -> {
                String title = item.getTitle().toString();
                if (title.equals("Info")) PhotoActions.showDetails(this, currentUri());
                else if (title.equals("Set as")) PhotoActions.setWallpaper(this, currentUri());
                else {
                    playing = !playing;
                    handler.removeCallbacks(nextPhoto);
                    if (playing) handler.postDelayed(nextPhoto, 3000);
                }
                return true;
            });
            menu.show();
        });
        updateBars();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (pager != null) out.putInt("position", pager.getCurrentItem());
        out.putParcelable("pending", pending);
        out.putString("hidden", hiddenCopy);
    }

    @Override
    protected void onPause() {
        super.onPause();
        playing = false;
        handler.removeCallbacks(nextPhoto);
    }

    private Uri currentUri() {
        return PhotoStore.current.get(pager.getCurrentItem()).uri;
    }

    private void updateBars() {
        ImageButton heart = findViewById(R.id.favoriteButton);
        heart.setColorFilter(Favorites.contains(this, currentUri()) ? Color.RED : Color.WHITE);
        TextView date = findViewById(R.id.dateText);
        try (Cursor c = getContentResolver().query(currentUri(),
                new String[]{MediaStore.Images.Media.DATE_ADDED}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                date.setText(DateFormat.format("MMMM d  HH:mm", c.getLong(0) * 1000));
            }
        }
    }

    private void share() {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_STREAM, currentUri());
        intent.setClipData(ClipData.newRawUri("photo", currentUri()));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(intent, "Share photo"));
    }

    private void delete() {
        if (Build.VERSION.SDK_INT < 30) return;
        pending = currentUri();
        ask(MediaStore.createTrashRequest(
                getContentResolver(), Collections.singletonList(pending), true));
    }

    // Copy into private storage first, then ask to remove the original
    private void hide() {
        if (Build.VERSION.SDK_INT < 30) return;
        if (!HiddenActivity.hasPin(this)) {
            Toast.makeText(this, "First open Hidden and set a PIN", Toast.LENGTH_LONG).show();
            return;
        }
        pending = currentUri();
        File copy = HiddenActivity.copyToHidden(this, pending);
        if (copy == null) {
            Toast.makeText(this, "Could not hide this photo", Toast.LENGTH_SHORT).show();
            return;
        }
        hiddenCopy = copy.getPath();
        ask(MediaStore.createDeleteRequest(
                getContentResolver(), Collections.singletonList(pending)));
    }

    private void ask(PendingIntent request) {
        launcher.launch(new IntentSenderRequest.Builder(request.getIntentSender()).build());
    }

    private void removePending() {
        for (int i = 0; i < PhotoStore.current.size(); i++) {
            if (PhotoStore.current.get(i).uri.equals(pending)) {
                PhotoStore.current.remove(i);
                adapter.notifyItemRemoved(i);
                break;
            }
        }
        if (PhotoStore.current.isEmpty()) finish();
        else pager.post(this::updateBars);
    }
}
