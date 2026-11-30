package net.sourceforge.kolmafia.modifiers;

import java.util.List;
import java.util.function.BiConsumer;

public interface DoubleModifierValues {
  void copyInto(DoubleModifierCollection target);

  double getDouble(DoubleModifier mod);

  List<Double> getList(DoubleModifier mod);

  void forEach(BiConsumer<? super DoubleModifier, ? super DoubleOrList> action);
}
