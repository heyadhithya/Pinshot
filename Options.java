package com.framilton.pinshot;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.widget.*;

final class Options {
  final Main a;
  final LinearLayout list;
  AlertDialog sheet;

  Options(Main a) {
    this.a = a;
    list = a.form();
  }

  String t(String en, String hi) {
    return a.tr(en, hi);
  }

  void header(String name) {
    TextView v = new TextView(a);
    v.setText(name);
    v.setTextSize(12);
    v.setTypeface(Typeface.DEFAULT_BOLD);
    v.setPadding(0, a.dp(22), 0, a.dp(6));
    v.setAlpha(.72f);
    list.addView(v, -1, -2);
  }

  TextView line(String name, Runnable run) {
    TextView v = new TextView(a);
    v.setText(name);
    v.setTextSize(16);
    v.setGravity(16);
    v.setMinHeight(a.dp(51));
    v.setOnClickListener(x -> run.run());
    list.addView(v, -1, -2);
    return v;
  }

  void choose(String key, String name, int def, String... choices) {
    TextView row = line(name, () -> {});
    row.setText(name + "   ·   " + choices[a.opt(key, def)]);
    row.setOnClickListener(
        x ->
            new AlertDialog.Builder(a)
                .setTitle(name)
                .setSingleChoiceItems(
                    choices,
                    a.opt(key, def),
                    (d, i) -> {
                      a.prefs.edit().putInt(key, i).apply();
                      row.setText(name + "   ·   " + choices[i]);
                      d.dismiss();
                      if (key.equals("theme") || key.equals("language")) {
                        sheet.dismiss();
                        a.recreate();
                      } else if (key.equals("quality")) {
                        a.stop();
                        a.start();
                      }
                      a.refresh();
                    })
                .show());
  }

  Switch toggle(String key, String name) {
    Switch v = new Switch(a);
    v.setText(name);
    v.setTextSize(16);
    v.setMinHeight(a.dp(52));
    v.setChecked(a.flag(key));
    list.addView(v, -1, -2);
    v.setOnCheckedChangeListener(
        (b, on) -> {
          a.prefs.edit().putBoolean(key, on).apply();
          if (key.equals("hideReports")) a.reportTab.setVisibility(on ? 8 : 0);
          a.refresh();
        });
    return v;
  }

  void info(String name, String body) {
    new AlertDialog.Builder(a).setTitle(name).setMessage(body).setPositiveButton("OK", null).show();
  }

  void tutorial(int id) {
    VideoView player = new VideoView(a);
    AlertDialog d =
        new AlertDialog.Builder(a).setView(player).setPositiveButton("Done", null).create();
    d.setOnDismissListener(x -> player.stopPlayback());
    d.show();
    player.setVideoURI(Uri.parse("android.resource://" + a.getPackageName() + "/raw/lesson" + id));
    player.setOnPreparedListener(
        m -> {
          m.setLooping(true);
          player.start();
        });
    player.setOnClickListener(
        x -> {
          if (player.isPlaying()) player.pause();
          else player.start();
        });
  }

  void show() {
    if (a.busy) return;
    sheet =
        new AlertDialog.Builder(a)
            .setTitle(t("Settings", "सेटिंग"))
            .setView(a.scroll(list))
            .setPositiveButton(t("Done", "हो गया"), null)
            .create();
    header(t("GENERAL", "सामान्य"));
    choose("language", t("Language", "भाषा"), 0, "English", "हिन्दी");
    choose(
        "theme",
        t("Menus", "मेनू"),
        0,
        t("Dark", "गहरा"),
        t("Light", "हल्का"),
        t("System", "सिस्टम"));
    header(t("CAMERA", "कैमरा"));
    choose(
        "quality",
        t("Photo quality", "फ़ोटो गुणवत्ता"),
        2,
        t("Small", "छोटी"),
        t("Balanced", "मध्यम"),
        t("High", "उच्च"));
    choose("video", t("Video quality", "वीडियो गुणवत्ता"), 1, "SD", "HD", "Full HD");
    toggle("sound", t("Record audio", "ऑडियो रिकॉर्ड करें"));
    choose(
        "volume",
        t("Volume keys", "वॉल्यूम बटन"),
        0,
        t("Capture", "फ़ोटो"),
        t("Zoom", "ज़ूम"),
        t("System", "सिस्टम"));
    choose(
        "tap",
        t("Tap preview", "स्क्रीन टैप"),
        0,
        t("Focus", "फ़ोकस"),
        t("Capture", "फ़ोटो"),
        t("Map", "नक्शा"),
        t("None", "बंद"));
    toggle("scan", t("Detect QR codes", "QR कोड पहचानें"));
    header(t("STAMP", "स्टैम्प"));
    choose(
        "orientation",
        t("Orientation", "दिशा"),
        0,
        t("Automatic", "स्वचालित"),
        t("Portrait", "खड़ा"),
        t("Landscape left", "बायाँ"));
    toggle("appLogo", t("Pinshot mark", "Pinshot लोगो"));
    toggle("indicator", t("Camera indicator", "कैमरा संकेतक"));
    toggle("military", t("24-hour clock", "24 घंटे की घड़ी"));
    toggle("number", t("Number photos", "फ़ोटो क्रमांक"));
    line(
        t("Company logo   ›", "कंपनी लोगो   ›"),
        () -> {
          sheet.dismiss();
          a.logoDialog();
        });
    line(
        t("Note, job & check-in label   ›", "नोट और प्रोजेक्ट   ›"),
        () -> {
          sheet.dismiss();
          a.project();
        });
    header(t("STORAGE & REPORTS", "संग्रह और रिपोर्ट"));
    toggle("original", t("Keep original JPEG", "बिना स्टैम्प भी सहेजें"));
    Switch share = toggle("share", t("Share after capture", "फ़ोटो साझा करें"));
    Switch mail = toggle("email", t("Email after capture", "ईमेल करें"));
    share.setOnClickListener(
        v -> {
          if (share.isChecked()) mail.setChecked(false);
        });
    mail.setOnClickListener(
        v -> {
          if (mail.isChecked()) share.setChecked(false);
        });
    line(
        t("Email recipient   ›", "ईमेल पता   ›"),
        () -> {
          LinearLayout l = a.form();
          EditText f = a.field(l, "Email", a.prefs.getString("to", ""));
          new AlertDialog.Builder(a)
              .setTitle("Email recipient")
              .setView(l)
              .setPositiveButton(
                  "Save",
                  (x, y) -> {
                    String email = a.val(f);
                    if (email.isEmpty()
                        || android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches())
                      a.prefs.edit().putString("to", email).apply();
                    else a.msg("Invalid email");
                  })
              .setNegativeButton("Cancel", null)
              .show();
        });
    toggle("hideReports", t("Hide Reports shortcut", "रिपोर्ट बटन छिपाएँ"));
    line(
        t("Create PDF report   ›", "PDF रिपोर्ट बनाएँ   ›"),
        () -> {
          sheet.dismiss();
          a.reports();
        });
    header(t("HELP", "सहायता"));
    line(
        t("How to use", "उपयोग विधि"),
        () ->
            info(
                "Pinshot",
                t(
                    "Wait for a fresh location. Enable the map only if needed. Pick a template and"
                        + " use the folder icon to add a note. Tap the shutter. Use Preview to"
                        + " share or save to your gallery. Long press the viewfinder to open Maps.",
                    "GPS की प्रतीक्षा करें। टेम्पलेट चुनें। फ़ोल्डर में नोट लिखें। फ़ोटो लें और"
                        + " एल्बम से साझा करें। नक्शे के लिए स्क्रीन देर तक दबाएँ।")));
    line(
        "FAQ",
        () ->
            info(
                "FAQ",
                "No map? Check the map switch and your connection. An offline stamp still works"
                    + " with GPS.\n\n"
                    + "No compass? The phone needs a rotation sensor. Direction is approximate.\n\n"
                    + "Where are my files? Export photos before uninstalling. Original copies are"
                    + " saved with camera metadata. Video goes to Movies/Pinshot without a"
                    + " stamp.\n\n"
                    + "Why a shorter address? Long text is shortened to fit the frame."));
    line(
        t("Video tutorials", "वीडियो गाइड"),
        () ->
            new AlertDialog.Builder(a)
                .setItems(new String[] {"Taking a photo", "Making a report"}, (d, i) -> tutorial(i))
                .show());
    header(t("ABOUT", "परिचय"));
    line(
        t("More apps", "अन्य ऐप"),
        () -> a.open(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.framilton.com/"))));
    line(
        t("Rate Pinshot privately", "रेटिंग भेजें"),
        () ->
            new AlertDialog.Builder(a)
                .setTitle("Email feedback to Framilton")
                .setItems(
                    new String[] {"★", "★★", "★★★", "★★★★", "★★★★★"},
                    (d, i) ->
                        a.open(
                            new Intent(
                                Intent.ACTION_SENDTO,
                                Uri.parse(
                                    "mailto:info@framilton.com?subject=Pinshot%20"
                                        + (i + 1)
                                        + "%2F5"))))
                .show());
    line(
        t("Share app", "ऐप साझा करें"),
        () -> {
          try {
            java.io.File target = new java.io.File(Photos.folder(a), "Pinshot.apk");
            target.getParentFile().mkdirs();
            java.nio.file.Files.copy(
                java.nio.file.Paths.get(a.getApplicationInfo().sourceDir),
                target.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            Uri u = Photos.uri(target);
            a.open(
                Intent.createChooser(
                    new Intent(Intent.ACTION_SEND)
                        .setType("application/vnd.android.package-archive")
                        .putExtra(Intent.EXTRA_STREAM, u)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                    "Share Pinshot APK"));
          } catch (Exception e) {
            a.msg("Unable to share app");
          }
        });
    line(
        t("Privacy policy", "गोपनीयता"),
        () ->
            info(
                "Privacy",
                "No account, ads or analytics. GPS and sensors run in the foreground. QR scans stay"
                    + " local unless copied. Maps are optional. Tile requests reveal your area to"
                    + " OpenStreetMap and Android geocoding may send coordinates. Opening Maps"
                    + " shares the location with its handler. Photos and preferences stay in app"
                    + " storage until removed. Uninstalling deletes private copies. Videos and"
                    + " gallery exports may sync. Original JPEGs may include device metadata."
                    + " Recipients can read visible details and location codes. Email opens a"
                    + " chooser for your review. Stamps can be edited and do not prove"
                    + " attendance."));
    line(
        "Pinshot 1.2   ·   MIT",
        () ->
            info(
                "Credits",
                "Pinshot contributors • MIT\n"
                    + "Nayuki QR • MIT\n"
                    + "ZXing • Apache 2.0\n"
                    + "© OpenStreetMap contributors • ODbL\n"
                    + "www.openstreetmap.org/copyright"));
    sheet.show();
  }
}
