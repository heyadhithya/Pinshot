package com.framilton.pinshot;

import static android.Manifest.permission.*;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.hardware.*;
import android.hardware.Camera;
import android.location.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

@SuppressWarnings("deprecation")
public class Main extends Activity
    implements LocationListener, SurfaceHolder.Callback, SensorEventListener {
  Camera cam;
  int cameraId, tilt;
  float magnetic = -1;
  OrientationEventListener orientation;
  Movie movie = new Movie();
  Scanner scanner = new Scanner();
  TextView reportTab;

  boolean flag(String key) {
    return prefs.getBoolean(key, false);
  }

  int opt(String key, int def) {
    return prefs.getInt(key, def);
  }

  boolean hindi() {
    return opt("language", 0) == 1;
  }

  String tr(String en, String hi) {
    return hindi() ? hi : en;
  }

  int angle() {
    int lock = opt("orientation", 0);
    int offset = lock == 0 ? tilt : lock == 1 ? 0 : 270;
    return (rotation + (front ? -offset : offset) + 360) % 360;
  }

  void video() {
    if (movie.running()) {
      movie.end(this, true);
      return;
    }
    if (busy || cam == null) return;
    if (flag("sound") && !allowed(RECORD_AUDIO)) {
      requestPermissions(new String[] {RECORD_AUDIO}, 12);
      return;
    }
    new AlertDialog.Builder(this)
        .setTitle("Record video")
        .setMessage(
            "Unstamped MP4 • "
                + (flag("sound") ? "With audio" : "Silent")
                + " • Saves directly to Movies / Pinshot in your gallery. Recording ends when you"
                + " leave the camera.")
        .setPositiveButton("Record", (d, i) -> movie.begin(this))
        .setNegativeButton(tr("Cancel", "रद्द करें"), null)
        .show();
  }

  void focus() {
    if (cam == null || busy) return;
    try {
      Camera.Parameters p = cam.getParameters();
      if (!p.getSupportedFocusModes().contains("auto")) {
        msg("Fixed focus");
        return;
      }
      Camera c = cam;
      c.cancelAutoFocus();
      p.setFocusMode("auto");
      c.setParameters(p);
      c.autoFocus(
          (ok, device) -> {
            if (device != cam || busy) return;
            msg(ok ? "Focused" : "Try again");
            try {
              Camera.Parameters params = device.getParameters();
              if (params.getSupportedFocusModes().contains("continuous-picture")) {
                params.setFocusMode("continuous-picture");
                device.setParameters(params);
              }
            } catch (Exception ignored) {
            }
          });
    } catch (Exception e) {
      msg("Focus unavailable");
    }
  }

  LocationManager gps;
  Location fix, requested, mapped, qrFix;
  Location named;
  SurfaceView view;
  View overlay;
  TextView status, mode, shutter, last, flash, gridIcon, photo, share, folder, zoom;
  boolean active, busy, online, capturing, front, grid, quick, fetching;
  int rotation, style, heading = -1, epoch;
  long lastTry;
  Bitmap map, logo, qr;
  String city = "", street = "", country = "";
  SharedPreferences prefs;
  SensorManager sensors;
  static final int MINT = 0xffffcc00, DARK = 0xff08090c;
  static final ExecutorService network = Executors.newFixedThreadPool(3);
  static final ExecutorService disk = Executors.newSingleThreadExecutor();

  int dp(int i) {
    return Math.round(i * getResources().getDisplayMetrics().density);
  }

  GradientDrawable box(int color, int radius) {
    GradientDrawable d = new GradientDrawable();
    d.setColor(color);
    d.setCornerRadius(dp(radius));
    return d;
  }

  TextView label(String text, int size, int color) {
    TextView t = new TextView(this);
    t.setText(text);
    t.setTextSize(size);
    t.setTextColor(color);
    t.setGravity(17);
    t.setTypeface(Typeface.create("sans-serif-medium", 0));
    return t;
  }

  void item(LinearLayout row, View v, int width, int height) {
    row.addView(v, new LinearLayout.LayoutParams(dp(width), dp(height), width == 0 ? 1 : 0));
  }

  LinearLayout row() {
    LinearLayout r = new LinearLayout(this);
    r.setGravity(17);
    return r;
  }

  void icon(TextView v, int id, boolean enabled) {
    Drawable d =
        getDrawable(getResources().getIdentifier("g" + id, "drawable", getPackageName())).mutate();
    d.setTint(enabled ? MINT : -1);
    d.setBounds(0, 0, dp(23), dp(23));
    v.setCompoundDrawables(null, d, null, null);
    v.setCompoundDrawablePadding(dp(4));
  }

  TextView tool(LinearLayout bar, String name, int id, View.OnClickListener click) {
    TextView t = label(id < 4 ? name : "", 11, -1);
    t.setContentDescription(name);
    icon(t, id, false);
    item(bar, t, 0, id < 4 ? 60 : 48);
    t.setOnClickListener(
        v -> {
          if (!busy) click.onClick(v);
          else msg(movie.running() ? "Stop the recording first" : "Saving…");
        });
    return t;
  }

  TextView tab(LinearLayout tabs, String title, View.OnClickListener click) {
    TextView t = label(title, 11, -1);
    item(tabs, t, 0, 32);
    t.setOnClickListener(
        v -> {
          if (!busy) click.onClick(v);
          else msg(movie.running() ? "Stop the recording first" : "Saving…");
        });
    return t;
  }

  public void onCreate(Bundle b) {
    prefs = getPreferences(0);
    int theme = opt("theme", 0);
    if (theme == 1 || (theme == 2 && (getResources().getConfiguration().uiMode & 48) == 16))
      setTheme(android.R.style.Theme_Material_Light_NoActionBar);
    super.onCreate(b);
    orientation =
        new OrientationEventListener(this) {
          public void onOrientationChanged(int value) {
            if (value < 0) return;
            int nearest = ((value + 45) / 90 * 90) % 360;
            if (Math.abs(value - nearest) < 33 || value > 327) tilt = nearest;
          }
        };
    online = prefs.getBoolean("online", false);
    style = prefs.getInt("style", 5);
    grid = prefs.getBoolean("grid", false);
    sensors = getSystemService(SensorManager.class);
    gps = getSystemService(LocationManager.class);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    LinearLayout root = row();
    root.setOrientation(1);
    root.setFitsSystemWindows(true);
    root.setBackgroundColor(DARK);
    setContentView(root);
    LinearLayout head = row();
    mode = tool(head, "Online map", 4, v -> toggleMap());
    flash = tool(head, "Flash", 5, v -> toggleFlash());
    gridIcon =
        tool(
            head,
            "Grid",
            6,
            v -> {
              grid = !grid;
              prefs.edit().putBoolean("grid", grid).apply();
              icon(gridIcon, 6, grid);
              overlay.invalidate();
            });
    icon(gridIcon, 6, grid);
    tool(
        head,
        "Switch camera",
        7,
        v -> {
          if (!busy) {
            stop();
            front = !front;
            start();
          }
        });
    tool(head, "Location access", 1, v -> locationSettings()).setText("");
    tool(head, "Settings", 9, v -> settings());
    root.addView(head, -1, dp(50));
    FrameLayout frame = new FrameLayout(this);
    view = new SurfaceView(this);
    frame.addView(view, new FrameLayout.LayoutParams(-1, -1, 17));
    view.getHolder().addCallback(this);
    root.addView(frame, new LinearLayout.LayoutParams(-1, 0, 1));
    overlay =
        new View(this) {
          protected void onDraw(Canvas c) {
            if (grid) {
              Paint p = new Paint();
              p.setColor(0x88ffffff);
              for (int i = 1; i <= 2; i++) {
                float x = getWidth() * i / 3f, y = getHeight() * i / 3f;
                c.drawLine(x, 0, x, getHeight(), p);
                c.drawLine(0, y, getWidth(), y, p);
              }
            }
            card().render(c, getWidth(), getHeight());
          }
        };
    frame.addView(overlay, -1, -1);
    overlay.setOnClickListener(
        v -> {
          switch (opt("tap", 0)) {
            case 0:
              focus();
              break;
            case 1:
              capture();
              break;
            case 2:
              maps();
              break;
          }
        });
    overlay.setOnLongClickListener(
        v -> {
          maps();
          return true;
        });
    status = label("", 12, -1);
    status.setBackground(box(0xc0000000, 18));
    status.setPadding(dp(13), 0, dp(13), 0);
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, dp(34), 49);
    lp.topMargin = dp(10);
    frame.addView(status, lp);
    status.setOnClickListener(
        v -> {
          if (busy) return;
          if (!allowed(CAMERA)) ask();
          else if (!fresh()) locationSettings();
          else toggleMap();
        });
    LinearLayout lenses = row();
    tab(lenses, "−", v -> zoom(-1)).setTextSize(24);
    zoom = tab(lenses, "1×", v -> zoom(0));
    zoom.setTextColor(MINT);
    zoom.setTextSize(15);
    tab(lenses, "+", v -> zoom(1)).setTextSize(22);
    root.addView(lenses, -1, dp(36));
    LinearLayout tabs = row();
    tabs.setPadding(dp(10), 0, dp(10), 0);
    share = tab(tabs, tr("SHARE", "साझा"), v -> select(true));
    photo = tab(tabs, tr("PHOTO", "फ़ोटो"), v -> select(false));
    tab(tabs, tr("VIDEO", "वीडियो"), v -> video());
    reportTab = tab(tabs, tr("REPORTS", "रिपोर्ट"), v -> reports());
    reportTab.setVisibility(flag("hideReports") ? 8 : 0);
    root.addView(tabs, -1, dp(38));
    select(false);
    LinearLayout bar = row();
    last = tool(bar, tr("Preview", "एल्बम"), 0, v -> startActivity(new Intent(this, Album.class)));
    tool(bar, tr("Edit address", "पता बदलें"), 1, v -> edit());
    shutter = label("", 14, DARK);
    shutter.setContentDescription("Take photo");
    GradientDrawable ring = box(MINT, 50);
    ring.setStroke(dp(3), 0xff161616);
    GradientDrawable outer = box(-1, 50);
    LayerDrawable layers = new LayerDrawable(new Drawable[] {outer, ring});
    layers.setLayerInset(1, dp(2), dp(2), dp(2), dp(2));
    shutter.setBackground(layers);
    shutter.setOnClickListener(v -> capture());
    item(bar, shutter, 62, 62);
    folder = tool(bar, "Default", 2, v -> project());
    tool(bar, tr("Template", "टेम्पलेट"), 3, v -> templates());
    root.addView(bar, -1, dp(84));
    folder.setSingleLine();
    folder.setEllipsize(android.text.TextUtils.TruncateAt.END);
    folder.setText(prefs.getString("folder", "Default"));
    setOnline(online);
    if (b == null && !allowed(CAMERA)) ask();
    loadLogo();
  }

  void select(boolean on) {
    quick = on;
    for (TextView t : new TextView[] {share, photo}) {
      boolean selected = t == (on ? share : photo);
      t.setBackground(box(selected ? MINT : DARK, 8));
      t.setTextColor(selected ? DARK : -1);
    }
  }

  void zoom(int step) {
    if (cam == null || busy) return;
    try {
      Camera.Parameters p = cam.getParameters();
      if (!p.isZoomSupported()) {
        msg("Zoom unavailable");
        return;
      }
      int at =
          step == 0
              ? 0
              : Math.max(
                  0,
                  Math.min(p.getMaxZoom(), p.getZoom() + step * Math.max(1, p.getMaxZoom() / 8)));
      p.setZoom(at);
      cam.setParameters(p);
      zoom.setText(String.format(Locale.US, "%.1f×", p.getZoomRatios().get(at) / 100f));
    } catch (Exception e) {
      msg("Zoom unavailable");
    }
  }

  void locationSettings() {
    if (!allowed(ACCESS_COARSE_LOCATION)) ask();
    else open(new Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS));
  }

  void toggleMap() {
    if (online) setOnline(false);
    else
      new AlertDialog.Builder(this)
          .setTitle("Show a street map and address?")
          .setMessage(
              "While the camera is open, OpenStreetMap receives requests for nearby tiles and"
                  + " Android may send coordinates to its address service. Photos stay private"
                  + " unless you export or share.")
          .setPositiveButton("Enable map", (d, i) -> setOnline(true))
          .setNegativeButton("Offline", null)
          .show();
  }

  void setOnline(boolean on) {
    online = on;
    icon(mode, 4, on);
    prefs.edit().putBoolean("online", on).apply();
    epoch++;
    fetching = false;
    map = null;
    requested = null;
    mapped = null;
    city = street = country = "";
    refresh();
  }

  void maps() {
    if (!fresh()) {
      locationSettings();
      return;
    }
    open(new Intent(Intent.ACTION_VIEW, Uri.parse(Card.url(fix))));
  }

  void ask() {
    if (prefs.getBoolean("asked", false)
        && ((!allowed(CAMERA) && !shouldShowRequestPermissionRationale(CAMERA))
            || (!allowed(ACCESS_COARSE_LOCATION)
                && !shouldShowRequestPermissionRationale(ACCESS_COARSE_LOCATION)))) {
      open(
          new Intent(
              android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
              Uri.parse("package:" + getPackageName())));
      return;
    }
    prefs.edit().putBoolean("asked", true).apply();
    requestPermissions(new String[] {CAMERA, ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION}, 1);
  }

  boolean allowed(String p) {
    return checkSelfPermission(p) == 0;
  }

  void msg(String s) {
    Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
  }

  void open(Intent i) {
    try {
      startActivity(i);
    } catch (Exception e) {
      msg("No compatible app or file found");
    }
  }

  boolean fresh() {
    return fix != null
        && allowed(ACCESS_COARSE_LOCATION)
        && SystemClock.elapsedRealtimeNanos() - fix.getElapsedRealtimeNanos() < 60000000000L;
  }

  boolean close(Location a, Location b, float metres) {
    return a != null && b != null && a.distanceTo(b) <= metres;
  }

  void fetch() {
    if (!active || movie.running() || !online || fetching || !fresh()) return;
    long now = SystemClock.elapsedRealtime();
    if (close(requested, fix, 20) && ((map != null && mapped != null) || now - lastTry < 30000))
      return;
    if (requested != null && now - lastTry < 8000) return;
    fetching = true;
    lastTry = now;
    Location target = requested = new Location(fix);
    int version = epoch;
    network.execute(
        () -> {
          Future<String[]> address =
              network.submit(
                  () -> {
                    List<Address> matches =
                        new Geocoder(
                                getApplicationContext(),
                                hindi() ? new Locale("hi", "IN") : Locale.ENGLISH)
                            .getFromLocation(target.getLatitude(), target.getLongitude(), 1);
                    if (matches == null || matches.isEmpty()) return new String[] {"", "", ""};
                    Address a = matches.get(0);
                    String place =
                        Card.join(a.getLocality(), a.getAdminArea(), a.getCountryName())
                            .replace(" · ", ", ");
                    String line = a.getAddressLine(0);
                    return new String[] {place, line == null ? "" : line, a.getCountryCode()};
                  });
          Bitmap image = null;
          String[] info = {"", "", ""};
          try {
            image = Stamp.streets(getApplicationContext(), target);
          } catch (Exception ignored) {
          }
          try {
            info = address.get(3, TimeUnit.SECONDS);
          } catch (Exception ignored) {
            address.cancel(true);
          }
          final Bitmap result = image;
          final String[] fields = info;
          runOnUiThread(
              () -> {
                if (version == epoch && !isDestroyed()) {
                  fetching = false;
                  mapped = target;
                  map = result;
                  city = fields[0];
                  street = fields[1];
                  country = fields[2];
                  refresh();
                }
              });
        });
  }

  Card card() {
    return card(style);
  }

  Card card(int style) {
    Card a = new Card();
    a.style = style;
    a.original = flag("original");
    a.quality = new int[] {76, 88, 96}[opt("quality", 2)];
    a.note = prefs.getString("note", "");
    a.event = prefs.getString("event", "Check in");
    a.appLogo = flag("appLogo");
    a.lens = flag("indicator") ? (front ? "Front camera" : "Rear camera") : "";
    a.locale = hindi() ? new Locale("hi", "IN") : Locale.ENGLISH;
    a.magnetic = magnetic;
    a.now = Card.clock();
    a.logo = logo;
    a.brand = Card.join(prefs.getString("brand", ""), prefs.getString("phone", ""));
    a.project = prefs.getString("project", "");
    a.serial = prefs.getInt("serial", 0) + 1;
    a.number = prefs.getBoolean("number", false);
    a.military = prefs.getBoolean("military", false);
    a.heading = heading;
    if (fresh()) {
      a.loc = new Location(fix);
      a.simulated = fix.isFromMockProvider();
      if (close(fix, mapped, 20)) {
        a.map = map;
        a.city = city;
        a.street = street;
        a.country = country;
      }
      if (style == 3) {
        if (qrFix == null || !Card.url(qrFix).equals(Card.url(fix))) {
          qr = Card.qr(fix);
          qrFix = new Location(fix);
        }
        a.code = qr;
      }
      if (close(fix, named, 100)) {
        if (!customCity.isEmpty()) a.city = customCity;
        if (!customStreet.isEmpty()) a.street = customStreet;
      }
    }
    return a;
  }

  void refresh() {
    fetch();
    status.setText(
        movie.running()
            ? movie.elapsed()
            : busy
                ? tr("Saving photo…", "फ़ोटो सहेजी जा रही है")
                : !allowed(CAMERA)
                    ? tr("Allow camera access", "कैमरे की अनुमति दें")
                    : !fresh()
                        ? tr(
                            "Waiting for GPS  •  Location settings",
                            "GPS की प्रतीक्षा  •  स्थान सेटिंग")
                        : (fetching
                                ? tr("Loading map", "नक्शा लोड हो रहा है")
                                : !online
                                    ? tr("Map off", "नक्शा बंद")
                                    : !close(fix, mapped, 20) || map == null
                                        ? tr("Map unavailable", "नक्शा उपलब्ध नहीं")
                                        : tr("Map on", "नक्शा चालू"))
                            + "   •   ±"
                            + Math.round(fix.getAccuracy())
                            + " m");
    overlay.invalidate();
  }

  public void onSensorChanged(SensorEvent e) {
    if (e.sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD) {
      float[] v = e.values;
      magnetic = (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
      return;
    }
    float[] r = new float[9], o = new float[3];
    SensorManager.getRotationMatrixFromVector(r, e.values);
    if (Math.abs(r[7]) > .65f)
      SensorManager.remapCoordinateSystem(r, SensorManager.AXIS_X, SensorManager.AXIS_Z, r);
    SensorManager.getOrientation(r, o);
    heading = (Math.round((float) Math.toDegrees(o[0])) + 360) % 360;
  }

  public void onAccuracyChanged(Sensor s, int a) {}

  Runnable tick =
      new Runnable() {
        public void run() {
          if (active) {
            refresh();
            scanner.check(Main.this);
            status.postDelayed(this, 1000);
          }
        }
      };

  void locate() {
    if (!active || !allowed(ACCESS_COARSE_LOCATION)) return;
    for (String p : new String[] {"gps", "network", "fused"})
      try {
        gps.requestLocationUpdates(p, 1500, 0, this);
        Location l = gps.getLastKnownLocation(p);
        if (l != null) onLocationChanged(l);
      } catch (RuntimeException ignored) {
      }
  }

  public void onLocationChanged(Location l) {
    if (!fresh()
        || l.getElapsedRealtimeNanos() - fix.getElapsedRealtimeNanos() > 15000000000L
        || (l.getElapsedRealtimeNanos() >= fix.getElapsedRealtimeNanos()
            && l.getAccuracy() <= fix.getAccuracy() * 1.5)) fix = l;
    refresh();
  }

  public void onProviderEnabled(String p) {}

  public void onProviderDisabled(String p) {
    fix = null;
    refresh();
  }

  public void onStatusChanged(String p, int s, Bundle b) {}

  public void onRequestPermissionsResult(int n, String[] p, int[] g) {
    locate();
    start();
    refresh();
  }

  protected void onResume() {
    super.onResume();
    active = true;
    orientation.enable();
    heading = -1;
    magnetic = -1;
    Sensor mag = sensors.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
    if (mag != null) sensors.registerListener(this, mag, SensorManager.SENSOR_DELAY_NORMAL);
    Sensor sensor = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
    if (sensor != null) sensors.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL);
    thumb();
    locate();
    start();
    tick.run();
  }

  protected void onPause() {
    active = false;
    orientation.disable();
    sensors.unregisterListener(this);
    status.removeCallbacks(tick);
    gps.removeUpdates(this);
    stop();
    super.onPause();
  }

  public void surfaceCreated(SurfaceHolder h) {
    start();
  }

  public void surfaceChanged(SurfaceHolder h, int f, int w, int height) {}

  public void surfaceDestroyed(SurfaceHolder h) {
    stop();
  }

  void stop() {
    if (movie.running()) {
      movie.end(this, true);
      return;
    }
    if (capturing) {
      capturing = false;
      finishCapture("Capture interrupted");
    }
    if (cam != null) {
      cam.release();
      cam = null;
    }
    icon(flash, 5, false);
    zoom.setText("1×");
  }

  void start() {
    if (!active || cam != null || !allowed(CAMERA) || !view.getHolder().getSurface().isValid())
      return;
    try {
      Camera.CameraInfo info = new Camera.CameraInfo();
      int id = 0;
      for (; id < Camera.getNumberOfCameras(); id++) {
        Camera.getCameraInfo(id, info);
        if (info.facing == (front ? 1 : 0)) break;
      }
      if (id >= Camera.getNumberOfCameras()) {
        if (front) {
          front = false;
          msg("Front camera unavailable");
          start();
          return;
        }
        throw new IllegalStateException();
      }
      cameraId = id;
      cam = Camera.open(id);
      rotation = info.orientation;
      cam.setDisplayOrientation(front ? (360 - rotation) % 360 : rotation);
      Camera.Parameters p = cam.getParameters();
      Camera.Size pic =
          Collections.min(
              p.getSupportedPictureSizes(),
              Comparator.comparingDouble(
                  s ->
                      Math.abs(s.width - new int[] {1280, 2048, 3264}[opt("quality", 2)])
                          + 5000 * Math.abs(s.width / (double) s.height - 4. / 3)));
      Camera.Size preview =
          Collections.min(
              p.getSupportedPreviewSizes(),
              Comparator.comparingDouble(
                  s ->
                      Math.abs(s.width - 960)
                          + 5000
                              * Math.abs(
                                  s.width / (double) s.height - pic.width / (double) pic.height)));
      p.setPreviewSize(preview.width, preview.height);
      p.setPictureSize(pic.width, pic.height);
      if (p.getSupportedFocusModes().contains("continuous-picture"))
        p.setFocusMode("continuous-picture");
      p.setRotation(0);
      cam.setParameters(p);
      View parent = (View) view.getParent();
      float scale =
          Math.max(
              parent.getWidth() / (float) preview.height,
              parent.getHeight() / (float) preview.width);
      view.setLayoutParams(
          new FrameLayout.LayoutParams(
              Math.round(preview.height * scale), Math.round(preview.width * scale), 17));
      cam.setPreviewDisplay(view.getHolder());
      cam.startPreview();
    } catch (Exception e) {
      stop();
      msg("Camera unavailable. Tap shutter to retry.");
    }
  }

  void toggleFlash() {
    if (cam == null || busy) return;
    try {
      Camera.Parameters p = cam.getParameters();
      boolean on = "off".equals(p.getFlashMode());
      if (p.getSupportedFlashModes() == null || !p.getSupportedFlashModes().contains("on")) {
        msg("Flash unavailable");
        return;
      }
      p.setFlashMode(on ? "on" : "off");
      cam.setParameters(p);
      icon(flash, 5, on);
    } catch (Exception e) {
      msg("Flash unavailable");
    }
  }

  void thumb() {
    disk.execute(
        () -> {
          File[] all = Photos.list(this);
          if (all.length == 0) {
            runOnUiThread(() -> icon(last, 0, false));
            return;
          }
          Bitmap b = Photos.preview(all[0], 180);
          if (b != null)
            runOnUiThread(
                () -> {
                  BitmapDrawable d = new BitmapDrawable(getResources(), b);
                  d.setBounds(0, 0, dp(24), dp(24));
                  last.setCompoundDrawables(null, d, null, null);
                });
        });
  }

  public boolean onKeyDown(int code, KeyEvent e) {
    if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) {
      if (opt("volume", 0) == 2) return super.onKeyDown(code, e);
      if (e.getRepeatCount() == 0) {
        if (opt("volume", 0) == 1) zoom(code == KeyEvent.KEYCODE_VOLUME_UP ? 1 : -1);
        else capture();
      }
      return true;
    }
    return super.onKeyDown(code, e);
  }

  void capture() {
    if (movie.running()) {
      movie.end(this, true);
      return;
    }
    if (busy) return;
    if (!allowed(CAMERA)) {
      ask();
      return;
    }
    if (cam == null) {
      start();
      return;
    }
    if (!fresh())
      new AlertDialog.Builder(this)
          .setTitle(tr("No recent location", "स्थान नहीं मिला"))
          .setMessage("Save a time-only photo or wait for GPS.")
          .setPositiveButton(tr("Time only", "केवल समय"), (d, i) -> shoot())
          .setNegativeButton(tr("Wait", "रुकें"), null)
          .show();
    else if (online && style != 0 && style != 7 && (!close(fix, mapped, 20) || map == null))
      new AlertDialog.Builder(this)
          .setTitle("Map not ready")
          .setMessage("Save with GPS coordinates now or wait for the map.")
          .setPositiveButton("GPS only", (d, i) -> shoot())
          .setNegativeButton(tr("Wait", "रुकें"), null)
          .show();
    else shoot();
  }

  void shoot() {
    if (cam == null || busy) return;
    Card stamp = card();
    int angle = angle();
    boolean send = quick || flag("share");
    boolean email = !quick && flag("email");
    String job = prefs.getString("folder", "Default");
    busy = capturing = true;
    shutter.setAlpha(.4f);
    refresh();
    try {
      cam.takePicture(
          null,
          null,
          (data, c) -> {
            if (cam != c) return;
            capturing = false;
            try {
              cam.startPreview();
            } catch (Exception e) {
              stop();
              start();
            }
            disk.execute(
                () -> {
                  try {
                    File f = Stamp.save(getApplicationContext(), data, angle, stamp);
                    prefs.edit().putInt("serial", stamp.serial).commit();
                    SharedPreferences.Editor jobs =
                        getSharedPreferences("jobs", 0).edit().putString(f.getName(), job);
                    if (stamp.clean != null)
                      jobs.putString(stamp.clean.getName(), job + " • Originals");
                    jobs.commit();
                    runOnUiThread(
                        () -> {
                          finishCapture(
                              tr(
                                  "Saved in Pinshot • Preview to export",
                                  "फ़ोटो सहेजी गई • एल्बम खोलें"));
                          thumb();
                          if (email && active) Album.email(this, f, prefs.getString("to", ""));
                          else if (send && active) Album.send(this, f);
                        });
                  } catch (Exception | OutOfMemoryError e) {
                    android.util.Log.e("Pinshot", "Failed to save", e);
                    runOnUiThread(() -> finishCapture("Could not save. Check free space."));
                  }
                });
          });
    } catch (Exception e) {
      capturing = false;
      finishCapture("Capture failed");
      stop();
      start();
    }
  }

  void finishCapture(String message) {
    busy = false;
    shutter.setAlpha(1);
    refresh();
    if (active) msg(message);
  }

  String customCity = "", customStreet = "";

  EditText field(LinearLayout root, String hint, String value) {
    EditText t = new EditText(this);
    t.setHint(hint);
    t.setText(value);
    t.setSingleLine();
    t.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(110)});
    root.addView(t, -1, -2);
    return t;
  }

  LinearLayout form() {
    LinearLayout l = row();
    l.setOrientation(1);
    l.setPadding(dp(20), dp(8), dp(20), dp(8));
    return l;
  }

  ScrollView scroll(View v) {
    ScrollView s = new ScrollView(this);
    s.addView(v);
    return s;
  }

  String val(EditText t) {
    return t.getText().toString().trim();
  }

  void edit() {
    if (!fresh()) {
      msg("Wait for GPS before editing the address");
      return;
    }
    Card a = card();
    LinearLayout l = form();
    EditText cityField = field(l, "City, state, country", a.city),
        road = field(l, "Address or site name", a.street);
    new AlertDialog.Builder(this)
        .setTitle("Edit address")
        .setMessage("Applies within 100 m for this session. GPS coordinates stay unchanged.")
        .setView(scroll(l))
        .setPositiveButton(
            "Apply",
            (d, w) -> {
              named = a.loc;
              customCity = val(cityField);
              customStreet = val(road);
              refresh();
            })
        .setNeutralButton(
            "Reset",
            (d, w) -> {
              named = null;
              refresh();
            })
        .setNegativeButton(tr("Cancel", "रद्द करें"), null)
        .show();
  }

  void project() {
    LinearLayout l = form();
    EditText job = field(l, "Album folder", prefs.getString("folder", "Default"));
    EditText project = field(l, "Project on stamp", prefs.getString("project", ""));
    EditText brand = field(l, "Company", prefs.getString("brand", ""));
    EditText phone = field(l, "Phone", prefs.getString("phone", ""));
    EditText note = field(l, "Note on stamp", prefs.getString("note", ""));
    EditText event = field(l, "Reporting label", prefs.getString("event", "Check in"));
    new AlertDialog.Builder(this)
        .setTitle(tr("Job details", "प्रोजेक्ट विवरण"))
        .setView(scroll(l))
        .setPositiveButton(
            tr("Save", "सहेजें"),
            (d, w) -> {
              String group = val(job).isEmpty() ? "Default" : val(job);
              folder.setText(group);
              prefs
                  .edit()
                  .putString("note", val(note))
                  .putString("event", val(event).isEmpty() ? "Check in" : val(event))
                  .putString("folder", group)
                  .putString("project", val(project))
                  .putString("brand", val(brand))
                  .putString("phone", val(phone))
                  .apply();
              refresh();
            })
        .setNegativeButton(tr("Cancel", "रद्द करें"), null)
        .show();
  }

  void templates() {
    LinearLayout l = form();
    AlertDialog d =
        new AlertDialog.Builder(this)
            .setTitle(tr("Stamp templates", "स्टैम्प टेम्पलेट"))
            .setView(scroll(l))
            .setPositiveButton(tr("Edit details", "विवरण बदलें"), (a, b) -> project())
            .setNegativeButton(tr("Close", "बंद करें"), null)
            .create();
    for (int i : new int[] {5, 0, 7, 3, 1, 6, 4, 2}) {
      TextView title = new TextView(this);
      title.setText((style == i ? "✓  " : "") + Card.styles[i]);
      title.setTextSize(17);
      title.setTypeface(Typeface.DEFAULT_BOLD);
      title.setGravity(16);
      l.addView(title, -1, dp(42));
      Card sample = card(i);
      Bitmap image = Bitmap.createBitmap(1000, 1320, Bitmap.Config.ARGB_8888);
      sample.render(new Canvas(image), 1000, 1320);
      int top = 700;
      while (top < 1319 && image.getPixel(500, top) == 0) top++;
      ImageView preview = new ImageView(this);
      preview.setAdjustViewBounds(true);
      preview.setImageBitmap(Bitmap.createBitmap(image, 0, top, 1000, 1320 - top));
      preview.setContentDescription(Card.styles[i]);
      l.addView(preview, -1, -2);
      View.OnClickListener pick =
          v -> {
            style = i;
            prefs.edit().putInt("style", i).apply();
            refresh();
            d.dismiss();
          };
      title.setOnClickListener(pick);
      preview.setOnClickListener(pick);
    }
    d.show();
  }

  void settings() {
    new Options(this).show();
  }

  File logoFile() {
    return new File(getFilesDir(), "logo.png");
  }

  void loadLogo() {
    logo = BitmapFactory.decodeFile(logoFile().getPath());
    overlay.invalidate();
  }

  void logoDialog() {
    new AlertDialog.Builder(this)
        .setTitle("Company logo")
        .setPositiveButton(
            "Choose image",
            (d, w) ->
                startActivityForResult(
                    new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .setType("image/*")
                        .addCategory(Intent.CATEGORY_OPENABLE),
                    22))
        .setNegativeButton(
            "Remove",
            (d, w) -> {
              logoFile().delete();
              loadLogo();
            })
        .show();
  }

  void reports() {
    startActivity(new Intent(this, Album.class).putExtra("report", true));
  }

  protected void onActivityResult(int code, int result, Intent i) {
    super.onActivityResult(code, result, i);
    if (result != RESULT_OK || i == null || i.getData() == null || code != 22) return;
    disk.execute(
        () -> {
          try {
            Bitmap b =
                ImageDecoder.decodeBitmap(
                    ImageDecoder.createSource(getContentResolver(), i.getData()),
                    (decoder, info, src) -> {
                      int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                      decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                      decoder.setTargetSampleSize(Math.max(1, Math.max(w, h) / 320));
                    });
            try (FileOutputStream out = new FileOutputStream(logoFile())) {
              b.compress(Bitmap.CompressFormat.PNG, 100, out);
            }
            runOnUiThread(this::loadLogo);
          } catch (Exception | OutOfMemoryError e) {
            runOnUiThread(() -> msg("Cannot load logo"));
          }
        });
  }
}
