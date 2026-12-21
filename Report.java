package com.framilton.pinshot;

import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import java.io.*;

public final class Report {
  static void write(File[] files, String heading, String note, OutputStream out)
      throws IOException {
    PdfDocument doc = new PdfDocument();
    try {
      for (int i = 0; i < files.length; i++) {
        Bitmap bitmap = Photos.preview(files[i], 1900);
        if (bitmap == null) throw new IOException();
        PdfDocument.Page page =
            doc.startPage(new PdfDocument.PageInfo.Builder(595, 842, i + 1).create());
        Canvas c = page.getCanvas();
        Paint p = new Paint(3);
        p.setColor(0xff101820);
        c.drawRect(0, 0, 595, 76, p);
        p.setColor(Main.MINT);
        c.drawRect(0, 76, 595, 80, p);
        Card.text(c, heading, 32, 48, 520, 23, true, -1);
        float k = Math.min(531f / bitmap.getWidth(), 614f / bitmap.getHeight());
        float w = k * bitmap.getWidth(), h = k * bitmap.getHeight();
        c.drawBitmap(
            bitmap, null, new RectF((595 - w) / 2, 406 - h / 2, (595 + w) / 2, 406 + h / 2), p);
        Card.text(c, note.replace('\n', ' '), 32, 745, 531, 13, false, Color.DKGRAY);
        Card.text(c, "PINSHOT     /     PHOTO REPORT", 32, 810, 400, 10, true, 0xff344154);
        Card.text(c, (i + 1) + " / " + files.length, 506, 810, 60, 12, true, Color.BLACK);
        doc.finishPage(page);
        bitmap.recycle();
      }
      doc.writeTo(out);
    } finally {
      doc.close();
    }
  }
}
