package com.example.mygallery;

import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.MimeTypeMap;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;

public class HiddenActivity extends AppCompatActivity {

    private final List<File> files = new ArrayList<>();
    private BaseAdapter adapter;

    static boolean hasPin(Context c) {
        return c.getSharedPreferences("lock", MODE_PRIVATE).contains("pin");
    }

    private static File folder(Context c) {
        File dir = new File(c.getFilesDir(), "hidden");
        dir.mkdirs();
        return dir;
    }

    private static void copy(InputStream in, OutputStream out) throws IOException {
        if (in == null || out == null) throw new IOException("Cannot open file");
        byte[] buffer = new byte[8192];
        int n;
        while ((n = in.read(buffer)) > 0) out.write(buffer, 0, n);
    }

    static File copyToHidden(Context c, Uri uri) {
        String name = "photo.jpg";
        try (Cursor cursor = c.getContentResolver().query(uri,
                new String[]{MediaStore.Images.Media.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) name = cursor.getString(0);
        }
        File file = new File(folder(c), System.currentTimeMillis() + "_" + name);
        try (InputStream in = c.getContentResolver().openInputStream(uri);
             OutputStream out = new java.io.FileOutputStream(file)) {
            copy(in, out);
        } catch (IOException e) {
            file.delete();
            return null;
        }
        return file;
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setTitle("Hidden");
        GridView grid = new GridView(this);
        grid.setNumColumns(3);
        grid.setFitsSystemWindows(true);
        adapter = new BaseAdapter() {
            public int getCount() { return files.size(); }
            public Object getItem(int i) { return files.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View old, ViewGroup parent) {
                ImageView image = old == null
                        ? new ImageView(HiddenActivity.this) : (ImageView) old;
                int size = getResources().getDisplayMetrics().widthPixels / 3;
                image.setLayoutParams(new GridView.LayoutParams(size, size));
                Glide.with(image).load(files.get(i)).centerCrop().into(image);
                return image;
            }
        };
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, i, id) -> choose(files.get(i)));
        setContentView(grid);
        askPin();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!isChangingConfigurations()) finish(); // lock again on leaving
    }

    private String hash(String pin) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256")
                    .digest(pin.getBytes(StandardCharsets.UTF_8));
            return new java.math.BigInteger(1, bytes).toString(16);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private void askPin() {
        boolean first = !hasPin(this);
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        new AlertDialog.Builder(this)
                .setTitle(first ? "Create a PIN (4+ digits)" : "Enter PIN")
                .setView(input)
                .setCancelable(false)
                .setPositiveButton("OK", (d, w) -> {
                    String pin = input.getText().toString();
                    String saved = getSharedPreferences("lock", MODE_PRIVATE)
                            .getString("pin", null);
                    if (first && pin.length() >= 4) {
                        getSharedPreferences("lock", MODE_PRIVATE).edit()
                                .putString("pin", hash(pin)).apply();
                        load();
                    } else if (!first && hash(pin).equals(saved)) {
                        load();
                    } else {
                        Toast.makeText(this, "Wrong or too short PIN",
                                Toast.LENGTH_SHORT).show();
                        finish();
                    }
                })
                .setNegativeButton("Cancel", (d, w) -> finish())
                .show();
    }

    private void load() {
        files.clear();
        File[] found = folder(this).listFiles();
        if (found != null) java.util.Collections.addAll(files, found);
        adapter.notifyDataSetChanged();
    }

    private void choose(File file) {
        new AlertDialog.Builder(this)
                .setTitle("Hidden photo")
                .setPositiveButton("Unhide", (d, w) -> unhide(file))
                .setNegativeButton("Delete forever", (d, w) -> {
                    file.delete();
                    load();
                })
                .setNeutralButton("Cancel", null)
                .show();
    }

    private void unhide(File file) {
        String name = file.getName().substring(file.getName().indexOf('_') + 1);
        String type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                name.substring(name.lastIndexOf('.') + 1).toLowerCase());
        ContentValues values = new ContentValues();
        values.put(MediaStore.Images.Media.DISPLAY_NAME, name);
        values.put(MediaStore.Images.Media.MIME_TYPE, type == null ? "image/jpeg" : type);
        values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Restored");
        Uri uri = getContentResolver().insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
        if (uri == null) return;
        try (InputStream in = new FileInputStream(file);
             OutputStream out = getContentResolver().openOutputStream(uri)) {
            copy(in, out);
        } catch (IOException e) {
            getContentResolver().delete(uri, null, null);
            Toast.makeText(this, "Unhide failed", Toast.LENGTH_SHORT).show();
            return;
        }
        file.delete();
        load();
    }
}
