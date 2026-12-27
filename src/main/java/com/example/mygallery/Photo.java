package com.example.mygallery;

import android.net.Uri;

public class Photo {
    final Uri uri;
    final String album;

    Photo(Uri uri, String album) {
        this.uri = uri;
        this.album = album;
    }
}