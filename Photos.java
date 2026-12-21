package com.framilton.pinshot;

import android.content.*;
import android.database.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import java.io.*;
import java.util.*;

public class Photos extends ContentProvider {
  static final String AUTH = "com.framilton.pinshot.photos";

  static File folder(Context ctx) {
    return new File(ctx.getFilesDir(), "shots");
  }

  static File[] list(Context ctx) {
    File[] files = folder(ctx).listFiles(f -> valid(f.getName()) && f.isFile());
    if (files == null) return new File[0];
    Arrays.sort(files, Comparator.reverseOrder());
    return files;
  }

  static boolean valid(String name) {
    return name != null && name.matches("Pinshot_[0-9]{13}_[0-9a-f]{8}[.]jpg");
  }

  static Uri uri(File file) {
    return new Uri.Builder().scheme("content").authority(AUTH).appendPath(file.getName()).build();
  }

  static File store(Context ctx, Bitmap image, long now, int quality) throws IOException {
    File dir = folder(ctx);
    if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("No folder");
    File target =
        new File(
            dir, "Pinshot_" + now + "_" + UUID.randomUUID().toString().substring(0, 8) + ".jpg");
    File temp = File.createTempFile("capture", ".tmp", dir);
    try {
      try (FileOutputStream out = new FileOutputStream(temp)) {
        if (!image.compress(Bitmap.CompressFormat.JPEG, quality, out))
          throw new IOException("JPEG encoding");
        out.getFD().sync();
      }
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inJustDecodeBounds = true;
      BitmapFactory.decodeFile(temp.getPath(), o);
      if (o.outWidth != image.getWidth()
          || o.outHeight != image.getHeight()
          || !temp.renameTo(target)) throw new IOException("JPEG validation");
      return target;
    } finally {
      temp.delete();
    }
  }

  // Preserve the camera's compressed image data. Only adjust the orientation tag.
  static File original(Context ctx, byte[] jpeg, long now, int angle) throws IOException {
    File dir = folder(ctx);
    if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("No folder");
    File dest =
        new File(
            dir, "Pinshot_" + now + "_" + UUID.randomUUID().toString().substring(0, 8) + ".jpg");
    File temp = File.createTempFile("original", ".tmp", dir);
    try {
      try (FileOutputStream out = new FileOutputStream(temp)) {
        out.write(jpeg);
        out.getFD().sync();
      }
      android.media.ExifInterface exif = new android.media.ExifInterface(temp);
      int orientation = new int[] {1, 6, 3, 8}[Math.floorMod(angle, 360) / 90];
      exif.setAttribute(android.media.ExifInterface.TAG_ORIENTATION, Integer.toString(orientation));
      exif.saveAttributes();
      BitmapFactory.Options bounds = new BitmapFactory.Options();
      bounds.inJustDecodeBounds = true;
      BitmapFactory.decodeFile(temp.getPath(), bounds);
      if (bounds.outWidth <= 0 || !temp.renameTo(dest)) throw new IOException("Original JPEG");
      return dest;
    } finally {
      temp.delete();
    }
  }

  static Bitmap preview(File f, int max) {
    try {
      return ImageDecoder.decodeBitmap(
          ImageDecoder.createSource(f),
          (decoder, info, src) -> {
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            int longest = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
            if (longest > max) decoder.setTargetSampleSize((longest + max - 1) / max);
          });
    } catch (IOException | RuntimeException | OutOfMemoryError error) {
      return null;
    }
  }

  static synchronized Uri export(Context ctx, File file) throws Exception {
    ContentResolver r = ctx.getContentResolver();
    SharedPreferences registry = ctx.getSharedPreferences("exports", 0);
    String prev = registry.getString(file.getName(), null);
    if (prev != null) {
      try (InputStream in = r.openInputStream(Uri.parse(prev))) {
        if (in != null) return Uri.parse(prev);
      } catch (FileNotFoundException | SecurityException missing) {
      }
    }
    ContentValues v = new ContentValues();
    v.put(MediaStore.Images.Media.DISPLAY_NAME, file.getName());
    v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
    v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Pinshot");
    v.put(MediaStore.Images.Media.IS_PENDING, 1);
    v.put(MediaStore.Images.Media.DATE_TAKEN, file.lastModified());
    Uri u = r.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
    if (u == null) throw new IOException("Gallery unavailable");
    try {
      try (InputStream in = new FileInputStream(file);
          OutputStream out = r.openOutputStream(u)) {
        if (out == null) throw new IOException();
        byte[] buf = new byte[65536];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
      }
      v.clear();
      v.put(MediaStore.Images.Media.IS_PENDING, 0);
      if (r.update(u, v, null, null) != 1) throw new IOException();
      registry.edit().putString(file.getName(), u.toString()).commit();
      return u;
    } catch (Exception e) {
      r.delete(u, null, null);
      throw e;
    }
  }

  public boolean onCreate() {
    return true;
  }

  private File resolve(Uri u) {
    if (!AUTH.equals(u.getAuthority())
        || u.getPathSegments().size() != 1
        || (!valid(u.getLastPathSegment()) && !"Pinshot.apk".equals(u.getLastPathSegment())))
      throw new IllegalArgumentException();
    return new File(folder(getContext()), u.getLastPathSegment());
  }

  public String getType(Uri u) {
    resolve(u);
    return "Pinshot.apk".equals(u.getLastPathSegment())
        ? "application/vnd.android.package-archive"
        : "image/jpeg";
  }

  public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
    if (!"r".equals(mode)) throw new SecurityException();
    return ParcelFileDescriptor.open(resolve(uri), ParcelFileDescriptor.MODE_READ_ONLY);
  }

  public Cursor query(Uri u, String[] projection, String s, String[] args, String order) {
    File f = resolve(u);
    if (projection == null)
      projection = new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
    MatrixCursor c = new MatrixCursor(projection);
    if (f.exists()) {
      MatrixCursor.RowBuilder row = c.newRow();
      for (String key : projection) {
        if (OpenableColumns.DISPLAY_NAME.equals(key)) row.add(f.getName());
        else if (OpenableColumns.SIZE.equals(key)) row.add(f.length());
        else row.add(null);
      }
    }
    return c;
  }

  public Uri insert(Uri u, ContentValues v) {
    throw new UnsupportedOperationException();
  }

  public int update(Uri u, ContentValues v, String s, String[] a) {
    throw new UnsupportedOperationException();
  }

  public int delete(Uri u, String s, String[] a) {
    throw new UnsupportedOperationException();
  }
}
