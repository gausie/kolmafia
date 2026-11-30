package net.sourceforge.kolmafia.modifiers;

import java.util.function.BiConsumer;

public interface BitmapModifierValues {
  void copyInto(BitmapModifierCollection target);

  Integer get(BitmapModifier mod);

  void forEach(BiConsumer<? super BitmapModifier, ? super Integer> action);
}
