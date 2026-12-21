package com.framilton.pinshot;

import android.content.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import java.util.Locale;

@SuppressWarnings("deprecation")
final class Movie {
  MediaRecorder recorder;
  Uri uri;
  ParcelFileDescriptor file;
  long start;

  boolean running() {
    return recorder != null;
  }

  void begin(Main a) {
    if (a.cam == null || a.busy) return;
    try {
      int[] levels = {
        CamcorderProfile.QUALITY_480P, CamcorderProfile.QUALITY_720P, CamcorderProfile.QUALITY_1080P
      };
      int quality = levels[a.opt("video", 1)];
      if (!CamcorderProfile.hasProfile(a.cameraId, quality)) quality = CamcorderProfile.QUALITY_LOW;
      CamcorderProfile profile = CamcorderProfile.get(a.cameraId, quality);
      boolean sound = a.flag("sound") && a.allowed(android.Manifest.permission.RECORD_AUDIO);
      ContentValues values = new ContentValues();
      values.put("_display_name", "Pinshot_" + System.currentTimeMillis() + ".mp4");
      values.put("relative_path", "Movies/Pinshot");
      values.put("mime_type", "video/mp4");
      values.put("is_pending", 1);
      uri = a.getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values);
      if (uri == null) throw new java.io.IOException();
      file = a.getContentResolver().openFileDescriptor(uri, "rw");
      recorder = new MediaRecorder();
      a.cam.unlock();
      recorder.setCamera(a.cam);
      if (sound) recorder.setAudioSource(MediaRecorder.AudioSource.CAMCORDER);
      recorder.setVideoSource(MediaRecorder.VideoSource.CAMERA);
      recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
      recorder.setVideoSize(profile.videoFrameWidth, profile.videoFrameHeight);
      recorder.setVideoFrameRate(profile.videoFrameRate);
      recorder.setVideoEncodingBitRate(profile.videoBitRate);
      recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
      if (sound) recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
      recorder.setOrientationHint(a.angle());
      recorder.setOutputFile(file.getFileDescriptor());
      recorder.setPreviewDisplay(a.view.getHolder().getSurface());
      recorder.setOnErrorListener(
          (r, w, e) -> {
            if (r == recorder) end(a, false);
          });
      recorder.prepare();
      recorder.start();
      start = SystemClock.elapsedRealtime();
      a.busy = true;
      a.shutter.setText("■");
      a.shutter.setContentDescription("Stop recording");
      a.overlay.setVisibility(4);
      a.refresh();
    } catch (Exception e) {
      end(a, false);
    }
  }

  String elapsed() {
    long s = (SystemClock.elapsedRealtime() - start) / 1000;
    return String.format(Locale.US, "●  %02d:%02d   •   Tap square to stop", s / 60, s % 60);
  }

  void end(Main a, boolean keep) {
    MediaRecorder r = recorder;
    recorder = null;
    if (r != null) {
      try {
        if (keep) r.stop();
      } catch (Exception e) {
        keep = false;
      } finally {
        r.release();
      }
    }
    try {
      if (file != null) file.close();
    } catch (Exception e) {
      keep = false;
    }
    file = null;
    try {
      if (keep) {
        ContentValues v = new ContentValues();
        v.put("is_pending", 0);
        keep = a.getContentResolver().update(uri, v, null, null) == 1;
      }
    } catch (Exception e) {
      keep = false;
    }
    if (!keep && uri != null)
      try {
        a.getContentResolver().delete(uri, null, null);
      } catch (Exception ignored) {
      }
    uri = null;
    a.busy = false;
    a.overlay.setVisibility(0);
    a.shutter.setText("");
    a.shutter.setContentDescription("Take photo");
    a.stop();
    if (a.active) a.start();
    a.refresh();
    a.msg(keep ? "Saved in Movies / Pinshot" : "Video unavailable or too short. Try SD.");
  }
}
