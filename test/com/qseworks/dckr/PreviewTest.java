package com.qseworks.dckr;

import com.motivewave.platform.sdk.common.Defaults;
import com.motivewave.platform.sdk.common.DrawContext;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import javax.imageio.ImageIO;

import static com.qseworks.dckr.ChartTest.*;
import static com.qseworks.dckr.StudyTest.check;

/** Hand the study's real SDK marker objects to Java2D over four synthetic price series. */
final class PreviewTest {
  private static final Color INK = new Color(0x172E40);
  private static final Color MUTED = new Color(0x546D7E);
  private static final Color LINE = new Color(0xCBD8DF);

  static void render(List<Example> fixtures) throws Exception {
    var img = new BufferedImage(2160, 840, BufferedImage.TYPE_INT_RGB);
    var g = img.createGraphics();
    g.scale(2, 2);
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setColor(new Color(0xF7FAFB));
    g.fillRect(0, 0, 1080, 420);
    g.setColor(LINE);
    g.drawLine(540, 28, 540, 352);
    g.drawLine(36, 364, 1044, 364);
    for (int j = 0; j < 2; j++) {
      int left = j * 530 + 40;
      text(g, j == 0 ? "Standard" : "Outside bar combination", left, 45, INK, 25, true);
      text(g, j == 0 ? "Only one extreme breaks the preceding range."
          : "Both extremes break the preceding range.", left, 72, MUTED, 17, false);
      for (int k = 0; k < 2; k++) {
        var c = new ChartTest(fixtures.get(2 * j + k));
        c.load();
        check(c.figures() == 1, "one marker per preview");
        panel(g, c, left + k * 238);
      }
    }
    text(g, "Synthetic bars", 40, 398, INK, 16, true);
    text(g, "Dashed lines show the second bar’s high and low. The numbers are closing prices.",
        182, 398, MUTED, 16, false);
    g.dispose();
    ImageIO.write(img, "png", new File("build/examples.png"));
    System.out.println("Drawing passed: four SDK markers rendered to build/examples.png.");
  }

  private static int y(double price) { return 216 - (int) Math.round((price - 100) * 7); }

  private static void panel(Graphics2D g, ChartTest chart, int left) {
    var last = chart.bars.getLast();
    boolean bull = chart.codes[2] > 0;
    Color accent = new Color(bull ? 0x047964 : 0xBE432C);
    var prior = chart.bars.get(1);
    g.setColor(new Color(0xE6EDF1));
    g.fillRect(left + 69, y(prior.high()), 132, y(prior.low()) - y(prior.high()));
    g.setColor(new Color(0x849CAC));
    g.setStroke(new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1, new float[]{4, 4}, 0));
    for (int height : new int[]{y(prior.high()), y(prior.low())}) g.drawLine(left + 69, height, left + 201, height);
    g.setStroke(new BasicStroke(2));
    for (int i = 0; i < chart.bars.size(); i++) {
      var b = chart.bars.get(i);
      int x = left + 22 + 70 * i;
      g.setColor(i == 2 ? accent : MUTED);
      g.drawLine(x, y(b.high()), x, y(b.low()));
      boolean rising = b.open() < b.close();
      int top = Math.min(y(b.open()), y(b.close()));
      int height = Math.abs(y(b.open()) - y(b.close()));
      var border = g.getColor();
      if (rising) g.setColor(Color.WHITE);
      g.fillRect(x - 9, top, 18, height);
      g.setColor(border);
      g.drawRect(x - 9, top, 18, height);
      text(g, String.valueOf((int) b.close()), x + 15, y(b.close()) + 5, border, 15, true);
    }
    var marker = chart.marker();
    var defaults = proxy(Defaults.class, (p, m, args) -> INK);
    var draw = proxy(DrawContext.class, (p, m, args) -> switch (m.getName()) {
      case "getDefaults" -> defaults;
      case "getDataContext" -> chart.context;
      case "isSelected" -> false;
      default -> throw new AssertionError(m);
    });
    check(marker.getTime() == last.start(), "preview time");
    var pen = (Graphics2D) g.create();
    pen.translate(left + 162, y(marker.getValue()) + (bull ? 7 : -7));
    pen.scale(1.6, 1.6);
    marker.setGraphLocation(new Point2D.Double(0, 0));
    marker.layout(draw);
    marker.draw(pen, draw);
    check(marker.getBounds() != null && !marker.getBounds().isEmpty(), "SDK marker bounds");
    pen.dispose();
    text(g, bull ? "Bullish" : "Bearish", left + 20, 336, accent, 19, true);
    text(g, (bull ? "+" : "") + chart.codes[2], left + 151, 336, INK, 19, true);
  }

  private static void text(Graphics2D g, String value, int x, int y, Color color, int size, boolean bold) {
    g.setFont(new Font("SansSerif", bold ? Font.BOLD : Font.PLAIN, size));
    g.setColor(color);
    g.drawString(value, x, y);
  }
}
