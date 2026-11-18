package net.sourceforge.kolmafia.preferences;

import java.util.Collections;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

public class UserPreferences {
  final Map<String, Object> values = new ConcurrentHashMap<>();
  final SortedMap<String, byte[]> encodedValues =
      Collections.synchronizedSortedMap(new TreeMap<>());
  PreferencesFile file = null;
}
