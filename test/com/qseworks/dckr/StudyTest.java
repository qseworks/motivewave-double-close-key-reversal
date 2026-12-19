package com.qseworks.dckr;

import com.motivewave.platform.sdk.common.*;
import com.qseworks.dckr.ChartTest.Bar;
import java.awt.Color;
import java.util.List;

import static com.qseworks.dckr.ChartTest.*;
import static com.qseworks.dckr.DoubleCloseKeyReversal.*;

public final class StudyTest {
  private static int checks;
  static void check(boolean condition, String message) {
    if (!condition) throw new AssertionError(message);
    checks++;
  }

  public static void main(String[] args) throws Exception {
    PatternTest.run();
    List<Example> fixtures = examples();
    check(fixtures.size() == 6, "fixture count");
    for (var e : fixtures) {
      for (String mode : List.of(BOTH, STANDARD, OUTSIDE)) {
        int code = switch (mode) {
          case STANDARD -> Math.abs(e.code()) == 1 ? e.code() : 0;
          case OUTSIDE -> Math.abs(e.code()) == 2 ? e.code() : 0;
          default -> e.code();
        };
        checkBar(e, mode, code);
      }
    }
    history(fixtures.get(2));
    replay(fixtures.get(2));
    settings(fixtures.get(2));
    specialCases(fixtures.get(2));
    PreviewTest.render(fixtures);
    System.out.println("SDK callback harness passed: " + checks + " checks across six fixtures and three modes.");
  }

  private static void checkBar(Example e, String mode, int code) {
    var c = new ChartTest(e);
    c.forming = true;
    c.load();
    c.mode(mode);
    c.study.onBarOpen(c.context);
    c.study.onBarUpdate(c.context);
    c.study.onBarClose(c.context); // premature callback
    check(!c.complete[2] && c.codes[2] == 0 && c.figures() == 0 && c.signals.isEmpty(), "provisional");
    c.close();
    c.close();
    c.update();
    c.study.recalculate(c.context);
    c.close();
    check(c.complete[0] && c.complete[1] && c.complete[2], "closed bars");
    check(c.codes[0] == 0 && c.codes[1] == 0 && c.codes[2] == code, e.name() + " / " + mode);
    check(c.figures() == (code == 0 ? 0 : 1), "one exclusive marker");
    check(c.signals.size() == c.figures(), "one exclusive signal");
    if (code == 0) return;
    var bar = c.bars.get(2);
    var signal = c.signals.getFirst();
    check(signal.key().code == code && signal.index() == 2 && signal.close() == bar.close()
        && signal.message().equals(signal.key().label), "signal payload");
    var marker = c.marker();
    check(marker.getTime() == bar.start(), "marker time");
    check(marker.getValue() == (code > 0 ? bar.low() : bar.high()), "marker anchor");
    check(marker.getPosition() == (code > 0 ? Enums.Position.BOTTOM : Enums.Position.TOP), "marker side");
    check(marker.getType() == (Math.abs(code) == 2 ? Enums.MarkerType.DIAMOND : Enums.MarkerType.TRIANGLE),
        "marker type");
    check(marker.getPopupMessage(0, 0, null).equals(signal.message()), "marker tooltip");
  }

  private static void history(Example e) {
    var c = new ChartTest(e);
    c.loading = true;
    c.load();
    c.close();
    c.loading = false;
    c.close();
    c.study.clearState();
    check(c.figures() == 0, "clear state");
    c.load();
    c.update();
    c.close();
    check(c.signals.isEmpty() && c.figures() == 1, "history never alerts");
    c.bars.addFirst(new Bar(0, 105, 110, 100, 103));
    c.update();
    c.close();
    check(c.signals.isEmpty() && c.codes[3] == 2 && c.figures() == 1, "history prepend");
    c.bars.set(3, new Bar(3000, 98, 110, 94, 101));
    c.update();
    check(c.codes[3] == 0 && c.figures() == 0, "correction removes stale marker");
    c.bars.set(3, e.bars().getLast());
    c.update();
    c.close();
    check(c.signals.isEmpty() && c.figures() == 1, "correction restores marker silently");
    c.forming = true;
    c.study.onBarUpdate(c.context);
    check(c.figures() == 0 && !c.complete[3] && c.codes[3] == 0, "bar reopened");
    c.close();
    check(c.figures() == 1 && c.signals.isEmpty(), "reopened bar closes once");
    c.bars.clear();
    c.update();
    c.close();
    check(c.figures() == 0 && c.signals.isEmpty(), "empty series");
  }

  private static void replay(Example e) {
    var c = new ChartTest(e);
    c.replay = true;
    c.clock = 3200;
    c.load();
    c.close();
    check(c.figures() == 0 && c.signals.isEmpty() && !c.complete[2], "future close hidden");
    c.clock = 4000;
    c.close();
    c.close();
    check(c.signals.size() == 1 && c.figures() == 1, "replay first pass");
    c.clock = 2500;
    c.study.onDataSeriesMoved(c.context);
    check(c.figures() == 0 && c.codes[2] == 0, "rewind clears future");
    c.study.clearState();
    c.load();
    c.clock = 4000;
    c.close();
    check(c.signals.size() == 1 && c.figures() == 1, "replay same close suppressed");
    c.bars.add(new Bar(4000, 104, 111, 93, 98));
    c.forming = true;
    c.update();
    c.clock = 5000;
    c.close();
    check(c.signals.size() == 2 && c.codes[3] == -2 && c.codes[2] == 2, "new replay close");
    c.clock = 1500;
    c.close();
    check(c.figures() == 0 && c.signals.size() == 2, "rewind without a separate move event");
    c.clock = 5000;
    c.close();
    check(c.figures() == 2 && c.signals.size() == 2, "jump forward restores prior bars");
    c.bars.removeLast();
    c.update();
    c.close();
    check(c.signals.size() == 2 && c.figures() == 1, "truncated replay");
  }

  private static void settings(Example e) {
    var c = new ChartTest(e);
    c.load();
    c.mode(STANDARD);
    check(c.figures() == 0 && c.codes[2] == 0, "mode removes stale marker");
    c.mode(OUTSIDE);
    var style = c.study.getSettings().getMarker(Pattern.BULLISH_OUTSIDE.name());
    c.study.getSettings().set(Pattern.BULLISH_OUTSIDE.name(), style.withFillColor(Color.BLUE));
    c.study.onSettingsUpdated(c.context);
    check(c.figures() == 1 && c.marker().getFillColor().equals(Color.BLUE), "custom color");
    check(c.signals.isEmpty(), "settings never alert");
    c = new ChartTest(e);
    c.forming = true;
    c.load();
    var hidden = new MarkerInfo(style.getType(), style.getSize(), Color.BLUE, Color.BLACK, false);
    c.study.getSettings().set(Pattern.BULLISH_OUTSIDE.name(), hidden);
    c.close();
    check(c.figures() == 0 && c.signals.size() == 1 && c.codes[2] == 2, "independent marker toggle");
  }

  private static void specialCases(Example e) {
    for (int n = 0; n < 3; n++) {
      var c = new ChartTest(e);
      c.forming = true;
      c.load();
      c.enabled = n != 0;
      c.loading = n == 1;
      c.triggered = n == 2;
      c.close();
      c.triggered = false;
      c.loading = false;
      c.enabled = true;
      c.close();
      check(c.signals.isEmpty() && c.figures() == 1, "muted, loading or SDK already triggered");
    }
    var c = new ChartTest(e);
    c.forming = true;
    c.load();
    c.forming = false;
    c.update();
    check(c.signals.isEmpty() && c.figures() == 1, "silent data update before close callback");
    c.close();
    check(c.signals.size() == 1 && c.figures() == 1, "close after data refresh");
    c = new ChartTest(e);
    c.missing = 1;
    c.load();
    check(c.figures() == 0 && c.codes[2] == 0, "incomplete predecessor");
    c.missing = -1;
    c.forming = true;
    c.load();
    c.symbol = "OTHER";
    c.load();
    c.close();
    check(c.signals.size() == 1, "instrument switch resets scope");
    c.bars.add(new Bar(3000, 104, 111, 93, 98));
    c.close();
    c.close();
    check(c.signals.size() == 2 && c.figures() == 2, "distinct same-time bars");
    c.bars.set(3, new Bar(3000, 104, 111, 93, 103));
    c.close();
    check(c.figures() == 1 && c.signals.size() == 2, "repeated close reclassified without alert");
  }
}
