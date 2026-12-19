package id.adovai.launcher;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class MainActivity extends Activity {

    private static class AppItem {
        String label;
        String pkg;
        Drawable icon;
        Intent intent;
    }

    private FrameLayout root;
    private GridView grid;
    private LinearLayout panel;
    private LinearLayout toko;
    private AppAdapter adapter;
    private final List<AppItem> apps = new ArrayList<AppItem>();
    private float downY;

    private TextView infoBatere;
    private TextView tileSenter;
    private TextView tileWifi;
    private SeekBar seekTerang;
    private SeekBar seekVol;
    private AudioManager audio;
    private CameraManager kamera;
    private String idSenter;
    private boolean senterNyala = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        audio = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        siapSenter();

        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.setFitsSystemWindows(true);

        LinearLayout isi = new LinearLayout(this);
        isi.setOrientation(LinearLayout.VERTICAL);
        isi.setPadding(dp(16), dp(8), dp(16), 0);

        TextClock jam = new TextClock(this);
        jam.setFormat24Hour("HH:mm");
        jam.setFormat12Hour("HH:mm");
        jam.setTextSize(TypedValue.COMPLEX_UNIT_SP, 40);
        jam.setTextColor(Color.WHITE);
        jam.setTypeface(Typeface.DEFAULT_BOLD);
        isi.addView(jam);
        TextClock tanggal = new TextClock(this);
        tanggal.setFormat24Hour("EEEE, d MMMM yyyy");
        tanggal.setFormat12Hour("EEEE, d MMMM yyyy");
        tanggal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tanggal.setTextColor(0xFF8E8E93);
        isi.addView(tanggal);
        isi.addView(teks("AdovaiOS. Tarik dari atas untuk panel kontrol.", 12, 0xFF8E8E93, false));

        grid = new GridView(this);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(dp(96));
        grid.setVerticalSpacing(dp(12));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setPadding(0, dp(16), 0, dp(16));
        grid.setClipToPadding(false);
        adapter = new AppAdapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int pos, long id) {
                try {
                    startActivity(apps.get(pos).intent);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Tidak bisa membuka aplikasi", Toast.LENGTH_SHORT).show();
                }
            }
        });
        grid.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int pos, long id) {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + apps.get(pos).pkg));
                try {
                    startActivity(i);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Tidak bisa membuka info aplikasi", Toast.LENGTH_SHORT).show();
                }
                return true;
            }
        });
        isi.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(isi, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        panel = buatPanel();
        panel.setVisibility(View.GONE);
        root.addView(panel, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        toko = buatToko();
        toko.setVisibility(View.GONE);
        root.addView(toko, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        muatApp();
        if (panelTerbuka()) segarkanPanel();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        tutupPanel();
        tutupToko();
        grid.smoothScrollToPosition(0);
    }

    @Override
    public void onBackPressed() {
        if (toko.getVisibility() == View.VISIBLE) {
            tutupToko();
        } else if (panelTerbuka()) {
            tutupPanel();
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        int a = ev.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            downY = ev.getY();
        } else if (a == MotionEvent.ACTION_UP) {
            float dy = ev.getY() - downY;
            if (!panelTerbuka() && toko.getVisibility() != View.VISIBLE && downY < dp(100) && dy > dp(80)) {
                bukaPanel();
            } else if (panelTerbuka() && dy < -dp(80)) {
                tutupPanel();
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    private void muatApp() {
        PackageManager pm = getPackageManager();
        Intent utama = new Intent(Intent.ACTION_MAIN);
        utama.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> daftar = pm.queryIntentActivities(utama, 0);
        apps.clear();
        for (ResolveInfo ri : daftar) {
            String paket = ri.activityInfo.packageName;
            if (paket.equals(getPackageName())) continue;
            AppItem a = new AppItem();
            a.label = String.valueOf(ri.loadLabel(pm));
            a.pkg = paket;
            a.icon = ri.loadIcon(pm);
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            i.setClassName(paket, ri.activityInfo.name);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            a.intent = i;
            apps.add(a);
        }
        Collections.sort(apps, new Comparator<AppItem>() {
            @Override
            public int compare(AppItem x, AppItem y) {
                return x.label.compareToIgnoreCase(y.label);
            }
        });
        adapter.notifyDataSetChanged();
    }

    private void siapSenter() {
        try {
            kamera = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            String[] ids = kamera.getCameraIdList();
            for (String id : ids) {
                CameraCharacteristics c = kamera.getCameraCharacteristics(id);
                Boolean ada = c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (ada != null && ada.booleanValue()) {
                    idSenter = id;
                    break;
                }
            }
        } catch (Exception e) {
            idSenter = null;
        }
    }

    private void ubahSenter() {
        if (idSenter == null) {
            Toast.makeText(this, "Perangkat ini tidak punya lampu senter", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            senterNyala = !senterNyala;
            kamera.setTorchMode(idSenter, senterNyala);
        } catch (Exception e) {
            senterNyala = !senterNyala;
            Toast.makeText(this, "Senter tidak bisa dinyalakan", Toast.LENGTH_SHORT).show();
        }
        segarkanPanel();
    }

    private String infoBaterai() {
        Intent b = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (b == null) return "Baterai: ?";
        int level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int skala = b.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        int status = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        boolean mengisi = status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL;
        int persen = (level >= 0 && skala > 0) ? (level * 100 / skala) : -1;
        return "Baterai " + (persen >= 0 ? persen + "%" : "?") + (mengisi ? " (mengisi)" : "");
    }

    private boolean wifiAktif() {
        try {
            WifiManager w = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            return w != null && w.isWifiEnabled();
        } catch (Exception e) {
            return false;
        }
    }

    private void izinUbahPengaturan() {
        Toast.makeText(this, "Izinkan AdovaiOS mengubah pengaturan sistem", Toast.LENGTH_LONG).show();
        try {
            Intent i = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName()));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "Tidak bisa membuka pengaturan izin", Toast.LENGTH_SHORT).show();
        }
    }

    private void segarkanPanel() {
        infoBatere.setText(infoBaterai());
        tileWifi.setText(wifiAktif() ? "Wi-Fi: aktif" : "Wi-Fi: mati");
        warnaTile(tileWifi, wifiAktif());
        tileSenter.setText(senterNyala ? "Senter: nyala" : "Senter: mati");
        warnaTile(tileSenter, senterNyala);
        try {
            int terang = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128);
            seekTerang.setProgress(terang);
        } catch (Exception e) {
            seekTerang.setProgress(128);
        }
        seekVol.setMax(audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        seekVol.setProgress(audio.getStreamVolume(AudioManager.STREAM_MUSIC));
    }

    private LinearLayout buatPanel() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setBackgroundColor(0xFF111114);
        p.setPadding(dp(16), dp(24), dp(16), dp(16));
        p.setClickable(true);
        p.addView(teks("Panel kontrol", 18, Color.WHITE, true));
        infoBatere = teks("Baterai", 14, 0xFF8E8E93, false);
        p.addView(infoBatere);

        p.addView(teks("Kecerahan", 13, Color.WHITE, false));
        seekTerang = new SeekBar(this);
        seekTerang.setMax(255);
        seekTerang.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int nilai, boolean dariPengguna) {
                if (!dariPengguna) return;
                if (!Settings.System.canWrite(MainActivity.this)) {
                    izinUbahPengaturan();
                    return;
                }
                try {
                    Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE,
                            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
                    Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, Math.max(5, nilai));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Kecerahan tidak bisa diubah", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        p.addView(seekTerang);

        p.addView(teks("Volume media", 13, Color.WHITE, false));
        seekVol = new SeekBar(this);
        seekVol.setMax(audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        seekVol.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar s, int nilai, boolean dariPengguna) {
                if (dariPengguna) audio.setStreamVolume(AudioManager.STREAM_MUSIC, nilai, 0);
            }

            @Override
            public void onStartTrackingTouch(SeekBar s) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
            }
        });
        p.addView(seekVol);

        Intent wifi;
        if (Build.VERSION.SDK_INT >= 29) {
            wifi = new Intent("android.settings.panel.action.INTERNET_CONNECTIVITY");
        } else {
            wifi = new Intent(Settings.ACTION_WIFI_SETTINGS);
        }
        Intent pesan = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING);

        tileSenter = tile("Senter", new Runnable() {
            @Override
            public void run() {
                ubahSenter();
            }
        });
        tileWifi = tile("Wi-Fi", mulai(wifi));

        p.addView(baris(tileSenter, tileWifi));
        p.addView(baris(
                tile("Bluetooth", mulai(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS))),
                tile("Kamera", mulai(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)))));
        p.addView(baris(
                tile("Pesan", mulai(pesan)),
                tile("Pengaturan", mulai(new Intent(Settings.ACTION_SETTINGS)))));
        p.addView(baris(
                tile("Toko AdovaiOS", new Runnable() {
                    @Override
                    public void run() {
                        tutupPanel();
                        toko.setVisibility(View.VISIBLE);
                    }
                }),
                tile("Tutup", new Runnable() {
                    @Override
                    public void run() {
                        tutupPanel();
                    }
                })));
        p.addView(teks("Tarik ke atas atau tekan Kembali untuk menutup.", 12, 0xFF8E8E93, false));
        return p;
    }

    private LinearLayout buatToko() {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setBackgroundColor(Color.BLACK);
        t.setPadding(dp(16), dp(32), dp(16), dp(16));
        t.setClickable(true);
        t.addView(teks("Toko AdovaiOS", 22, Color.WHITE, true));
        t.addView(teks("Aplikasi resmi, dipasang lewat Play Store.", 13, 0xFF8E8E93, false));
        t.addView(itemToko("Play Store", "com.android.vending"));
        t.addView(itemToko("YouTube", "com.google.android.youtube"));
        t.addView(itemToko("Chrome", "com.android.chrome"));
        t.addView(itemToko("Firefox", "org.mozilla.firefox"));
        TextView kembali = tile("Kembali", new Runnable() {
            @Override
            public void run() {
                tutupToko();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56));
        lp.setMargins(0, dp(24), 0, 0);
        kembali.setLayoutParams(lp);
        t.addView(kembali);
        return t;
    }

    private View itemToko(String nama, final String paket) {
        TextView t = tile(nama, new Runnable() {
            @Override
            public void run() {
                bukaDiPlayStore(paket);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56));
        lp.setMargins(0, dp(10), 0, 0);
        t.setLayoutParams(lp);
        return t;
    }

    private void bukaDiPlayStore(String paket) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + paket)));
        } catch (Exception e) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=" + paket)));
            } catch (Exception e2) {
                Toast.makeText(this, "Tidak bisa membuka Play Store", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private Runnable mulai(final Intent i) {
        return new Runnable() {
            @Override
            public void run() {
                try {
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                    tutupPanel();
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Tidak bisa dibuka di perangkat ini", Toast.LENGTH_SHORT).show();
                }
            }
        };
    }

    private LinearLayout baris(View a, View b) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, dp(64), 1f);
        lp1.setMargins(dp(4), dp(6), dp(4), dp(6));
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, dp(64), 1f);
        lp2.setMargins(dp(4), dp(6), dp(4), dp(6));
        r.addView(a, lp1);
        r.addView(b, lp2);
        return r;
    }

    private void warnaTile(TextView t, boolean aktif) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(aktif ? 0xFF0A84FF : 0xFF1C1C1E);
        g.setCornerRadius(dp(16));
        g.setStroke(dp(1), 0xFF3A3A3C);
        t.setBackground(g);
    }

    private TextView tile(String label, final Runnable aksi) {
        TextView t = teks(label, 16, Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        warnaTile(t, false);
        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                aksi.run();
            }
        });
        return t;
    }

    private TextView teks(String s, int sp, int warna, boolean tebal) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(warna);
        if (tebal) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private boolean panelTerbuka() {
        return panel.getVisibility() == View.VISIBLE;
    }

    private void bukaPanel() {
        segarkanPanel();
        panel.setVisibility(View.VISIBLE);
        panel.setTranslationY(-dp(40));
        panel.animate().translationY(0).setDuration(150).start();
    }

    private void tutupPanel() {
        panel.setVisibility(View.GONE);
    }

    private void tutupToko() {
        toko.setVisibility(View.GONE);
    }

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private class AppAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return apps.size();
        }

        @Override
        public Object getItem(int position) {
            return apps.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView;
            if (v == null) {
                LinearLayout sel = new LinearLayout(MainActivity.this);
                sel.setOrientation(LinearLayout.VERTICAL);
                sel.setGravity(Gravity.CENTER_HORIZONTAL);
                ImageView ik = new ImageView(MainActivity.this);
                sel.addView(ik, new LinearLayout.LayoutParams(dp(56), dp(56)));
                TextView tk = teks("", 12, Color.WHITE, false);
                tk.setSingleLine(true);
                tk.setGravity(Gravity.CENTER);
                tk.setEllipsize(TextUtils.TruncateAt.END);
                sel.addView(tk, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                sel.setTag(new View[]{ik, tk});
                v = sel;
            }
            View[] w = (View[]) v.getTag();
            AppItem a = apps.get(position);
            ((ImageView) w[0]).setImageDrawable(a.icon);
            ((TextView) w[1]).setText(a.label);
            return v;
        }
    }
}
