package net.sourceforge.kolmafia;

import java.util.Collections;
import java.util.Map;
import net.sourceforge.kolmafia.modifiers.BitmapModifierCollection;
import net.sourceforge.kolmafia.modifiers.BitmapModifierValues;
import net.sourceforge.kolmafia.modifiers.BooleanModifierCollection;
import net.sourceforge.kolmafia.modifiers.BooleanModifierValues;
import net.sourceforge.kolmafia.modifiers.DoubleModifierCollection;
import net.sourceforge.kolmafia.modifiers.DoubleModifierValues;
import net.sourceforge.kolmafia.modifiers.Lookup;
import net.sourceforge.kolmafia.modifiers.Modifier;
import net.sourceforge.kolmafia.modifiers.StringModifierCollection;
import net.sourceforge.kolmafia.modifiers.StringModifierValues;

public final class ModifiersSnapshot extends ModifiersView {
  private final Lookup lookup;
  private final boolean variable;
  private final DoubleModifierCollection doubles;
  private final BooleanModifierCollection booleans;
  private final BitmapModifierCollection bitmaps;
  private final StringModifierCollection strings;
  private final DoubleModifierCollection accumulators;
  private final Map<Modifier, ModifierExpression> expressions;

  ModifiersSnapshot(
      final Lookup lookup,
      final boolean variable,
      final DoubleModifierCollection doubles,
      final BooleanModifierCollection booleans,
      final BitmapModifierCollection bitmaps,
      final StringModifierCollection strings,
      final DoubleModifierCollection accumulators,
      final Map<Modifier, ModifierExpression> expressions) {
    this.lookup = lookup;
    this.variable = variable;
    this.doubles = doubles;
    this.booleans = booleans;
    this.bitmaps = bitmaps;
    this.strings = strings;
    this.accumulators = accumulators;
    this.expressions = expressions == null ? Map.of() : Collections.unmodifiableMap(expressions);
  }

  @Override
  public ModifiersSnapshot toSnapshot() {
    return this;
  }

  @Override
  public boolean isVariable() {
    return this.variable;
  }

  @Override
  public Lookup getLookup() {
    return this.lookup;
  }

  @Override
  Map<Modifier, ModifierExpression> expressions() {
    return this.expressions;
  }

  @Override
  DoubleModifierValues doubleValues() {
    return this.doubles;
  }

  @Override
  BooleanModifierValues booleanValues() {
    return this.booleans;
  }

  @Override
  BitmapModifierValues bitmapValues() {
    return this.bitmaps;
  }

  @Override
  StringModifierValues stringValues() {
    return this.strings;
  }

  @Override
  DoubleModifierValues accumulatorValues() {
    return this.accumulators;
  }
}
