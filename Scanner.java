package com.framilton.pinshot;

import android.hardware.Camera;
import com.google.zxing.*;
import com.google.zxing.qrcode.QRCodeReader;
import java.util.Arrays;

@SuppressWarnings("deprecation")
final class Scanner {
  boolean working;
  long last;

  static String decode(byte[] data, int width, int height) {
    try {
      LuminanceSource source =
          new PlanarYUVLuminanceSource(data, width, height, 0, 0, width, height, false);
      return new QRCodeReader()
          .decode(new BinaryBitmap(new com.google.zxing.common.HybridBinarizer(source)))
          .getText();
    } catch (Exception e) {
      return null;
    }
  }

  void check(Main a) {
    Camera camera = a.cam;
    if (working
        || camera == null
        || a.busy
        || !a.hasWindowFocus()
        || !a.flag("scan")
        || android.os.SystemClock.elapsedRealtime() - last < 2500) return;
    last = android.os.SystemClock.elapsedRealtime();
    try {
      Camera.Size size = camera.getParameters().getPreviewSize();
      camera.setOneShotPreviewCallback(
          (data, c) -> {
            if (c != a.cam
                || data == null
                || a.busy
                || working
                || data.length < size.width * size.height) return;
            byte[] y = Arrays.copyOf(data, size.width * size.height);
            working = true;
            Main.network.execute(
                () -> {
                  String s = decode(y, size.width, size.height);
                  a.runOnUiThread(
                      () -> {
                        working = false;
                        if (s == null
                            || s.isEmpty()
                            || c != a.cam
                            || !a.active
                            || !a.hasWindowFocus()
                            || a.busy
                            || !a.flag("scan")) return;
                        last = android.os.SystemClock.elapsedRealtime() + 6000;
                        new android.app.AlertDialog.Builder(a)
                            .setTitle("QR code")
                            .setMessage(s)
                            .setPositiveButton(
                                "Copy",
                                (d, i) ->
                                    a.getSystemService(android.content.ClipboardManager.class)
                                        .setPrimaryClip(
                                            android.content.ClipData.newPlainText("QR", s)))
                            .setNegativeButton("Dismiss", null)
                            .show();
                      });
                });
          });
    } catch (RuntimeException ignored) {
    }
  }
}
