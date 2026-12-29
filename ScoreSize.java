package dev.layerblinker;

/**
 * Measures the scoreboard the server is showing, from the background boxes the game draws behind it,
 * so it can be fitted into the box you chose however long its lines are.
 */
public final class ScoreSize {
	private static boolean measuring;
	private static int minX;
	private static int minY;
	private static int maxX;
	private static int maxY;
	private static int[] natural;
	private static int steadyWidth;
	private static int steadyHeight;
	private static long widestAt;
	private static long tallestAt;

	private ScoreSize() { }

	static void begin() {
		measuring = true;
		minX = minY = Integer.MAX_VALUE;
		maxX = maxY = Integer.MIN_VALUE;
	}

	/** Called for every box drawn; only counts while the scoreboard is being drawn. */
	public static boolean add(int x0, int y0, int x1, int y1) {
		if (!measuring) return false;
		minX = Math.min(minX, Math.min(x0, x1));
		minY = Math.min(minY, Math.min(y0, y1));
		maxX = Math.max(maxX, Math.max(x0, x1));
		maxY = Math.max(maxY, Math.max(y0, y1));
		Config config = Config.current;
		return config != null && !(config.scoreBack && config.backgrounds); // true: don't draw this box
	}

	static void end() {
		measuring = false;
		if (maxX > minX && maxY > minY) natural = new int[] {minX, minY, maxX - minX, maxY - minY};
	}

	/**
	 * {width, height} to size by. Animated scoreboards change width all the time, so it grows at once but
	 * only shrinks after staying smaller for a few seconds; otherwise the text would keep jumping.
	 */
	static int[] steady() {
		long now = System.currentTimeMillis();
		if (natural[2] >= steadyWidth || now - widestAt > 5000) {
			steadyWidth = natural[2];
			widestAt = now;
		}
		if (natural[3] >= steadyHeight || now - tallestAt > 5000) {
			steadyHeight = natural[3];
			tallestAt = now;
		}
		return new int[] {steadyWidth, steadyHeight};
	}

	/** {x, y, width, height} where the game itself would draw it, or null if none has been seen. */
	static int[] natural() {
		return natural;
	}
}
