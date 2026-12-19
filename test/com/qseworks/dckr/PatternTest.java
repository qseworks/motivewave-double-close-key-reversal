package com.qseworks.dckr;

import static com.qseworks.dckr.Pattern.*;

final class PatternTest {
  private static int checks;

  private static void expect(Pattern want, double older, double prior, double high, double low, double close) {
    Pattern actual = classify(older, 108, 96, prior, high, low, close);
    if (actual != want) throw new AssertionError(want + " vs " + actual);
    checks++;
  }

  static void run() {
    expect(BULLISH, 101, 99, 106, 94, 104);
    expect(BEARISH, 101, 105, 109, 98, 100);
    expect(BULLISH_OUTSIDE, 101, 99, 110, 94, 104);
    expect(BEARISH_OUTSIDE, 101, 105, 110, 94, 100);
    expect(NONE, 101, 99, 110, 96, 104);  // no lower low
    expect(NONE, 101, 105, 108, 94, 100); // no higher high
    expect(BULLISH, 101, 99, 108, 94, 104);  // equal opposite extreme
    expect(BEARISH, 101, 105, 110, 96, 100);
    expect(NONE, 104, 99, 110, 94, 104);  // equals t-2
    expect(NONE, 100, 105, 110, 94, 100);
    expect(NONE, 101, 104, 110, 94, 104); // equals t-1
    expect(NONE, 101, 100, 110, 94, 100);
    expect(NONE, 105, 99, 110, 94, 104);  // outside but only one close
    expect(NONE, 99, 105, 110, 94, 100);
    expect(NONE, 101, 99, 107, 97, 104);  // inside bar
    expect(NONE, 101, 99, 110, 94, Double.NaN);
    expect(NONE, Double.NEGATIVE_INFINITY, 99, 110, 94, 104);
    expect(NONE, 101, 99, 102, 94, 104); // malformed high
    expect(NONE, 101, 99, Double.POSITIVE_INFINITY, 94, 104);
    expect(BULLISH_OUTSIDE, 101, 99, Math.nextUp(108.0), Math.nextDown(96.0), Math.nextUp(101.0));

    // Exhaust every valid pair of ranges and three closes on a five-price grid.
    for (int a = -2; a <= 2; a++)
      for (int l = -2; l <= 2; l++) for (int h = l; h <= 2; h++) for (int b = l; b <= h; b++)
        for (int low = -2; low <= 2; low++) for (int high = low; high <= 2; high++)
          for (int c = low; c <= high; c++) {
            int direction = c > Math.max(a, b) && low < l ? 1 :
                c < Math.min(a, b) && high > h ? -1 : 0;
            int expected = direction * (low < l && high > h ? 2 : 1);
            int actual = classify(a, h, l, b, high, low, c).code;
            if (actual != expected) throw new AssertionError("Unexpected grid result");
            checks++;
          }
    System.out.println("Classifier passed: " + checks + " cases, including equality, gaps and negative prices.");
  }
}
