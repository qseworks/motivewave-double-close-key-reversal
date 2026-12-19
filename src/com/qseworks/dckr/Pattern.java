package com.qseworks.dckr;

/** Mutually exclusive outcomes for one completed bar. The sign encodes the direction. */
enum Pattern {
  NONE(0, "None"),
  BULLISH(1, "Bullish DCKR"),
  BEARISH(-1, "Bearish DCKR"),
  BULLISH_OUTSIDE(2, "Bullish DCKR + outside bar"),
  BEARISH_OUTSIDE(-2, "Bearish DCKR + outside bar");

  final int code;
  final String label;

  Pattern(int code, String label) {
    this.code = code;
    this.label = label;
  }

  boolean outside() {
    return Math.abs(code) == 2;
  }

  // Only the close of bar t-2 matters. Neither open prices nor later bars are inputs.
  static Pattern classify(double olderClose, double priorHigh, double priorLow, double priorClose,
                          double high, double low, double close) {
    if (!Double.isFinite(olderClose) || !valid(priorHigh, priorLow, priorClose)
        || !valid(high, low, close)) return NONE;

    boolean higherHigh = high > priorHigh;
    boolean lowerLow = low < priorLow;
    if (lowerLow && close > priorClose && close > olderClose) {
      return higherHigh ? BULLISH_OUTSIDE : BULLISH;
    }
    if (higherHigh && close < priorClose && close < olderClose) {
      return lowerLow ? BEARISH_OUTSIDE : BEARISH;
    }
    return NONE;
  }

  private static boolean valid(double high, double low, double close) {
    return Double.isFinite(high) && Double.isFinite(low) && low <= close && close <= high;
  }
}
