package net.sourceforge.kolmafia;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.sourceforge.kolmafia.modifiers.BitmapModifier;
import net.sourceforge.kolmafia.modifiers.BitmapModifierValues;
import net.sourceforge.kolmafia.modifiers.BooleanModifier;
import net.sourceforge.kolmafia.modifiers.BooleanModifierValues;
import net.sourceforge.kolmafia.modifiers.DerivedModifier;
import net.sourceforge.kolmafia.modifiers.DoubleModifier;
import net.sourceforge.kolmafia.modifiers.DoubleModifierValues;
import net.sourceforge.kolmafia.modifiers.Lookup;
import net.sourceforge.kolmafia.modifiers.Modifier;
import net.sourceforge.kolmafia.modifiers.StringModifier;
import net.sourceforge.kolmafia.modifiers.StringModifierValues;
import net.sourceforge.kolmafia.persistence.ModifierDatabase;

public abstract sealed class ModifiersView permits Modifiers, ModifiersSnapshot {
  public abstract boolean isVariable();

  public abstract ModifiersSnapshot toSnapshot();

  public Modifiers toBuilder() {
    return new Modifiers(this);
  }

  public abstract Lookup getLookup();

  abstract Map<Modifier, ModifierExpression> expressions();

  abstract DoubleModifierValues doubleValues();

  abstract BooleanModifierValues booleanValues();

  abstract BitmapModifierValues bitmapValues();

  abstract StringModifierValues stringValues();

  abstract DoubleModifierValues accumulatorValues();

  public Map<DerivedModifier, Integer> predict() {
    Map<DerivedModifier, Integer> rv = new EnumMap<>(DerivedModifier.class);

    int mus = KoLCharacter.getBaseMuscle();
    int mys = KoLCharacter.getBaseMysticality();
    int mox = KoLCharacter.getBaseMoxie();

    String equalize = this.getString(StringModifier.EQUALIZE);
    if (equalize.startsWith("Mus")) {
      mys = mox = mus;
    } else if (equalize.startsWith("Mys")) {
      mus = mox = mys;
    } else if (equalize.startsWith("Mox")) {
      mus = mys = mox;
    } else if (equalize.startsWith("High")) {
      int high = Math.max(Math.max(mus, mys), mox);
      mus = mys = mox = high;
    }

    String mus_equalize = this.getString(StringModifier.EQUALIZE_MUSCLE);
    if (mus_equalize.startsWith("Mys")) {
      mus = mys;
    } else if (mus_equalize.startsWith("Mox")) {
      mus = mox;
    }
    String mys_equalize = this.getString(StringModifier.EQUALIZE_MYST);
    if (mys_equalize.startsWith("Mus")) {
      mys = mus;
    } else if (mys_equalize.startsWith("Mox")) {
      mys = mox;
    }
    String mox_equalize = this.getString(StringModifier.EQUALIZE_MOXIE);
    if (mox_equalize.startsWith("Mus")) {
      mox = mus;
    } else if (mox_equalize.startsWith("Mys")) {
      mox = mys;
    }

    int mus_limit = (int) this.getDouble(DoubleModifier.MUS_LIMIT);
    if (mus_limit > 0 && mus > mus_limit) {
      mus = mus_limit;
    }
    int mys_limit = (int) this.getDouble(DoubleModifier.MYS_LIMIT);
    if (mys_limit > 0 && mys > mys_limit) {
      mys = mys_limit;
    }
    int mox_limit = (int) this.getDouble(DoubleModifier.MOX_LIMIT);
    if (mox_limit > 0 && mox > mox_limit) {
      mox = mox_limit;
    }

    rv.put(
        DerivedModifier.BUFFED_MUS,
        mus
            + (int) this.getDouble(DoubleModifier.MUS)
            + (int) Math.ceil(this.getDouble(DoubleModifier.MUS_PCT) * mus / 100.0));
    rv.put(
        DerivedModifier.BUFFED_MYS,
        mys
            + (int) this.getDouble(DoubleModifier.MYS)
            + (int) Math.ceil(this.getDouble(DoubleModifier.MYS_PCT) * mys / 100.0));
    rv.put(
        DerivedModifier.BUFFED_MOX,
        mox
            + (int) this.getDouble(DoubleModifier.MOX)
            + (int) Math.ceil(this.getDouble(DoubleModifier.MOX_PCT) * mox / 100.0));

    String mus_buffed_floor = this.getString(StringModifier.FLOOR_BUFFED_MUSCLE);
    if (mus_buffed_floor.startsWith("Mys")) {
      var mod = rv.get(DerivedModifier.BUFFED_MYS);
      if (mod > rv.get(DerivedModifier.BUFFED_MUS)) {
        rv.put(DerivedModifier.BUFFED_MUS, mod);
      }
    } else if (mus_buffed_floor.startsWith("Mox")) {
      var mod = rv.get(DerivedModifier.BUFFED_MOX);
      if (mod > rv.get(DerivedModifier.BUFFED_MUS)) {
        rv.put(DerivedModifier.BUFFED_MUS, mod);
      }
    }
    String mys_buffed_floor = this.getString(StringModifier.FLOOR_BUFFED_MYST);
    if (mys_buffed_floor.startsWith("Mus")) {
      var mod = rv.get(DerivedModifier.BUFFED_MUS);
      if (mod > rv.get(DerivedModifier.BUFFED_MYS)) {
        rv.put(DerivedModifier.BUFFED_MYS, mod);
      }
    } else if (mys_buffed_floor.startsWith("Mox")) {
      var mod = rv.get(DerivedModifier.BUFFED_MOX);
      if (mod > rv.get(DerivedModifier.BUFFED_MYS)) {
        rv.put(DerivedModifier.BUFFED_MYS, mod);
      }
    }
    String mox_buffed_floor = this.getString(StringModifier.FLOOR_BUFFED_MOXIE);
    if (mox_buffed_floor.startsWith("Mus")) {
      var mod = rv.get(DerivedModifier.BUFFED_MUS);
      if (mod > rv.get(DerivedModifier.BUFFED_MOX)) {
        rv.put(DerivedModifier.BUFFED_MOX, mod);
      }
    } else if (mox_buffed_floor.startsWith("Mys")) {
      var mod = rv.get(DerivedModifier.BUFFED_MYS);
      if (mod > rv.get(DerivedModifier.BUFFED_MOX)) {
        rv.put(DerivedModifier.BUFFED_MOX, mod);
      }
    }

    int hpbase;
    int hp;
    int buffedHP;
    if (KoLCharacter.isVampyre()) {
      hpbase = KoLCharacter.getBaseMuscle();
      hp = hpbase + (int) this.getDouble(DoubleModifier.HP);
      buffedHP = Math.max(hp, mus);
    } else if (KoLCharacter.inZootomist()) {
      hpbase = rv.get(DerivedModifier.BUFFED_MUS) + 3;
      hp = hpbase + (int) this.getDouble(DoubleModifier.HP);
      buffedHP = Math.max(hp, mus);
    } else if (KoLCharacter.inRobocore()) {
      hpbase = 30;
      hp = hpbase + (int) this.getDouble(DoubleModifier.HP);
      buffedHP = hp;
    } else if (KoLCharacter.isGreyGoo()) {
      hpbase =
          (int) KoLCharacter.getBaseMaxHP()
              - (int) KoLCharacter.currentNumericModifier(DoubleModifier.HP);
      hp = hpbase + (int) this.getDouble(DoubleModifier.HP);
      buffedHP = hp;
    } else {
      hpbase = rv.get(DerivedModifier.BUFFED_MUS) + 3;
      double C = KoLCharacter.isMuscleClass() ? 1.5 : 1.0;
      double hpPercent = this.getDouble(DoubleModifier.HP_PCT);
      hp =
          (int) Math.ceil(hpbase * (C + hpPercent / 100.0))
              + (int) this.getDouble(DoubleModifier.HP);
      buffedHP = Math.max(hp, mus);
    }
    rv.put(DerivedModifier.BUFFED_HP, buffedHP);

    int mpbase;
    int mp;
    int buffedMP;
    if (KoLCharacter.isGreyGoo()) {
      mpbase =
          (int) KoLCharacter.getBaseMaxMP()
              - (int) KoLCharacter.currentNumericModifier(DoubleModifier.MP);
      mp = mpbase + (int) this.getDouble(DoubleModifier.MP);
      buffedMP = mp;
    } else {
      mpbase = rv.get(DerivedModifier.BUFFED_MYS);
      if (this.getBoolean(BooleanModifier.MOXIE_CONTROLS_MP)
          || (this.getBoolean(BooleanModifier.MOXIE_MAY_CONTROL_MP)
              && rv.get(DerivedModifier.BUFFED_MOX) > mpbase)) {
        mpbase = rv.get(DerivedModifier.BUFFED_MOX);
      }
      double C = KoLCharacter.isMysticalityClass() ? 1.5 : 1.0;
      double mpPercent = this.getDouble(DoubleModifier.MP_PCT);
      mp =
          (int) Math.ceil(mpbase * (C + mpPercent / 100.0))
              + (int) this.getDouble(DoubleModifier.MP);
      buffedMP = Math.max(mp, mys);
    }
    rv.put(DerivedModifier.BUFFED_MP, buffedMP);

    return rv;
  }

  public double getNumeric(final Modifier modifier) {
    if (modifier instanceof DoubleModifier db) {
      return getDouble(db);
    } else if (modifier instanceof DerivedModifier db) {
      return getDerived(db);
    } else if (modifier instanceof BitmapModifier bm) {
      return getBitmap(bm);
    } else {
      return 0.0;
    }
  }

  private double derivePrismaticDamage() {
    double damage = this.doubleValues().getDouble(DoubleModifier.COLD_DAMAGE);
    damage = Math.min(damage, this.doubleValues().getDouble(DoubleModifier.HOT_DAMAGE));
    damage = Math.min(damage, this.doubleValues().getDouble(DoubleModifier.SLEAZE_DAMAGE));
    damage = Math.min(damage, this.doubleValues().getDouble(DoubleModifier.SPOOKY_DAMAGE));
    damage = Math.min(damage, this.doubleValues().getDouble(DoubleModifier.STENCH_DAMAGE));
    return damage;
  }

  private double cappedCombatRate() {
    // Combat Rate has diminishing returns beyond + or - 25%
    double rate = this.doubleValues().getDouble(DoubleModifier.COMBAT_RATE);
    if (rate > 75.0) {
      return 35.0;
    }
    if (rate > 25.0) {
      double extra = rate - 25.0;
      return 25.0 + Math.floor(extra / 5.0);
    }
    if (rate < -75.0) {
      return -35.0;
    }
    if (rate < -25.0) {
      double extra = rate + 25.0;
      return -25.0 + Math.ceil(extra / 5.0);
    }
    return rate;
  }

  public double getDouble(final Modifier modifier) {
    if (modifier == DoubleModifier.PRISMATIC_DAMAGE) {
      return this.derivePrismaticDamage();
    }
    if (modifier == DoubleModifier.RAW_COMBAT_RATE) {
      return this.doubleValues().getDouble(DoubleModifier.COMBAT_RATE);
    }
    if (modifier == DoubleModifier.COMBAT_RATE) {
      return this.cappedCombatRate();
    }

    if (modifier == null) {
      return 0.0;
    }

    if (modifier instanceof DoubleModifier dm) {
      // An individual modifier (one that is a member of a combined modifier, e.g. "Stench
      // Resistance" as part of "All Resistance") may be provided both by its own explicit entry
      // and by an explicitly-stored combined modifier. Sum those contributions.
      if (dm.getSubsumed().length == 0) {
        double value = this.doubleValues().getDouble(dm);
        for (var parent : DoubleModifier.subsuming(dm)) {
          if (parent == DoubleModifier.BETTER_DIVER) {
            // "Makes you a better diver" applies to each penalty only if underwater
            value +=
                this.doubleValues().getDouble(parent)
                    * (Modifiers.getCurrentEnvironment().isUnderwater() ? 1.0 : 0.0);
          } else {
            value += this.doubleValues().getDouble(parent);
          }
        }
        return value;
      }
      var value = this.doubleValues().getDouble(dm);
      // A combined modifier (like "Hat/Pants Drop") may be stored explicitly.
      // If it isn't present, derive it from the modifiers it subsumes.
      if (dm.getSubsumed().length > 0 && value == 0.0) {
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (var sub : dm.getSubsumed()) {
          double subValue = this.getDouble(sub);
          min = Math.min(min, subValue);
          max = Math.max(max, subValue);
        }
        // If the sub-modifiers straddle zero, the combined effect cancels out.
        // Otherwise take the most extreme (lowest) value.
        return min < 0.0 && max > 0.0 ? 0.0 : min;
      }
      return value;
    }

    return 0.0;
  }

  public List<Double> getDoubles(final DoubleModifier modifier) {
    if (modifier == null) return List.of();

    return this.doubleValues().getList(modifier);
  }

  public int getRawBitmap(final BitmapModifier modifier) {
    if (modifier == null) {
      return 0;
    }

    return this.bitmapValues().get(modifier);
  }

  public int getBitmap(final BitmapModifier modifier) {
    if (modifier == null) {
      return 0;
    }

    int n = this.bitmapValues().get(modifier);
    // Count the bits:
    if (n == 0) return 0;
    n = ((n & 0xAAAAAAAA) >>> 1) + (n & 0x55555555);
    n = ((n & 0xCCCCCCCC) >>> 2) + (n & 0x33333333);
    n = ((n & 0xF0F0F0F0) >>> 4) + (n & 0x0F0F0F0F);
    n = ((n & 0xFF00FF00) >>> 8) + (n & 0x00FF00FF);
    n = ((n & 0xFFFF0000) >>> 16) + (n & 0x0000FFFF);

    return modifier == BitmapModifier.CLOWNINESS ? 25 * n : n;
  }

  public double getDerived(final DerivedModifier modifier) {
    return this.predict().get(modifier);
  }

  public boolean getBoolean(final BooleanModifier modifier) {
    if (modifier == null) {
      return false;
    }

    return this.booleanValues().get(modifier);
  }

  /**
   * Get all boolean values matching a given mask.
   *
   * <p>Used in Evaluator to test whether an evaluation should be marked as failed.
   */
  public EnumSet<BooleanModifier> getBooleans(final EnumSet<BooleanModifier> mask) {
    var bools = this.booleanValues().raw();
    bools.retainAll(mask);
    return bools;
  }

  public String getString(final Modifier modifier) {
    if (modifier == null) {
      return "";
    }

    // Can't cache this as expressions can be dependent on things
    // that can change within a session, like character level.
    if (modifier == StringModifier.EVALUATED_MODIFIERS) {
      return ModifierDatabase.evaluateModifiers(
              this.getLookup(), this.stringValues().getString(StringModifier.MODIFIERS))
          .toString();
    }

    if (modifier instanceof StringModifier sm) {
      return this.stringValues().getString(sm);
    }

    return "";
  }

  public List<String> getStrings(final StringModifier modifier) {
    if (modifier == null) return List.of();

    return this.stringValues().getList(modifier);
  }

  public boolean hasString(final StringModifier modifier) {
    return modifier != null && this.stringValues().contains(modifier);
  }

  public double getAccumulator(final DoubleModifier modifier) {
    if (modifier == null) {
      // For now, make it obvious that something went wrong
      return -9999.0;
    }
    return this.accumulatorValues().getDouble(modifier);
  }

  public boolean hasUnarmedBonus() {
    for (ModifierExpression expression : this.expressions().values()) {
      if (expression.usesUnarmed()) {
        return true;
      }
    }

    return false;
  }

  @Override
  public String toString() {
    return this.getString(StringModifier.MODIFIERS);
  }
}
