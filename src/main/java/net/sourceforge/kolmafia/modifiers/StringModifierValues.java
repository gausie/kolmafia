package net.sourceforge.kolmafia.modifiers;

import java.util.List;

public interface StringModifierValues {
  void copyInto(StringModifierCollection target);

  String getString(StringModifier mod);

  List<String> getList(StringModifier mod);

  boolean contains(StringModifier mod);
}
