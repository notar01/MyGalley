package com.example.mygallery;

import android.app.PendingIntent;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager2.widget.ViewPager2;

import java.util.Collections;

public class FullImageActivity extends AppCompatActivity {

    private ViewPager2 pager;
    private PagerAdapter adapter;
    private Uri pendingDelete;

    private final ActivityResultLauncher<IntentSenderRequest> deleteLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartIntentSenderForResult(),
                    result -> {
                        if (result.getResultCode() == RESULT_OK) removeDeleted();
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (PhotoStore.current.isEmpty()) {
            finish();
            return;
        }
        setContentView(R.layout.activity_full_image);

        int position = getIntent().getIntExtra("position", 0);
        if (savedInstanceState != null) {
            position = savedInstanceState.getInt("position");
            pendingDelete = savedInstanceState.getParcelable("pending");
        }

        pager = findViewById(R.id.pager);
        adapter = new PagerAdapter();
        pager.setAdapter(adapter);
        pager.setCurrentItem(position, false);

        findViewById(R.id.shareButton).setOnClickListener(v -> share());
        findViewById(R.id.deleteButton).setOnClickListener(v -> delete());
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (pager != null) outState.putInt("position", pager.getCurrentItem());
        outState.putParcelable("pending", pendingDelete);
    }

    private void share() {
        Uri uri = PhotoStore.current.get(pager.getCurrentItem()).uri;
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.setClipData(ClipData.newRawUri("photo", uri));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(intent, "Share photo"));
    }

    private void delete() {
        if (Build.VERSION.SDK_INT < 30) {
            Toast.makeText(this, "Delete needs Android 11 or newer",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        pendingDelete = PhotoStore.current.get(pager.getCurrentItem()).uri;
        PendingIntent request = MediaStore.createDeleteRequest(
                getContentResolver(), Collections.singletonList(pendingDelete));
        deleteLauncher.launch(
                new IntentSenderRequest.Builder(request.getIntentSender()).build());
    }

    private void removeDeleted() {
        for (int i = 0; i < PhotoStore.current.size(); i++) {
            if (PhotoStore.current.get(i).uri.equals(pendingDelete)) {
                PhotoStore.current.remove(i);
                adapter.notifyItemRemoved(i);
                break;
            }
        }
        if (PhotoStore.current.isEmpty()) finish();
    }
}