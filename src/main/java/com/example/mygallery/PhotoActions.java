package com.example.mygallery;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;
import android.text.format.DateFormat;
import android.text.format.Formatter;

public class PhotoActions {

    static void showDetails(Activity activity, Uri uri) {
        String[] columns = {MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.SIZE, MediaStore.Images.Media.WIDTH,
                MediaStore.Images.Media.HEIGHT, MediaStore.Images.Media.DATE_ADDED,
                MediaStore.Images.Media.BUCKET_DISPLAY_NAME};
        try (Cursor c = activity.getContentResolver().query(uri, columns, null, null, null)) {
            if (c == null || !c.moveToFirst()) return;
            String text = "Name: " + c.getString(0)
                    + "\nSize: " + Formatter.formatFileSize(activity, c.getLong(1))
                    + "\nResolution: " + c.getInt(2) + " × " + c.getInt(3)
                    + "\nAdded: " + DateFormat.format("dd MMM yyyy, hh:mm a", c.getLong(4) * 1000)
                    + "\nAlbum: " + c.getString(5);
            new AlertDialog.Builder(activity)
                    .setTitle("Photo details")
                    .setMessage(text)
                    .setPositiveButton("OK", null)
                    .show();
        }
    }

    static void setWallpaper(Activity activity, Uri uri) {
        Intent intent = new Intent(Intent.ACTION_ATTACH_DATA);
        intent.setDataAndType(uri, "image/*");
        intent.putExtra("mimeType", "image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        activity.startActivity(Intent.createChooser(intent, "Set as"));
    }
}