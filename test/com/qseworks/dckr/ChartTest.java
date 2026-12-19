package com.qseworks.dckr;

import com.motivewave.platform.sdk.common.*;
import com.motivewave.platform.sdk.draw.Marker;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static com.qseworks.dckr.DoubleCloseKeyReversal.*;
import static com.qseworks.dckr.StudyTest.check;

/** Synthetic chart that records SDK calls. Unexpected requests (including opens) fail. */
final class ChartTest {
  record Bar(long start, float open, float high, float low, float close) {}
  record Signal(int index, Pattern key, String message, float close) {}
  record Example(String name, List<Bar> bars, int code) {}

  static List<Example> examples() throws Exception {
    var result = new ArrayList<Example>();
    var bars = new ArrayList<Bar>();
    var rows = Files.readAllLines(Path.of("fixtures/examples.csv"));
    for (String line : rows.subList(1, rows.size())) {
      var row = line.split(",");
      long number = Long.parseLong(row[1]);
      bars.add(new Bar(number * 1000, Float.parseFloat(row[2]), Float.parseFloat(row[3]),
          Float.parseFloat(row[4]), Float.parseFloat(row[5])));
      if (number == 3) {
        result.add(new Example(row[0], List.copyOf(bars), Integer.parseInt(row[6])));
        bars.clear();
      }
    }
    return result;
  }

  final DoubleCloseKeyReversal study = new DoubleCloseKeyReversal();
  final List<Signal> signals = new ArrayList<>();
  final List<Bar> bars;
  final int[] codes = new int[64];
  final boolean[] complete = new boolean[64];
  boolean loading, replay, forming, triggered;
  boolean enabled = true;
  long clock = 4000;
  String symbol = "SYNTHETIC";
  int missing = -1;
  final DataSeries series;
  final DataContext context;

  ChartTest(Example e) {
    bars = new ArrayList<>(e.bars);
    var instrument = proxy(Instrument.class, (p, m, a) -> switch (m.getName()) {
      case "getSymbol" -> symbol;
      default -> throw new AssertionError("Unexpected instrument request: " + m);
    });
    series = proxy(DataSeries.class, (p, m, a) -> {
      int i = a != null && a[0] instanceof Integer index ? index : -1;
      return switch (m.getName()) {
        case "size" -> bars.size();
        case "hasData" -> !bars.isEmpty();
        case "getBarSize" -> null;
        case "getStartTime" -> bars.get(i).start;
        case "getEndTime" -> bars.get(i).start + 1000;
        case "getHigh" -> bars.get(i).high;
        case "getLow" -> bars.get(i).low;
        case "getClose" -> bars.get(i).close;
        case "isBarComplete" -> i != missing && (!forming || i != bars.size() - 1);
        case "isSignalTriggered" -> triggered;
        case "setInt" -> {
          check(a[1] == Values.PATTERN, "export key");
          codes[i] = (int) a[2];
          yield null;
        }
        case "setComplete" -> { complete[i] = (boolean) a[1]; yield null; }
        default -> throw new AssertionError("Unexpected series request: " + m);
      };
    });
    context = proxy(DataContext.class, (p, m, a) -> switch (m.getName()) {
      case "getDataSeries" -> series;
      case "getInstrument" -> instrument;
      case "isLoadingData" -> loading;
      case "isReplayMode" -> replay;
      case "isRTH" -> false;
      case "getCurrentTime" -> clock;
      case "isSignalEnabled" -> enabled;
      case "signal" -> {
        signals.add(new Signal((int) a[0], (Pattern) a[1], (String) a[2], (float) a[3]));
        yield null;
      }
      default -> throw new AssertionError("Unexpected context request: " + m);
    });
    study.initialize(null);
    study.getSettings();
  }

  void load() { study.onNewDataSeries(context); }
  void update() { study.onDataSeriesUpdated(context); }
  void close() { forming = false; study.onBarClose(context); }
  void mode(String value) {
    study.getSettings().set(MODE, value);
    study.onSettingsUpdated(context);
  }
  int figures() { return study.getFigures().size(); }
  Marker marker() { return (Marker) study.getFigures().get(0); }

  static <T> T proxy(Class<T> type, InvocationHandler handler) {
    return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
  }
}
