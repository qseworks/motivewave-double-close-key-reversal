package com.qseworks.dckr;

import com.motivewave.platform.sdk.common.*;
import com.motivewave.platform.sdk.common.desc.DiscreteDescriptor;
import com.motivewave.platform.sdk.common.desc.MarkerDescriptor;
import com.motivewave.platform.sdk.common.desc.ValueDescriptor;
import com.motivewave.platform.sdk.draw.Marker;
import com.motivewave.platform.sdk.study.Study;
import com.motivewave.platform.sdk.study.StudyHeader;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

@StudyHeader(
    namespace = "com.qseworks", id = "QSE_DCKR", menu = "Price Patterns",
    name = "Double-Close Key Reversal (DCKR)", label = "DCKR",
    desc = "Marks completed double-close key reversals and their outside-bar combinations.",
    overlay = true, signals = true, supportsBarUpdates = false, barUpdatesByDefault = false)
public final class DoubleCloseKeyReversal extends Study {
  static final String MODE = "mode";
  static final String BOTH = "BOTH", STANDARD = "STANDARD", OUTSIDE = "OUTSIDE";
  enum Values { PATTERN }

  @Override public void initialize(Defaults defaults) {
    var sd = createSD();
    var tab = sd.addTab("General");
    tab.addGroup("Patterns").addRow(new DiscreteDescriptor(MODE, "Show", BOTH, List.of(
        new NVP("Both", BOTH), new NVP("Standard only (non-outside)", STANDARD),
        new NVP("Outside only", OUTSIDE))));
    sd.addQuickSettings(MODE);

    var markers = tab.addGroup("Markers");
    var rd = createRD();
    rd.setLabelSettings(MODE);
    rd.exportValue(new ValueDescriptor(Values.PATTERN, Enums.ValueType.INTEGER, "DCKR code"));
    for (var pattern : Pattern.values()) {
      if (pattern == Pattern.NONE) continue;
      var type = pattern.outside() ? Enums.MarkerType.DIAMOND : Enums.MarkerType.TRIANGLE;
      var fill = pattern.code > 0 ? new Color(0x0DB89A) : new Color(0xF26B55);
      var size = pattern.outside() ? Enums.Size.LARGE : Enums.Size.MEDIUM;
      markers.addRow(new MarkerDescriptor(pattern.name(), pattern.label, type, size,
          fill, new Color(0x192C3B), true, true));
      rd.declareSignal(pattern, pattern.label);
    }
    setMinBars(3);
  }

  private record Tail(DataSeries series, int index, long start, long limit, boolean complete, Marker marker) {}
  private Tail tail;

  // A cursor is independent of figure state. Rewinds, settings changes and history
  // prepends may rebuild the same bars, but must not re-arm a delivered close.
  private record Chart(String symbol, BarSize bars, boolean rth) {}
  private record Cursor(Chart chart, long start, int sequence) {}
  private Cursor live, replay;

  @Override public synchronized void clearState() {
    super.clearState();
    tail = null;
  }

  @Override public void onSettingsUpdated(DataContext ctx) {
    recalculate(ctx);
  }

  @Override public synchronized void onNewDataSeries(DataContext ctx) {
    tail = null;
    super.onNewDataSeries(ctx);
  }

  @Override public synchronized void onDataSeriesMoved(DataContext ctx) {
    super.onDataSeriesMoved(ctx);
    if (ctx.isReplayMode() && (tail == null || replayLimit(ctx) != tail.limit)) calculateValues(ctx);
  }

  /** A live update never creates a provisional signal. Invalidate a rewound chart if needed. */
  @Override public synchronized void onBarUpdate(DataContext ctx) {
    setDataContext(ctx);
    var s = ctx.getDataSeries();
    if (tail == null) return;
    long limit = replayLimit(ctx);
    if (tail.series != s || s.size() <= tail.index || s.getStartTime(tail.index) != tail.start
        || limit < tail.limit || (tail.complete && !closed(s, tail.index, limit))) {
      calculateValues(ctx);
    }
  }

  /** Rebuild from the chart's bars. History, reloads and settings changes never signal. */
  @Override protected synchronized void calculateValues(DataContext ctx) {
    var series = ctx.getDataSeries();
    boolean seed = tail == null || tail.series != series || ctx.isLoadingData();
    tail = null;
    var figures = new ArrayList<Marker>();
    if (series != null) {
      String mode = getSettings().getString(MODE, BOTH);
      long limit = replayLimit(ctx);
      int newestClosed = -1;
      int size = series.size();
      for (int i = 0; i < size; i++) {
        boolean complete = closed(series, i, limit);
        if (complete) newestClosed = i;
        Pattern pattern = evaluate(series, i, complete, mode);
        Marker marker = marker(series, i, pattern);
        if (marker != null) figures.add(marker);
        if (i == size - 1) tail = new Tail(series, i, series.getStartTime(i), limit, complete, marker);
      }
      if (seed && newestClosed >= 0) advance(ctx, series, newestClosed);
    }
    setFigures(figures);
  }

  /** Only the SDK close callback can submit an alert. No historical iteration calls signal(). */
  @Override public synchronized void onBarClose(DataContext ctx) {
    setDataContext(ctx);
    var series = ctx.getDataSeries();
    if (series == null || series.size() == 0) {
      clearState();
      return;
    }
    int i = series.size() - 1;
    long start = series.getStartTime(i);
    long limit = replayLimit(ctx);
    boolean complete = closed(series, i, limit);
    boolean fresh = complete && advance(ctx, series, i);
    Pattern pattern = evaluate(series, i, complete, getSettings().getString(MODE, BOTH));

    if (tail == null || tail.series != series || tail.index != i || tail.start != start
        || tail.limit != limit) {
      calculateValues(ctx);
    } else {
      var marker = marker(series, i, pattern);
      beginFigureUpdate();
      try {
        if (tail.marker != null) removeFigure(tail.marker);
        if (marker != null) addFigure(marker);
        tail = new Tail(series, i, start, limit, complete, marker);
      } finally {
        endFigureUpdate();
      }
    }
    if (fresh && pattern != Pattern.NONE && !ctx.isLoadingData()
        && ctx.isSignalEnabled(pattern) && !series.isSignalTriggered(i, pattern)) {
      ctx.signal(i, pattern, pattern.label, series.getClose(i));
    }
  }

  private static long replayLimit(DataContext ctx) {
    long now = ctx.isReplayMode() ? ctx.getCurrentTime() : 0;
    return now > 0 ? now : Long.MAX_VALUE;
  }

  private static boolean closed(DataSeries series, int i, long limit) {
    return series.isBarComplete(i) && (limit == Long.MAX_VALUE ||
        (series.getStartTime(i) <= limit && series.getEndTime(i) <= limit));
  }

  private static Pattern evaluate(DataSeries s, int i, boolean complete, String mode) {
    Pattern p = Pattern.NONE;
    if (complete && i >= 2 && s.isBarComplete(i - 1) && s.isBarComplete(i - 2)) {
      p = Pattern.classify(s.getClose(i - 2), s.getHigh(i - 1), s.getLow(i - 1),
          s.getClose(i - 1), s.getHigh(i), s.getLow(i), s.getClose(i));
      if ((STANDARD.equals(mode) && p.outside()) || (OUTSIDE.equals(mode) && !p.outside())) {
        p = Pattern.NONE;
      }
    }
    s.setInt(i, Values.PATTERN, p.code);
    s.setComplete(i, complete);
    return p;
  }

  private Marker marker(DataSeries s, int i, Pattern p) {
    if (p == Pattern.NONE) return null;
    var style = getSettings().getMarker(p.name());
    if (style == null || !style.isEnabled()) return null;
    boolean up = p.code > 0;
    var point = new Coordinate(s.getStartTime(i), up ? s.getLow(i) : s.getHigh(i));
    var marker = new Marker(point, up ? Enums.Position.BOTTOM : Enums.Position.TOP, style, p.label);
    marker.setOffsetPixels(5);
    return marker;
  }

  private boolean advance(DataContext ctx, DataSeries s, int i) {
    var instrument = ctx.getInstrument();
    var chart = new Chart(instrument == null ? "" : instrument.getSymbol(), s.getBarSize(), ctx.isRTH());
    long start = s.getStartTime(i);
    // Several non-time-based bars can start in the same millisecond.
    int sequence = 0;
    while (sequence < i && s.getStartTime(i - sequence - 1) == start) sequence++;
    boolean inReplay = ctx.isReplayMode();
    Cursor last = inReplay ? replay : live;
    if (last != null && last.chart.equals(chart)
        && (start < last.start || (start == last.start && sequence <= last.sequence))) return false;
    var cursor = new Cursor(chart, start, sequence);
    if (inReplay) replay = cursor;
    else live = cursor;
    return true;
  }
}
