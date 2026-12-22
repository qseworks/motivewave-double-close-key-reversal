package com.qseworks.dckr;

import com.motivewave.platform.sdk.common.Settings;
import com.motivewave.platform.sdk.common.desc.DiscreteDescriptor;
import com.motivewave.platform.sdk.study.Study;
import com.motivewave.platform.sdk.study.StudyHeader;
import java.io.DataInputStream;
import java.nio.file.Path;
import java.util.jar.JarFile;

/** Run with the real SDK first on the classpath, including its desktop Settings class. */
public final class JarTest {
  public static void main(String[] args) throws Exception {
    var file = Path.of(args[0]).toRealPath();
    if (Settings.class.getProtectionDomain().getCodeSource().getLocation().getPath().contains("/tests/")) {
      throw new AssertionError("Settings adapter must be absent during discovery");
    }
    int count = 0;
    try (var jar = new JarFile(file.toFile())) {
      for (var entry : jar.stream().toList()) {
        if (entry.isDirectory()) continue;
        var name = entry.getName();
        if (!name.matches("com/qseworks/dckr/(DoubleCloseKeyReversal|Pattern)(\\$\\w+)?\\.class")) {
          throw new AssertionError("Unexpected JAR content: " + name);
        }
        try (var input = new DataInputStream(jar.getInputStream(entry))) {
          if (input.readInt() != 0xCAFEBABE || input.readInt() != 69) {
            throw new AssertionError("Expected Java 25 bytecode");
          }
        }
        var type = Class.forName(name.replace('/', '.').replace(".class", ""));
        if (!file.equals(Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()).toRealPath())) {
          throw new AssertionError("Loaded a different copy of " + name);
        }
        var header = type.getAnnotation(StudyHeader.class);
        if (header == null) continue;
        count++;
        if (!header.menu().equals("qseworks")) throw new AssertionError("Study menu");
        if (!header.id().equals("QSE_DCKR") || !header.overlay() || !header.signals()
            || header.strategy() || header.supportsBarUpdates()) throw new AssertionError("Study header");
        var study = type.asSubclass(Study.class).getConstructor().newInstance();
        study.initialize(null);
        var rd = study.getRuntimeDescriptor();
        var sd = study.getSettingsDescriptor();
        var mode = (DiscreteDescriptor) sd.getSetting(DoubleCloseKeyReversal.MODE);
        if (study.getMinBars() != 3 || rd.getSignals().size() != 4 || mode.getValues().size() != 3
            || !mode.getDefaultValue().equals("BOTH")
            || rd.getExportedValue(DoubleCloseKeyReversal.Values.PATTERN) == null) {
          throw new AssertionError("Study descriptors");
        }
        for (var p : Pattern.values()) {
          if (p == Pattern.NONE) continue;
          if (!rd.getSignal(p).getLabel().equals(p.label) || sd.getSetting(p.name()) == null) {
            throw new AssertionError("Missing signal or marker: " + p);
          }
        }
      }
    }
    if (count != 1) throw new AssertionError("Expected one study");
    System.out.println("JAR passed: one Java 25 overlay, 3 modes, 4 signals, SDK descriptors, no bundled dependencies.");
  }
}
