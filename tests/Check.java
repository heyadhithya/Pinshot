package com.framilton.pinshot;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.location.*;
import android.os.*;
import android.util.Base64;
import java.io.*;
import java.util.*;

public class Check extends Instrumentation {
  Bundle params;

  public void onCreate(Bundle args) {
    params = args;
    start();
  }

  void log(String s) {
    Bundle b = new Bundle();
    b.putString("stream", "\n" + s + "\n");
    sendStatus(0, b);
  }

  void emit(Bitmap image, String key) {
    ByteArrayOutputStream data = new ByteArrayOutputStream();
    image.compress(Bitmap.CompressFormat.JPEG, 92, data);
    String s = Base64.encodeToString(data.toByteArray(), Base64.NO_WRAP);
    for (int i = 0; i < s.length(); i += 8000)
      log(key + "=" + s.substring(i, Math.min(i + 8000, s.length())));
  }

  public void onStart() {
    Context ctx = getTargetContext();
    List<File> generated = new ArrayList<>();
    try {
      if (params != null
          && (params.containsKey("capture")
              || params.containsKey("video")
              || params.containsKey("ui"))) {
        Main m =
            (Main)
                startActivitySync(
                    new Intent(ctx, Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        log("OPEN");
        if (params.containsKey("video")) {
          SystemClock.sleep(3500);
          android.net.Uri[] film = {null};
          runOnMainSync(
              () -> {
                m.movie.begin(m);
                film[0] = m.movie.uri;
              });
          if (film[0] == null) throw new IOException("Recorder could not start");
          try {
            SystemClock.sleep(6000);
            runOnMainSync(
                () -> {
                  if (m.movie.running()) m.movie.end(m, true);
                });
            android.media.MediaMetadataRetriever reader =
                new android.media.MediaMetadataRetriever();
            try {
              reader.setDataSource(ctx, film[0]);
              String duration =
                  reader.extractMetadata(
                      android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);
              if (duration == null
                  || Long.parseLong(duration) < 200
                  || reader.getFrameAtTime() == null) throw new IOException("Missing video frames");
              log("VIDEO PASS " + duration + " ms");
            } finally {
              reader.release();
            }
          } finally {
            ctx.getContentResolver().delete(film[0], null, null);
            runOnMainSync(m::finish);
          }
          finish(Activity.RESULT_OK, new Bundle());
          return;
        }
        if (params.containsKey("ui")) {
          SystemClock.sleep(3000);
          runOnMainSync(
              () -> {
                Location l = new Location("test");
                l.setLatitude(13.0827);
                l.setLongitude(80.2707);
                l.setAccuracy(5);
                l.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
                m.fix = l;
                m.named = l;
                m.customCity = "Chennai, Tamil Nadu";
                m.customStreet = "Example Street";
                m.refresh();
              });
          SystemClock.sleep(2500);
          emit(getUiAutomation().takeScreenshot(), "CAMERA");
          runOnMainSync(m::templates);
          SystemClock.sleep(3000);
          emit(getUiAutomation().takeScreenshot(), "PICKER");
          sendKeyDownUpSync(4);
          SystemClock.sleep(1000);
          runOnMainSync(m::settings);
          SystemClock.sleep(3000);
          emit(getUiAutomation().takeScreenshot(), "OPTIONS");
          sendKeyDownUpSync(4);
          log("UI PASS");
          runOnMainSync(m::finish);
          finish(Activity.RESULT_OK, new Bundle());
          return;
        }
        int count = Photos.list(ctx).length;
        long limit = SystemClock.elapsedRealtime() + 90000;
        while (SystemClock.elapsedRealtime() < limit) {
          boolean[] ready = {false};
          runOnMainSync(() -> ready[0] = m.cam != null);
          if (ready[0]) break;
          SystemClock.sleep(1000);
        }
        runOnMainSync(
            () -> {
              if (m.cam == null) return;
              Location mock = new Location("test");
              mock.setLatitude(13.0827);
              mock.setLongitude(80.2707);
              mock.setAccuracy(5);
              mock.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
              m.fix = mock;
              m.shutter.performClick();
              m.shutter.performClick();
            });
        limit = SystemClock.elapsedRealtime() + 100000;
        while (SystemClock.elapsedRealtime() < limit && Photos.list(ctx).length == count)
          SystemClock.sleep(1000);
        runOnMainSync(() -> m.finish());
        File[] all = Photos.list(ctx);
        if (all.length != count + 1) throw new IOException("Expected exactly one new photo");
        emit(Photos.preview(all[0], 1100), "PHOTO");
        log("CAPTURE PASS");
      } else {
        Location loc = new Location("test");
        loc.setLatitude(13.0827);
        loc.setLongitude(80.2707);
        loc.setAccuracy(5);
        Bitmap b = Bitmap.createBitmap(720, 960, Bitmap.Config.ARGB_8888);
        b.eraseColor(Color.rgb(131, 169, 182));
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.JPEG, 90, bytes);
        for (int i = 0; i < 9; i++) {
          Card a = new Card();
          a.style = i % 8;
          a.loc = i == 8 ? null : loc;
          a.now = 1797822300000L;
          if (i != 8) {
            a.city = "Chennai, Tamil Nadu, India";
            a.street = "Sample Road, Chennai, Tamil Nadu 600001, India";
            a.country = "IN";
          }
          if (i == 3) a.code = Card.qr(loc);
          a.heading = 170;
          a.magnetic = 52.8f;
          a.note = "Site visit";
          a.original = i == 6;
          a.brand = "Field Office";
          if (i == 1 || i == 3 || i == 6) {
            a.map = Bitmap.createBitmap(224, 224, Bitmap.Config.ARGB_8888);
            a.map.eraseColor(Color.LTGRAY);
            Canvas c = new Canvas(a.map);
            Paint p = new Paint();
            p.setColor(Color.WHITE);
            p.setStrokeWidth(9);
            c.drawLine(0, 56, 224, 162, p);
            c.drawLine(160, 0, 50, 224, p);
          }
          File f = Stamp.save(ctx, bytes.toByteArray(), 0, a);
          generated.add(f);
          if (i == 6) {
            if (a.clean == null || !a.clean.exists()) throw new IOException("Missing original");
            generated.add(a.clean);
            Bitmap clean = BitmapFactory.decodeFile(a.clean.getPath());
            if (Color.red(clean.getPixel(40, 900)) < 100) throw new IOException("Stamped original");
            log("ORIGINAL PASS");
          }
          try (InputStream in = ctx.getContentResolver().openInputStream(Photos.uri(f))) {
            Bitmap saved = BitmapFactory.decodeStream(in);
            if (saved == null
                || saved.getHeight() != 960
                || Color.red(saved.getPixel(40, 900)) > 90) throw new IOException("Missing stamp");
            if (i == 3) {
              byte[] luma = new byte[720 * 960];
              int[] pixels = new int[luma.length];
              saved.getPixels(pixels, 0, 720, 0, 0, 720, 960);
              for (int k = 0; k < luma.length; k++) luma[k] = (byte) Color.green(pixels[k]);
              if (!Card.url(loc).equals(Scanner.decode(luma, 720, 960)))
                throw new IOException("QR unreadable");
              log("QR ROUNDTRIP PASS");
            }
            if (params != null && params.containsKey("samples")) emit(saved, "TEST" + i);
          }
        }
        Card rotated = new Card();
        rotated.now = 1797822300000L;
        rotated.original = true;
        File landscape = Stamp.save(ctx, bytes.toByteArray(), 90, rotated);
        generated.add(landscape);
        generated.add(rotated.clean);
        if (Photos.preview(landscape, 1200).getWidth() != 960
            || Photos.preview(rotated.clean, 1200).getWidth() != 960)
          throw new IOException("Orientation");
        log("ORIENTATION PASS");
        log("TEMPLATES PASS");
        ByteArrayOutputStream report = new ByteArrayOutputStream();
        Report.write(
            new File[] {generated.get(0), generated.get(3)}, "Test", "Test report", report);
        if (!new String(report.toByteArray(), 0, 4).equals("%PDF")) throw new IOException("PDF");
        File temp = File.createTempFile("report", ".pdf", ctx.getCacheDir());
        generated.add(temp);
        try (FileOutputStream out = new FileOutputStream(temp)) {
          report.writeTo(out);
        }
        try (android.graphics.pdf.PdfRenderer pdf =
            new android.graphics.pdf.PdfRenderer(
                ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY))) {
          if (pdf.getPageCount() != 2) throw new IOException("PDF page count");
          try (android.graphics.pdf.PdfRenderer.Page page = pdf.openPage(1)) {
            Bitmap pageBitmap = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888);
            page.render(
                pageBitmap,
                null,
                null,
                android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            if (Color.blue(pageBitmap.getPixel(300, 390)) < 100
                || Color.red(pageBitmap.getPixel(300, 390)) > 200)
              throw new IOException("PDF image missing");
          }
        }
        log("PDF PASS " + report.size());
        try {
          ctx.getContentResolver().openFileDescriptor(Photos.uri(generated.get(0)), "w");
          throw new IOException("Write allowed");
        } catch (SecurityException expected) {
        }
        if (Photos.valid("../logo.png")) throw new IOException("Invalid share path");
        log("PROVIDER PASS");
      }
      finish(Activity.RESULT_OK, new Bundle());
    } catch (Throwable e) {
      log("FAIL " + android.util.Log.getStackTraceString(e));
      finish(Activity.RESULT_CANCELED, new Bundle());
    } finally {
      for (File f : generated) f.delete();
    }
  }
}
