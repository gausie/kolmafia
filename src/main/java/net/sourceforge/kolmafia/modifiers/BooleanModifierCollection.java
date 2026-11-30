package net.sourceforge.kolmafia.modifiers;

import java.util.EnumSet;
import java.util.function.Consumer;

public final class BooleanModifierCollection implements BooleanModifierValues {
  private final EnumSet<BooleanModifier> booleans = EnumSet.noneOf(BooleanModifier.class);

  public void reset() {
    this.booleans.clear();
  }

  public void set(BooleanModifierCollection source) {
    this.booleans.clear();
    this.booleans.addAll(source.booleans);
  }

  @Override
  public void copyInto(BooleanModifierCollection target) {
    target.set(this);
  }

  @Override
  public boolean get(final BooleanModifier mod) {
    return this.booleans.contains(mod);
  }

  public boolean set(BooleanModifier modifier, boolean value) {
    return value ? this.booleans.add(modifier) : this.booleans.remove(modifier);
  }

  @Override
  public EnumSet<BooleanModifier> raw() {
    return this.booleans.clone();
  }

  @Override
  public void forEach(Consumer<? super BooleanModifier> action) {
    this.booleans.forEach(action);
  }
}
