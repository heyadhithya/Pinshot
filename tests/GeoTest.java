package com.framilton.pinshot;

public class GeoTest {
  public static void main(String[] args) {
    assert Geo.tileX(-180) == 0;
    assert Geo.tileX(180) == 32768;
    assert Geo.tileX(0) == 16384;
    assert Math.abs(Geo.tileY(0) - 16384) < 1e-8;
    assert (int) Geo.tileX(80.2707) == 23690;
    assert (int) Geo.tileY(13.0827) == 15182;
    assert Math.abs(Geo.tileY(-45) + Geo.tileY(45) - 32768) < 1e-8;
    assert Geo.format(-1.1234567, -179.2).equals("1.123457° S   179.200000° W");
    assert Geo.format(13.0827, 80.2707).equals("13.082700° N   80.270700° E");
    System.out.println("Geo tests passed");
  }
}
