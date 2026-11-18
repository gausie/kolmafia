package net.sourceforge.kolmafia.preferences;

import net.sourceforge.kolmafia.ModifierType;
import net.sourceforge.kolmafia.Modifiers;
import net.sourceforge.kolmafia.modifiers.Lookup;
import net.sourceforge.kolmafia.persistence.ModifierDatabase;

public class PreferenceModifiers {
  private record Evaluated(String raw, Modifiers modifiers) {}

  private final String property;
  private final ModifierType modifierType;
  private volatile Evaluated evaluated = null;

  public PreferenceModifiers(String property, ModifierType modifierType) {
    this.property = property;
    this.modifierType = modifierType;
  }

  public Modifiers get() {
    var raw = Preferences.getString(this.property);
    var current = this.evaluated;
    if (current == null || !current.raw().equals(raw)) {
      current =
          new Evaluated(
              raw,
              ModifierDatabase.evaluatedModifiers(
                  new Lookup(this.modifierType, this.property), raw));
      this.evaluated = current;
    }
    return current.modifiers();
  }
}
