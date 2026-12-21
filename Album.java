package com.framilton.pinshot;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class Album extends Activity {
  File[] files;
  int index, token;
  boolean exporting;
  String group;
  File[] reportFiles;
  String reportTitle, remarks;
  TextView groups;

  String tr(String en, String hi) {
    return getSharedPreferences("Main", 0).getInt("language", 0) == 1 ? hi : en;
  }

  String groupOf(File f) {
    return getSharedPreferences("jobs", 0).getString(f.getName(), "Default");
  }

  File[] filtered() {
    return Arrays.stream(Photos.list(this))
        .filter(f -> group == null || group.equals(groupOf(f)))
        .toArray(File[]::new);
  }

  void choose() {
    ArrayList<String> list = new ArrayList<>();
    list.add(tr("All photos", "सभी फ़ोटो"));
    for (File f : Photos.list(this)) {
      String tag = groupOf(f);
      if (!list.subList(1, list.size()).contains(tag)) list.add(tag);
    }
    new AlertDialog.Builder(this)
        .setTitle("Job folder")
        .setItems(
            list.toArray(new String[0]),
            (d, i) -> {
              if (exporting) return;
              group = i == 0 ? null : list.get(i);
              files = filtered();
              show(0);
            })
        .show();
  }

  void report() {
    if (exporting) return;
    final File[] selection = files.clone();
    String[] titles = new String[files.length];
    boolean[] enabled = new boolean[files.length];
    for (int i = 0; i < selection.length; i++) {
      File f = selection[i];
      titles[i] =
          new java.text.SimpleDateFormat("dd MMM  HH:mm:ss", java.util.Locale.US)
                  .format(new java.util.Date(f.lastModified()))
              + "  •  "
              + groupOf(f);
      enabled[i] = i == index;
    }
    new AlertDialog.Builder(this)
        .setTitle(tr("Select report photos", "फ़ोटो चुनें"))
        .setMultiChoiceItems(titles, enabled, (d, i, on) -> enabled[i] = on)
        .setPositiveButton(
            tr("Next", "आगे"),
            (d, i) -> {
              ArrayList<File> picked = new ArrayList<>();
              for (int j = enabled.length - 1; j >= 0; j--)
                if (enabled[j]) picked.add(selection[j]);
              if (picked.isEmpty() || picked.size() > 50) {
                say("Choose between 1 and 50 photos");
                return;
              }
              reportFiles = picked.toArray(new File[0]);
              LinearLayout box = row();
              box.setOrientation(1);
              box.setPadding(dp(18), 0, dp(18), 0);
              EditText title = new EditText(this), notes = new EditText(this);
              title.setSingleLine();
              title.setText(group == null ? "Photo report" : group);
              notes.setHint("Remarks");
              notes.setMaxLines(3);
              box.addView(title, -1, -2);
              box.addView(notes, -1, -2);
              new AlertDialog.Builder(this)
                  .setTitle(tr("PDF report", "PDF रिपोर्ट"))
                  .setView(box)
                  .setPositiveButton(
                      tr("Save PDF", "PDF सहेजें"),
                      (dialog, which) -> {
                        reportTitle = title.getText().toString();
                        remarks = notes.getText().toString();
                        try {
                          startActivityForResult(
                              new Intent(Intent.ACTION_CREATE_DOCUMENT)
                                  .addCategory(Intent.CATEGORY_OPENABLE)
                                  .setType("application/pdf")
                                  .putExtra(
                                      Intent.EXTRA_TITLE,
                                      "Pinshot-" + System.currentTimeMillis() + ".pdf"),
                              71);
                        } catch (Exception e) {
                          say("No document picker available");
                        }
                      })
                  .setNegativeButton(tr("Cancel", "रद्द करें"), null)
                  .show();
            })
        .setNegativeButton(tr("Cancel", "रद्द करें"), null)
        .show();
  }

  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (request != 71 || result != RESULT_OK || data == null) return;
    if (reportFiles == null) {
      say("Reopen Reports to select photos again");
      return;
    }
    File[] picked = reportFiles;
    String heading = reportTitle, note = remarks;
    exporting = true;
    export.setText("Creating PDF…");
    worker.execute(
        () -> {
          boolean ok = false;
          try (OutputStream out = getContentResolver().openOutputStream(data.getData())) {
            Report.write(picked, heading, note, out);
            ok = true;
          } catch (Exception | OutOfMemoryError ignored) {
          }
          String message = ok ? "PDF saved" : "Could not save PDF";
          runOnUiThread(
              () -> {
                exporting = false;
                export.setText(tr("Save to gallery", "गैलरी में सहेजें"));
                say(message);
              });
        });
  }

  ImageView image;
  TextView count, previous, next, export, remove;
  ExecutorService worker = Executors.newSingleThreadExecutor();

  int dp(int v) {
    return Math.round(getResources().getDisplayMetrics().density * v);
  }

  LinearLayout row() {
    LinearLayout r = new LinearLayout(this);
    r.setGravity(Gravity.CENTER);
    return r;
  }

  TextView button(LinearLayout row, String title, int color, View.OnClickListener listener) {
    TextView t = new TextView(this);
    t.setText(title);
    t.setTextSize(15);
    t.setGravity(Gravity.CENTER);
    t.setTextColor(color);
    t.setOnClickListener(listener);
    row.addView(t, new LinearLayout.LayoutParams(0, dp(56), 1));
    return t;
  }

  void say(String message) {
    Toast.makeText(this, message, Toast.LENGTH_LONG).show();
  }

  public void onCreate(Bundle b) {
    super.onCreate(b);
    files = Photos.list(this);
    if (files.length == 0) {
      say("Take a photo to start your album");
      finish();
      return;
    }
    if (b != null) index = Math.min(b.getInt("index"), files.length - 1);
    LinearLayout root = row();
    root.setOrientation(1);
    root.setBackgroundColor(Main.DARK);
    root.setFitsSystemWindows(true);
    setContentView(root);
    LinearLayout head = row();
    button(head, tr("‹  Camera", "‹  कैमरा"), Main.MINT, v -> finish());
    count = button(head, "", Color.WHITE, null);
    remove = button(head, tr("Delete", "हटाएँ"), 0xffffa696, v -> confirm());
    root.addView(head, -1, -2);
    LinearLayout sub = row();
    groups = button(sub, tr("All photos", "सभी फ़ोटो"), Main.MINT, v -> choose());
    button(sub, tr("PDF report", "PDF रिपोर्ट"), Main.MINT, v -> report());
    root.addView(sub, -1, -2);
    image = new ImageView(this);
    image.setScaleType(ImageView.ScaleType.FIT_CENTER);
    image.setContentDescription("Stamped photo");
    root.addView(image, new LinearLayout.LayoutParams(-1, 0, 1));
    GestureDetector gestures =
        new GestureDetector(
            this,
            new GestureDetector.SimpleOnGestureListener() {
              public boolean onDown(android.view.MotionEvent e) {
                return true;
              }

              public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (Math.abs(vx) > Math.abs(vy) && Math.abs(vx) > 250)
                  show(index + (vx < 0 ? 1 : -1));
                return true;
              }
            });
    image.setOnTouchListener((v, e) -> gestures.onTouchEvent(e));
    LinearLayout nav = row();
    previous = button(nav, tr("‹  Newer", "‹  नई"), -1, v -> show(index - 1));
    next = button(nav, tr("Older  ›", "पुरानी  ›"), -1, v -> show(index + 1));
    root.addView(nav, -1, -2);
    LinearLayout actions = row();
    actions.setBackgroundColor(0xff15312f);
    export = button(actions, tr("Save to gallery", "गैलरी में सहेजें"), Main.MINT, v -> publish());
    button(actions, tr("Share  ↗", "साझा करें"), Main.MINT, v -> share());
    root.addView(actions, -1, -2);
    TextView notice = new TextView(this);
    notice.setText(
        tr("Private album • Export before uninstalling", "निजी एल्बम • ऐप हटाने से पहले सहेजें"));
    notice.setGravity(17);
    notice.setTextSize(13);
    notice.setTextColor(0xffb1c9cb);
    root.addView(notice, -1, dp(42));
    show(index);
    if (b == null && getIntent().getBooleanExtra("report", false)) report();
  }

  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putInt("index", index);
  }

  protected void onDestroy() {
    super.onDestroy();
    worker.shutdown();
  }

  void show(int n) {
    if (n < 0 || n >= files.length || exporting) return;
    groups.setText(group == null ? tr("All photos", "सभी फ़ोटो") : group);
    index = n;
    int request = ++token;
    File f = files[n];
    count.setText(
        (groupOf(f).endsWith(" • Originals") ? tr("Original ", "मूल ") : "")
            + (index + 1)
            + " / "
            + files.length);
    previous.setVisibility(n == 0 ? 4 : 0);
    next.setVisibility(n == files.length - 1 ? 4 : 0);
    image.setImageDrawable(null);
    worker.execute(
        () -> {
          Bitmap bm = Photos.preview(f, 2400);
          runOnUiThread(
              () -> {
                if (request == token && !isDestroyed()) {
                  image.setImageBitmap(bm);
                  if (bm == null) say("Cannot open this photo");
                }
              });
        });
  }

  void confirm() {
    if (exporting) return;
    File f = files[index];
    new AlertDialog.Builder(this)
        .setTitle("Delete private copy?")
        .setMessage("This cannot be undone. Any copy in your phone gallery will remain.")
        .setNegativeButton(tr("Cancel", "रद्द करें"), null)
        .setPositiveButton(
            tr("Delete", "हटाएँ"),
            (d, w) -> {
              if (!f.delete()) {
                say("Could not delete photo");
                return;
              }
              getSharedPreferences("exports", 0).edit().remove(f.getName()).apply();
              getSharedPreferences("jobs", 0).edit().remove(f.getName()).apply();
              files = filtered();
              if (files.length == 0) {
                group = null;
                files = filtered();
              }
              if (files.length == 0) finish();
              else show(Math.min(index, files.length - 1));
            })
        .show();
  }

  void share() {
    send(this, files[index]);
  }

  static void email(Activity a, File f, String to) {
    Uri u = Photos.uri(f);
    Intent i =
        new Intent(Intent.ACTION_SEND)
            .setType("image/jpeg")
            .putExtra(Intent.EXTRA_STREAM, u)
            .putExtra(Intent.EXTRA_EMAIL, new String[] {to})
            .putExtra(Intent.EXTRA_SUBJECT, "Pinshot photo")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    i.setClipData(ClipData.newRawUri("Photo", u));
    try {
      a.startActivity(Intent.createChooser(i, "Choose email app"));
    } catch (Exception e) {
      Toast.makeText(a, "Email unavailable", 0).show();
    }
  }

  static void send(Activity a, File file) {
    Uri u = Photos.uri(file);
    Intent i =
        new Intent(Intent.ACTION_SEND)
            .setType("image/jpeg")
            .putExtra(Intent.EXTRA_STREAM, u)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    i.setClipData(ClipData.newRawUri("Stamped photo", u));
    try {
      a.startActivity(Intent.createChooser(i, "Share stamped photo"));
    } catch (Exception e) {
      Toast.makeText(a, "No sharing app available", 0).show();
    }
  }

  void publish() {
    if (exporting) return;
    exporting = true;
    export.setText("Saving…");
    remove.setEnabled(false);
    File f = files[index];
    worker.execute(
        () -> {
          boolean ok = false;
          try {
            Photos.export(this, f);
            ok = true;
          } catch (Exception ignored) {
          }
          String notice =
              ok
                  ? "Saved in Pictures / Pinshot"
                  : "Gallery unavailable. Your private copy is safe.";
          runOnUiThread(
              () -> {
                exporting = false;
                remove.setEnabled(true);
                export.setText(tr("Save to gallery", "गैलरी में सहेजें"));
                say(notice);
              });
        });
  }
}
