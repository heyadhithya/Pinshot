package com.framilton.pinshot;

import android.content.*;
import android.graphics.*;
import android.location.*;
import java.io.*;
import java.net.*;

final class Stamp {
  static Bitmap tile(Context ctx, int x, int y) throws Exception {
    String path = "15/" + Math.floorMod(x, 32768) + "/" + y + ".png";
    File f = new File(ctx.getCacheDir(), path.replace('/', '_'));
    if (f.exists() && System.currentTimeMillis() - f.lastModified() < 604800000L) {
      Bitmap cached = BitmapFactory.decodeFile(f.getPath());
      if (cached != null) return cached;
    }
    HttpURLConnection conn =
        (HttpURLConnection) new URL("https://tile.openstreetmap.org/" + path).openConnection();
    conn.setRequestProperty("User-Agent", "Pinshot/1.2 (Android; com.framilton.pinshot)");
    conn.setConnectTimeout(1800);
    conn.setReadTimeout(1800);
    try (InputStream in = conn.getInputStream()) {
      Bitmap b = BitmapFactory.decodeStream(in);
      if (b == null) throw new IOException();
      try (FileOutputStream out = new FileOutputStream(f)) {
        b.compress(Bitmap.CompressFormat.PNG, 100, out);
      }
      return b;
    } finally {
      conn.disconnect();
    }
  }

  static Bitmap streets(Context ctx, Location l) throws Exception {
    if (Math.abs(l.getLatitude()) > 85) return null;
    double x = Geo.tileX(l.getLongitude()), y = Geo.tileY(l.getLatitude());
    Bitmap b = Bitmap.createBitmap(224, 224, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    for (int i = (int) Math.floor(x - 112. / 256); i <= Math.floor(x + 112. / 256); i++)
      for (int j = (int) Math.floor(y - 112. / 256); j <= Math.floor(y + 112. / 256); j++) {
        if (Thread.interrupted()) throw new InterruptedException();
        c.drawBitmap(
            tile(ctx, i, j),
            Math.round(112 + (i - x) * 256),
            Math.round(112 + (j - y) * 256),
            null);
      }
    return b;
  }

  static File save(Context ctx, byte[] jpeg, int rotation, Card card) throws IOException {
    BitmapFactory.Options opts = new BitmapFactory.Options();
    opts.inJustDecodeBounds = true;
    BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, opts);
    opts.inJustDecodeBounds = false;
    opts.inSampleSize = 1;
    while (Math.max(opts.outWidth, opts.outHeight) / opts.inSampleSize > 4200
        || (long) opts.outWidth * opts.outHeight / opts.inSampleSize / opts.inSampleSize
            > Math.min(13000000L, Runtime.getRuntime().maxMemory() / 14)) opts.inSampleSize *= 2;
    Bitmap raw = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, opts);
    if (raw == null) throw new IOException("Camera JPEG");
    Matrix m = new Matrix();
    m.postRotate(rotation);
    RectF bounds = new RectF(0, 0, raw.getWidth(), raw.getHeight());
    m.mapRect(bounds);
    m.postTranslate(-bounds.left, -bounds.top);
    Bitmap image =
        Bitmap.createBitmap(
            Math.round(bounds.width()), Math.round(bounds.height()), Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(image);
    c.drawBitmap(raw, m, null);
    raw.recycle();
    try {
      if (card.original) card.clean = Photos.original(ctx, jpeg, card.now - 1, rotation);
      try {
        card.render(c, image.getWidth(), image.getHeight());
        return Photos.store(ctx, image, card.now, card.quality);
      } catch (IOException | RuntimeException | OutOfMemoryError error) {
        if (card.clean != null) card.clean.delete();
        throw error;
      }
    } finally {
      image.recycle();
    }
  }
}
