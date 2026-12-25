package local.jarvis.desk;

import java.util.Arrays;

/** The same uncovered and covered values are replayed through the dashboard in hands.cjs. */
public final class FrameMeterTest {
    public static void main(String[] args) {
        FrameMeter meter = new FrameMeter();
        for (int[] size : new int[][]{{96,72}, {176,144}, {320,240}, {640,480}, {1280,720}}) {
            int w = size[0], h = size[1];
            byte[] frame = new byte[w * h * 3 / 2];
            Arrays.fill(frame, (byte) 128);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int tile = (x * 24 / w + y * 18 / h) % 2;
                    frame[y * w + x] = (byte)(102 + 16 * tile);
                }
            }
            assert meter.measure(frame, w, h, 1000).equals("1000,110,160,128,128");
            if (w == 320 && h == 240) {
                // Occlude just 10 x 10 or 8 x 8 of 24 x 18 cells. Leave most of the view intact.
                for (int span : new int[]{10, 8}) {
                    byte[] partial = frame.clone();
                    for (int y = 0; y < h; y++) {
                        for (int x = 0; x < w; x++) {
                            if (Math.abs(2 * (x * 24 / w) - 23) >= span ||
                                    Math.abs(2 * (y * 18 / h) - 17) >= span) continue;
                            partial[y * w + x] = 85;
                            int vu = w * h + (y / 2) * w + (x & ~1);
                            partial[vu] = (byte)145;
                            partial[vu + 1] = 112;
                        }
                    }
                    assert meter.measure(partial, w, h, 1050).equals(span == 10 ?
                            "1050,104,129,131,124" : "1050,106,141,130,125");
                }
            }
            Arrays.fill(frame, 0, w * h, (byte)40);
            for (int i = w * h; i < frame.length; i += 2) {
                frame[i] = (byte)145;
                frame[i + 1] = (byte)112;
            }
            assert meter.measure(frame, w, h, 1100).equals("1100,40,0,145,112");
            try {
                meter.measure(new byte[8], w, h, 1200);
                throw new AssertionError("Truncated preview accepted");
            } catch (IllegalArgumentException expected) {}
        }
        System.out.println("PASS NV21 brightness, detail, colour, buffer reuse and truncated frames.");
    }
}
