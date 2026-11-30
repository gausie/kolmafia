package net.sourceforge.kolmafia.modifiers;

import java.util.EnumSet;
import java.util.function.Consumer;

public interface BooleanModifierValues {
  void copyInto(BooleanModifierCollection target);

  boolean get(BooleanModifier mod);

  EnumSet<BooleanModifier> raw();

  void forEach(Consumer<? super BooleanModifier> action);
}
