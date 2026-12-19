package com.motivewave.platform.sdk.common;

import com.motivewave.platform.sdk.common.desc.SettingsDescriptor;
import java.util.Set;

/**
 * Only on the test classpath. The desktop Settings constructor requires an
 * initialized UI theme. Use the SDK's real SettingsBase and study descriptors
 * without starting a workspace, connecting a data feed or changing preferences.
 */
public final class Settings extends SettingsBase {
  public Settings(SettingsDescriptor descriptor) {
    super(descriptor);
  }

  public Set<String> getGuides() { return Set.of(); }
  public boolean isBarUpdates() { return false; }
}
