package com.framilton.pinshot;

import java.util.Locale;

final class Geo {
  static double tileX(double longitude) {
    return (longitude + 180) / 360 * 32768;
  }

  static double tileY(double latitude) {
    double lat = Math.toRadians(latitude);
    return (1 - Math.log(Math.tan(lat) + 1 / Math.cos(lat)) / Math.PI) * 16384;
  }

  static String format(double latitude, double longitude) {
    return String.format(
        Locale.US,
        "%.6f° %s   %.6f° %s",
        Math.abs(latitude),
        latitude < 0 ? "S" : "N",
        Math.abs(longitude),
        longitude < 0 ? "W" : "E");
  }
}
