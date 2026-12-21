package com.framilton.pinshot;

import android.graphics.*;
import android.location.*;
import android.os.*;
import io.nayuki.qrcodegen.QrCode;
import java.text.SimpleDateFormat;
import java.util.*;

final class Card {
  static final String[] styles = {
    "Time", "Classic", "Advanced", "Scan Location", "Compass", "Universal", "Reporting", "Brand"
  };
  Location loc;
  Bitmap map, logo, code;
  java.io.File clean;
  int quality = 94;
  boolean original, appLogo;
  float magnetic = -1;
  String note = "", lens = "", event = "Check in";
  Locale locale = Locale.ENGLISH;
  String city = "", street = "", country = "", brand = "", project = "";
  int style, serial, heading = -1;
  boolean military, number, simulated;
  long now;

  static long clock() {
    if (Build.VERSION.SDK_INT >= 33)
      try {
        return SystemClock.currentNetworkTimeClock().millis();
      } catch (RuntimeException unavailable) {
      }
    return System.currentTimeMillis();
  }

  static String coords(Location l) {
    return String.format(Locale.US, "Lat %.6f°  Long %.6f°", l.getLatitude(), l.getLongitude());
  }

  static String url(Location l) {
    return String.format(
        Locale.US,
        "https://www.google.com/maps/search/?api=1&query=%.6f%%2C%.6f",
        l.getLatitude(),
        l.getLongitude());
  }

  static Bitmap qr(Location l) {
    QrCode q = QrCode.encodeText(url(l), QrCode.Ecc.MEDIUM);
    int n = q.size + 8;
    Bitmap b = Bitmap.createBitmap(n * 6, n * 6, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    c.drawColor(-1);
    Paint p = new Paint();
    for (int i = 0; i < q.size; i++)
      for (int j = 0; j < q.size; j++)
        if (q.getModule(i, j)) c.drawRect(24 + i * 6, 24 + j * 6, 30 + i * 6, 30 + j * 6, p);
    return b;
  }

  String fmt(String pattern) {
    return new SimpleDateFormat(pattern, locale).format(new Date(now));
  }

  static void text(
      Canvas c, String s, float x, float y, float width, float size, boolean bold, int color) {
    Paint p = new Paint(3);
    p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    p.setTextSize(size);
    p.setColor(color);
    if (p.measureText(s) > width)
      p.setTextSize(Math.max(size * .8f, size * width / p.measureText(s)));
    int n = p.breakText(s, true, width, null);
    if (n < s.length()) s = s.substring(0, Math.max(0, n - 2)) + "…";
    c.drawText(s, x, y, p);
  }

  static String join(String... values) {
    ArrayList<String> list = new ArrayList<>();
    for (String s : values) if (s != null && !s.isEmpty() && !list.contains(s)) list.add(s);
    return String.join(" · ", list);
  }

  static String flag(String code) {
    if (code == null || !code.matches("[A-Z]{2}")) return "";
    return new String(new int[] {127397 + code.charAt(0), 127397 + code.charAt(1)}, 0, 2);
  }

  static void pin(Canvas c, float x, float y) {
    Paint p = new Paint(1);
    p.setColor(0xffdb3036);
    c.drawCircle(x, y - 22, 18, p);
    Path t = new Path();
    t.moveTo(x - 16, y - 15);
    t.lineTo(x, y + 10);
    t.lineTo(x + 16, y - 15);
    t.close();
    c.drawPath(t, p);
    p.setColor(0xff8e1c22);
    c.drawCircle(x, y - 22, 7, p);
  }

  void render(Canvas c, int w, int h) {
    String extra =
        join(
            style == 7 ? "" : brand,
            project,
            number ? String.format(Locale.US, "#%04d", serial) : "");
    String footer = join(appLogo ? "◉ Pinshot" : "", lens, simulated ? "MOCK GPS" : "");
    boolean clock = style == 0 || style == 2, compass = style == 4, brandHeader = style == 7;
    int header = clock ? 102 : brandHeader ? 92 : style == 5 ? 64 : 0;
    int height =
        header
            + 248
            + (style == 2 || compass ? 44 : 0)
            + (extra.isEmpty() ? 0 : 44)
            + (note.isEmpty() ? 0 : 44)
            + (footer.isEmpty() ? 0 : 44);
    c.save();
    float scale = Math.min(w / 1000f, h * .46f / height);
    c.translate((w - 1000 * scale) / 2, h - (height + 22) * scale);
    c.scale(scale, scale);
    Paint p = new Paint(3);
    p.setColor(0xe310171c);
    c.drawRoundRect(30, 0, 970, height, 24, 24, p);
    String time = fmt(military ? "HH:mm" : "hh:mm a");
    if (clock) {
      text(c, time, 56, 73, 286, 65, true, -1);
      p.setColor(Main.MINT);
      c.drawRect(357, 19, 362, 88, p);
      text(c, fmt("dd MMMM yyyy"), 390, 49, 540, 40, true, -1);
      text(c, fmt("EEEE   'GMT'XXX"), 390, 87, 535, 31, false, -1);
    } else if (style == 5) {
      p.setColor(Main.MINT);
      c.drawRoundRect(54, 21, 65, 58, 5, 5, p);
      text(c, fmt("EEEE, dd MMMM yyyy"), 85, 53, 567, 35, true, -1);
      text(c, time + "   " + fmt("Z"), 674, 53, 267, 33, true, Main.MINT);
    } else if (brandHeader) {
      if (logo != null) drawLogo(c, 96, 48, 72);
      text(
          c,
          brand.isEmpty() ? "Pinshot" : brand,
          logo == null ? 56 : 151,
          65,
          logo == null ? 878 : 775,
          48,
          true,
          -1);
      p.setColor(Main.MINT);
      c.drawRect(56, 90, 944, 93, p);
    }
    int y = header + 14;
    boolean tile = style != 0 && style != 7;
    int left = tile ? 290 : 56;
    if (tile) {
      c.save();
      c.translate(52, y);
      if (compass) {
        p.setColor(0xff26383e);
        c.drawCircle(108, 90, 85, p);
        for (int i = 0; i < 36; i++) {
          p.setColor(i % 9 == 0 ? Main.MINT : 0xff839797);
          p.setStrokeWidth(3);
          c.drawLine(108, 9, 108, i % 9 == 0 ? 26 : 17, p);
          c.rotate(10, 108, 90);
        }
        if (heading >= 0) {
          c.save();
          c.rotate(heading, 108, 90);
          p.setColor(Main.MINT);
          Path arrow = new Path();
          arrow.moveTo(108, 19);
          arrow.lineTo(96, 44);
          arrow.lineTo(120, 44);
          arrow.close();
          c.drawPath(arrow, p);
          c.restore();
          text(c, heading + "°", 64, 106, 100, 42, true, -1);
          String[] dirs = {"North", "NE", "East", "SE", "South", "SW", "West", "NW"};
          text(c, "Facing " + dirs[((heading + 22) / 45) % 8], 12, 213, 208, 30, true, -1);
        } else text(c, "No sensor", 35, 100, 153, 31, true, -1);
      } else {
        int side = style == 6 ? 166 : 218;
        if (style == 6) {
          p.setColor(0xff167159);
          c.drawRoundRect(0, 0, 218, 45, 10, 10, p);
          text(c, event, 13, 33, 193, 30, true, -1);
          c.translate(26, 52);
        }
        if (map != null) {
          c.drawBitmap(map, null, new Rect(0, 0, side, side), p);
          pin(c, side / 2, side / 2);
          p.setColor(0xe41b2022);
          c.drawRect(0, side - 32, side, side, p);
          text(c, "© OpenStreetMap", 4, side - 8, side - 8, 22, true, -1);
        } else {
          p.setColor(0xff24363d);
          c.drawRoundRect(0, 0, side, side, 13, 13, p);
          if (loc != null) pin(c, side / 2, side / 2 - 13);
          text(
              c,
              loc == null ? "NO GPS" : "±" + Math.round(loc.getAccuracy()) + " m",
              21,
              side - 26,
              side - 36,
              34,
              true,
              -1);
        }
      }
      c.restore();
    }
    int right = 944;
    if (style == 3 && code != null) {
      p.setFilterBitmap(false);
      c.drawBitmap(code, null, new Rect(726, y, 944, y + 218), p);
      right = 709;
    }
    if (compass && map != null) {
      c.save();
      c.translate(790, y);
      c.scale(.7f, .7f);
      c.drawBitmap(map, null, new Rect(0, 0, 218, 218), p);
      pin(c, 109, 109);
      p.setColor(0xdd000000);
      c.drawRect(0, 182, 218, 218, p);
      text(c, "© OpenStreetMap", 5, 209, 208, 24, true, -1);
      c.restore();
      right = 776;
    }
    int width = right - left;
    boolean badge = logo != null && !brandHeader && style != 3 && !compass;
    if (badge) drawLogo(c, 896, y + 49, 88);
    String name = city.isEmpty() ? (loc == null ? "Location unavailable" : "GPS location") : city;
    text(
        c,
        name + " " + flag(country),
        left,
        y + 47,
        width - (badge ? 107 : 0),
        style == 3 ? 32 : 43,
        true,
        -1);
    text(
        c,
        street.isEmpty()
            ? (loc == null
                ? "Time only"
                : style == 3
                    ? "Scan to open map"
                    : clock || style == 5
                        ? "Street address unavailable"
                        : "GPS accuracy ±" + Math.round(loc.getAccuracy()) + " m")
            : street,
        left,
        y + 97,
        width - (badge ? 107 : 0),
        32,
        false,
        -1);
    text(
        c,
        loc == null ? "No coordinates" : coords(loc),
        left,
        y + 151,
        width,
        Math.min(35, width / 16f),
        false,
        Main.MINT);
    String bottom = fmt("dd MMM yyyy") + "   " + time + "   " + fmt("Z");
    if (clock || style == 5) {
      bottom =
          loc == null
              ? "Time only"
              : join(
                  loc.hasAltitude() && style != 2
                      ? "Altitude " + Math.round(loc.getAltitude()) + " m"
                      : "",
                  loc.getProvider() != null
                      ? loc.getProvider().toUpperCase(Locale.US) + " fix"
                      : "Location fix",
                  "±" + Math.round(loc.getAccuracy()) + " m");
    }
    text(c, bottom, left, y + 202, width, Math.min(32, width / 14f), false, -1);
    y += 248;
    if (style == 2 || compass) {
      text(
          c,
          join(
              compass && loc != null ? "±" + Math.round(loc.getAccuracy()) + " m" : "",
              loc != null && loc.hasAltitude() ? "Alt " + Math.round(loc.getAltitude()) + " m" : "",
              heading >= 0 ? "Azimuth " + heading + "°" : "",
              magnetic >= 0 ? String.format(Locale.US, "%.1f μT", magnetic) : ""),
          56,
          y + 16,
          880,
          32,
          true,
          Main.MINT);
      y += 44;
    }
    for (String s : new String[] {extra, note, footer})
      if (!s.isEmpty()) {
        text(c, s, 56, y + 16, 880, 32, true, -1);
        y += 44;
      }
    c.restore();
  }

  void drawLogo(Canvas c, float x, float y, float size) {
    float k = size / Math.max(logo.getWidth(), logo.getHeight()),
        a = logo.getWidth() * k / 2,
        b = logo.getHeight() * k / 2;
    c.drawBitmap(logo, null, new RectF(x - a, y - b, x + a, y + b), new Paint(3));
  }
}
