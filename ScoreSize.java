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

	private ScoreSize() { }

	static void begin() {
		measuring = true;
		minX = minY = Integer.MAX_VALUE;
		maxX = maxY = Integer.MIN_VALUE;
	}

	/** Called for every box drawn; only counts while the scoreboard is being drawn. */
	public static void add(int x0, int y0, int x1, int y1) {
		if (!measuring) return;
		minX = Math.min(minX, Math.min(x0, x1));
		minY = Math.min(minY, Math.min(y0, y1));
		maxX = Math.max(maxX, Math.max(x0, x1));
		maxY = Math.max(maxY, Math.max(y0, y1));
	}

	static void end() {
		measuring = false;
		if (maxX > minX && maxY > minY) natural = new int[] {minX, minY, maxX - minX, maxY - minY};
	}

	/** {x, y, width, height} where the game itself would draw it, or null if none has been seen. */
	static int[] natural() {
		return natural;
	}
}
