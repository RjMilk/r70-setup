package com.r70.launcher;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentUris;
import android.content.Intent;
import android.content.IntentSender;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Call recordings saved by the MediaTek recorder (folder PhoneRecord), newest first. */
public class RecordingsActivity extends Activity {
    private static final int REQ_PERM = 1;
    private static final int REQ_DELETE = 2;

    private static final class Rec {
        final Uri uri; final String name; final long date; final long durationMs; final String mime;
        Rec(Uri uri, String name, long date, long durationMs, String mime) {
            this.uri = uri; this.name = name; this.date = date; this.durationMs = durationMs; this.mime = mime;
        }
    }

    private final List<Rec> recs = new ArrayList<>();
    private ListView list;
    private TextView empty;
    private BaseAdapter adapter;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.addView(Ui.header(this, "Записи звонков"));

        empty = new TextView(this);
        empty.setTextColor(Ui.TEXT_3);
        empty.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), 0);
        root.addView(empty);

        list = new ListView(this);
        list.setDivider(null);
        list.setSelector(Ui.pill(this));
        list.setVerticalScrollBarEnabled(false);
        list.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        adapter = new Adapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> play(recs.get(pos)));
        list.setOnItemLongClickListener((p, v, pos, id) -> { options(recs.get(pos)); return true; });
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(Ui.softKeys(this, "Опции", "Слушать", "Назад"));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.READ_MEDIA_AUDIO}, REQ_PERM);
            empty.setText("Нужно разрешение на доступ к аудио");
            return;
        }
        load();
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        if (req == REQ_PERM && res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) load();
    }

    private void load() {
        recs.clear();
        Uri base = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        String[] proj = {MediaStore.Audio.Media._ID, MediaStore.Audio.Media.DISPLAY_NAME,
                MediaStore.Audio.Media.DATE_ADDED, MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.MIME_TYPE};
        String sel = MediaStore.Audio.Media.RELATIVE_PATH + " LIKE ? OR "
                + MediaStore.Audio.Media.RELATIVE_PATH + " LIKE ?";
        String[] args = {"PhoneRecord%", "%/PhoneRecord%"};
        try (Cursor c = getContentResolver().query(base, proj, sel, args,
                MediaStore.Audio.Media.DATE_ADDED + " DESC")) {
            while (c != null && c.moveToNext()) {
                long id = c.getLong(0);
                String name = c.getString(1);
                int dot = name == null ? -1 : name.lastIndexOf('.');
                if (dot > 0) name = name.substring(0, dot);
                recs.add(new Rec(ContentUris.withAppendedId(base, id), name, c.getLong(2) * 1000L,
                        c.getLong(3), c.getString(4)));
            }
        } catch (RuntimeException ignored) {
            // MediaStore unavailable: show the empty state.
        }
        adapter.notifyDataSetChanged();
        empty.setText(recs.isEmpty() ? "Записей пока нет. Во время звонка нажми «Запись» в меню звонка." : "");
        empty.setVisibility(recs.isEmpty() ? View.VISIBLE : View.GONE);
        list.requestFocus();
    }

    private void play(Rec r) {
        Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(r.uri, r.mime != null ? r.mime : "audio/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(i);
        } catch (RuntimeException e) {
            Toast.makeText(this, "Нет проигрывателя", Toast.LENGTH_SHORT).show();
        }
    }

    private void options(Rec r) {
        if (r == null) return;
        new AlertDialog.Builder(this)
                .setTitle(r.name)
                .setItems(new String[]{"Поделиться", "Удалить"}, (d, w) -> {
                    if (w == 0) {
                        Intent s = new Intent(Intent.ACTION_SEND).setType(r.mime != null ? r.mime : "audio/*")
                                .putExtra(Intent.EXTRA_STREAM, r.uri)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(Intent.createChooser(s, "Поделиться записью"));
                    } else {
                        try {
                            IntentSender is = MediaStore.createDeleteRequest(getContentResolver(),
                                    Collections.singletonList(r.uri)).getIntentSender();
                            startIntentSenderForResult(is, REQ_DELETE, null, 0, 0, 0);
                        } catch (Exception e) {
                            Toast.makeText(this, "Не удалось удалить", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .show();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            int p = list.getSelectedItemPosition();
            if (p >= 0 && p < recs.size()) options(recs.get(p));
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            finish();
            Ui.noAnim(this);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private static String duration(long ms) {
        long s = ms / 1000;
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60);
    }

    private final class Adapter extends BaseAdapter {
        private final SimpleDateFormat fmt = new SimpleDateFormat("d MMM, HH:mm", new Locale("ru"));
        @Override public int getCount() { return recs.size(); }
        @Override public Object getItem(int p) { return recs.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int pos, View v, ViewGroup parent) {
            if (v == null) {
                v = Ui.row(RecordingsActivity.this, false, true);
                v.setFocusable(false);
                v.setClickable(false);
                v.setBackground(null);
            }
            Rec r = recs.get(pos);
            ((TextView) v.findViewById(Ui.R_TITLE)).setText(r.name);
            ((TextView) v.findViewById(Ui.R_SUB)).setText(fmt.format(new Date(r.date)) + "  ·  " + duration(r.durationMs));
            return v;
        }
    }
}
