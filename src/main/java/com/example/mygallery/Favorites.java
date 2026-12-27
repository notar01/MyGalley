package com.example.mygallery;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import java.util.HashSet;
import java.util.Set;

// Saves favourite photos on the phone
public class Favorites {
    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("favorites", Context.MODE_PRIVATE);
    }

    static boolean contains(Context context, Uri uri) {
        return prefs(context).getBoolean(uri.toString(), false);
    }

    static boolean toggle(Context context, Uri uri) {
        boolean add = !contains(context, uri);
        if (add) prefs(context).edit().putBoolean(uri.toString(), true).apply();
        else prefs(context).edit().remove(uri.toString()).apply();
        return add;
    }
}