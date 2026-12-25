package local.jarvis.desk;

/** Reduce an NV21 preview to four scene averages. No image data crosses the WebView bridge. */
final class FrameMeter {
    private static final int COLS = 24, ROWS = 18, COUNT = COLS * ROWS;
    private final int[] above = new int[COLS];

    // Sample a few pixels in each cell. Differences between cell means estimate scene detail
    // without treating the front camera's low-light noise as sharp edges.
    String measure(byte[] data, int width, int height, long time) {
        int uv = width * height;
        if (width < COLS * 4 || height < ROWS * 4 || data == null || data.length < uv + uv / 2)
            throw new IllegalArgumentException("Invalid preview");
        int light = 0, edges = 0, red = 0, blue = 0;
        for (int row = 0; row < ROWS; row++) {
            int y = ((2 * row + 1) * height / (2 * ROWS)) & ~1;
            int left = 0;
            for (int col = 0; col < COLS; col++) {
                int x = ((2 * col + 1) * width / (2 * COLS)) & ~1;
                int at = y * width + x;
                int value = ((data[at] & 255) + (data[at + 1] & 255)
                        + (data[at + width] & 255) + (data[at + width + 1] & 255)) / 4;
                light += value;
                if (col > 0) edges += Math.abs(value - left);
                if (row > 0) edges += Math.abs(value - above[col]);
                left = above[col] = value;
                int color = uv + y / 2 * width + x;
                red += data[color] & 255;
                blue += data[color + 1] & 255;
            }
        }
        // Time, mean luminance, edge strength in tenths, mean Cr and Cb.
        return time + "," + light / COUNT + "," + (10 * edges / (2 * COUNT - ROWS - COLS))
                + "," + red / COUNT + "," + blue / COUNT;
    }
}
