package net.sourceforge.kolmafia.request;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map.Entry;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.sourceforge.kolmafia.AdventureResult;
import net.sourceforge.kolmafia.FamiliarData;
import net.sourceforge.kolmafia.KoLAdventure;
import net.sourceforge.kolmafia.KoLCharacter;
import net.sourceforge.kolmafia.KoLConstants;
import net.sourceforge.kolmafia.KoLConstants.MafiaState;
import net.sourceforge.kolmafia.KoLmafia;
import net.sourceforge.kolmafia.KoLmafiaCLI;
import net.sourceforge.kolmafia.ModifierType;
import net.sourceforge.kolmafia.Modifiers;
import net.sourceforge.kolmafia.RequestThread;
import net.sourceforge.kolmafia.SpecialOutfit;
import net.sourceforge.kolmafia.modifiers.DoubleModifier;
import net.sourceforge.kolmafia.moods.MoodManager;
import net.sourceforge.kolmafia.moods.RecoveryManager;
import net.sourceforge.kolmafia.objectpool.EffectPool;
import net.sourceforge.kolmafia.objectpool.FamiliarPool;
import net.sourceforge.kolmafia.objectpool.ItemPool;
import net.sourceforge.kolmafia.persistence.EffectDatabase;
import net.sourceforge.kolmafia.persistence.ModifierDatabase;
import net.sourceforge.kolmafia.persistence.MonsterDatabase.Element;
import net.sourceforge.kolmafia.preferences.Preferences;
import net.sourceforge.kolmafia.session.EquipmentManager;
import net.sourceforge.kolmafia.utilities.IntOrString;
import net.sourceforge.kolmafia.utilities.StringUtilities;
import net.sourceforge.kolmafia.webui.BasementDecorator.StatBooster;

public class BasementRequest extends AdventureRequest {
  private enum TestType {
    NONE,
    MONSTER,
    REWARD,
    ELEMENT,
    MUSCLE,
    MYSTICALITY,
    MOXIE,
    MPDRAIN,
    HPDRAIN,
  }

  public static class State {
    private int basementLevel = 0;

    private TestType basementTest = TestType.NONE;
    private String basementTestString = "";

    private double basementTestValue = 0;
    private double basementTestCurrent = 0;

    String basementMonster = "";
    private String gauntletString = "";

    private DoubleModifier actualStatNeeded = null;
    private DoubleModifier primaryBoost = null;
    private DoubleModifier secondaryBoost = null;

    private double averageResistanceNeeded = 0.0;
    private Element element1 = Element.NONE, element2 = Element.NONE;
    private int vulnerability = 0;
    private Element goodelement = Element.NONE;
    private AdventureResult goodphial = null;
    private AdventureResult goodeffect = null;
    private Element badelement1 = Element.NONE,
        badelement2 = Element.NONE,
        badelement3 = Element.NONE;
    private AdventureResult badeffect1 = null, badeffect2 = null, badeffect3 = null;

    private final List<AdventureResult> desirableEffects = new ArrayList<>();

    private int level1, level2;
    private double resistance1, resistance2;
    private double expected1, expected2;

    private String lastResponseText = "";
    private String basementErrorMessage = null;
  }

  static State state() {
    return KoLmafia.characterState().basementRequest;
  }

  public static final AdventureResult MUS_EQUAL = EffectPool.get(EffectPool.STABILIZING_OILINESS);
  public static final AdventureResult MYS_EQUAL = EffectPool.get(EffectPool.EXPERT_OILINESS);
  public static final AdventureResult MOX_EQUAL = EffectPool.get(EffectPool.SLIPPERY_OILINESS);

  private static final AdventureResult BLACK_PAINT = EffectPool.get(EffectPool.RED_DOOR_SYNDROME);

  private static final AdventureResult HOT_PHIAL = ItemPool.get(ItemPool.PHIAL_OF_HOTNESS, 1);
  private static final AdventureResult COLD_PHIAL = ItemPool.get(ItemPool.PHIAL_OF_COLDNESS, 1);
  private static final AdventureResult SPOOKY_PHIAL = ItemPool.get(ItemPool.PHIAL_OF_SPOOKINESS, 1);
  private static final AdventureResult STENCH_PHIAL = ItemPool.get(ItemPool.PHIAL_OF_STENCH, 1);
  private static final AdventureResult SLEAZE_PHIAL = ItemPool.get(ItemPool.PHIAL_OF_SLEAZINESS, 1);

  public static final AdventureResult MAX_HOT = EffectPool.get(EffectPool.FIREPROOF_LIPS);
  public static final AdventureResult MAX_COLD = EffectPool.get(EffectPool.FEVER_FROM_THE_FLAVOR);
  public static final AdventureResult MAX_SPOOKY = EffectPool.get(EffectPool.HYPHEMARIFFIC);
  public static final AdventureResult MAX_STENCH = EffectPool.get(EffectPool.CANT_SMELL_NOTHING);
  public static final AdventureResult MAX_SLEAZE = EffectPool.get(EffectPool.HYPEROFFENDED);

  private static final AdventureResult HOT_FORM = EffectPool.get(EffectPool.HOTFORM);
  private static final AdventureResult COLD_FORM = EffectPool.get(EffectPool.COLDFORM);
  private static final AdventureResult SPOOKY_FORM = EffectPool.get(EffectPool.SPOOKYFORM);
  private static final AdventureResult STENCH_FORM = EffectPool.get(EffectPool.STENCHFORM);
  private static final AdventureResult SLEAZE_FORM = EffectPool.get(EffectPool.SLEAZEFORM);

  private static final Pattern BASEMENT_PATTERN = Pattern.compile("Level ([\\d,]+)");

  public static final AdventureResult[] ELEMENT_PHIALS =
      new AdventureResult[] {
        BasementRequest.HOT_PHIAL,
        BasementRequest.COLD_PHIAL,
        BasementRequest.SPOOKY_PHIAL,
        BasementRequest.STENCH_PHIAL,
        BasementRequest.SLEAZE_PHIAL
      };

  public static final AdventureResult[] ELEMENT_FORMS =
      new AdventureResult[] {
        BasementRequest.HOT_FORM,
        BasementRequest.COLD_FORM,
        BasementRequest.SPOOKY_FORM,
        BasementRequest.STENCH_FORM,
        BasementRequest.SLEAZE_FORM
      };

  public static final boolean isElementalImmunity(final String name) {
    for (int j = 0; j < BasementRequest.ELEMENT_FORMS.length; ++j) {
      if (name.equals(BasementRequest.ELEMENT_FORMS[j].getName())) {
        return true;
      }
    }

    return false;
  }

  public static final FamiliarData SANDWORM = new FamiliarData(FamiliarPool.SANDWORM);

  /**
   * Constructs a new <code>/code> which executes an
   * adventure in Fernswarthy's Basement by posting to the provided form,
   * notifying the givenof results (or errors).
   *
   * @param	adventureName	The name of the adventure location
   */
  public BasementRequest(final String adventureName) {
    super(adventureName, "basement.php", "0");
  }

  @Override
  public void run() {
    // Clear the data flags and probe the basement to see what we have.

    this.data.clear();
    super.run();

    // Load up the data variables and switch outfits if it's a fight.
    BasementRequest.checkBasement();

    // If we know we can't pass the test, give an error and bail out now.

    if (state().basementErrorMessage != null) {
      KoLmafia.updateDisplay(MafiaState.ERROR, state().basementErrorMessage);
      return;
    }

    // Decide which action to set. If it's a stat reward, always
    // boost prime stat.
    this.addFormField("action", BasementRequest.getBasementAction(this.responseText));

    // Attempt to pass the test.
    int lastBasementLevel = state().basementLevel;

    super.run();

    // Handle redirection

    if (this.responseCode != 200) {
      // If it was a fight and we won, good.

      if (FightRequest.INSTANCE.responseCode == 200
          && FightRequest.lastResponseText.contains("<!--WINWINWIN-->")) {
        return;
      }

      // Otherwise ... what is this? Refetch the page and see if we passed test.

      this.data.clear();
      super.run();
    }

    // See what basement level we are on now and fail if we've not advanced.

    if (state().basementLevel == lastBasementLevel) {
      KoLmafia.updateDisplay(MafiaState.ERROR, "Failed to pass basement test.");
    }
  }

  @Override
  public void processResults() {
    BasementRequest.checkBasement(false, this.responseText);
  }

  public static final String getBasementAction(final String text) {
    if (text.contains("Got Silk?")) {
      return KoLCharacter.isMoxieClass() ? "1" : "2";
    }
    if (text.contains("Save the Dolls")) {
      return KoLCharacter.isMysticalityClass() ? "1" : "2";
    }
    if (text.contains("Take the Red Pill")) {
      return KoLCharacter.isMuscleClass() ? "1" : "2";
    }
    return "1";
  }

  public static final int getBasementLevel() {
    return state().basementLevel;
  }

  public static void setBasementLevel(final int level) {
    state().basementLevel = level;
  }

  public static final String getBasementLevelName() {
    return "Fernswarthy's Basement (Level " + state().basementLevel + ")";
  }

  public static final String getBasementLevelSummary() {
    switch (state().basementTest) {
      case NONE:
      case MONSTER:
        return "";
      case REWARD:
        return state().basementTestString;
      case ELEMENT:
        {
          BasementRequest.updateElementalResistanceParameters();
          StringBuilder buffer = new StringBuilder(state().basementTestString);
          buffer.append(" Test: +");
          buffer.append(state().level1);
          buffer.append(" ");
          buffer.append(state().element1.toString());
          buffer.append(" ");
          buffer.append(KoLConstants.COMMA_FORMAT.format(state().resistance1));
          buffer.append("%");
          if (state().vulnerability == 1) {
            buffer.append(" (vulnerable) ");
          }
          buffer.append(" (");
          buffer.append(KoLConstants.COMMA_FORMAT.format(state().expected1));
          buffer.append(" hp), +");
          buffer.append(state().level2);
          buffer.append(" ");
          buffer.append(state().element2.toString());
          buffer.append(" ");
          buffer.append(KoLConstants.COMMA_FORMAT.format(state().resistance2));
          buffer.append("%");
          if (state().vulnerability == 2) {
            buffer.append(" (vulnerable) ");
          }
          buffer.append(" (");
          buffer.append(KoLConstants.COMMA_FORMAT.format(state().expected2));
          buffer.append(" hp)");
          return buffer.toString();
        }
      case HPDRAIN:
        {
          BasementRequest.updateHPDrainParameters();
          return state().basementTestString
              + " Test: "
              + KoLConstants.COMMA_FORMAT.format(state().basementTestCurrent)
              + " current, "
              + state().gauntletString
              + " needed";
        }

      case MUSCLE:
        BasementRequest.updateMuscleParameters();
        break;
      case MYSTICALITY:
        BasementRequest.updateMysticalityParameters();
        break;
      case MOXIE:
        BasementRequest.updateMoxieParameters();
        break;
      case MPDRAIN:
        BasementRequest.updateMPDrainParameters();
        break;
    }

    // Stat Test
    return state().basementTestString
        + " Test: "
        + KoLConstants.COMMA_FORMAT.format(state().basementTestCurrent)
        + " current, "
        + KoLConstants.COMMA_FORMAT.format(state().basementTestValue)
        + " needed";
  }

  public static final String getRequirement() {
    if (state().basementTestString.equals("Elemental Resist")) {
      return "<u>"
          + state().basementTestString
          + "</u><br/>Current: +"
          + state().level1
          + " "
          + state().element1.toString()
          + " "
          + KoLConstants.COMMA_FORMAT.format(state().resistance1)
          + "%"
          + (state().vulnerability == 1 ? " (vulnerable) " : "")
          + " ("
          + KoLConstants.COMMA_FORMAT.format(state().expected1)
          + " hp), +"
          + state().level2
          + " "
          + state().element2.toString()
          + " "
          + KoLConstants.COMMA_FORMAT.format(state().resistance2)
          + "%"
          + (state().vulnerability == 2 ? " (vulnerable) " : "")
          + " ("
          + KoLConstants.COMMA_FORMAT.format(state().expected2)
          + " hp)</br>"
          + "Needed: "
          + KoLConstants.COMMA_FORMAT.format(state().averageResistanceNeeded)
          + "% average resistance or "
          + state().goodeffect.getName();
    }

    if (state().basementTestString.startsWith("Monster")) {
      int index = state().basementTestString.indexOf(": ");
      if (index == -1) {
        return "";
      }

      return "<u>Monster</u><br/>" + state().basementTestString.substring(index + 2);
    }

    if (state().basementTestString.equals("Maximum HP")) {
      return "<u>"
          + state().basementTestString
          + "</u><br/>"
          + "Current: "
          + KoLConstants.COMMA_FORMAT.format(state().basementTestCurrent)
          + "<br/>"
          + "Needed: "
          + state().gauntletString;
    }

    return "<u>"
        + state().basementTestString
        + "</u><br/>"
        + "Current: "
        + KoLConstants.COMMA_FORMAT.format(state().basementTestCurrent)
        + "<br/>"
        + "Needed: "
        + KoLConstants.COMMA_FORMAT.format(state().basementTestValue);
  }

  private static void changeBasementOutfit(final String name) {
    // Find desired outfit. Skip "No Change" entry at index 0.
    List<SpecialOutfit> available = EquipmentManager.getCustomOutfits();
    int count = available.size();
    for (int i = 1; i < count; ++i) {
      SpecialOutfit currentTest = available.get(i);
      String currentTestString = currentTest.toString().toLowerCase();

      if (currentTestString.contains(name)) {
        RequestThread.postRequest(new EquipmentRequest(currentTest));
        // Restoring to the original outfit after Basement auto-adventuring is
        // slow and pointless - you're going to want something related to the
        // current outfit to continue, not the original one.
        SpecialOutfit.forgetCheckpoints();
        return;
      }
    }
  }

  private static boolean checkForElementalTest(boolean autoSwitch, final String responseText) {
    if (responseText.contains("<b>Peace, Bra!</b>")) {
      state().element1 = Element.STENCH;
      state().element2 = Element.SLEAZE;

      state().goodelement = state().element2;
      state().goodphial = BasementRequest.SLEAZE_PHIAL;
      state().goodeffect = BasementRequest.SLEAZE_FORM;

      // Stench is vulnerable to Sleaze
      state().badelement1 = Element.STENCH;
      state().badeffect1 = BasementRequest.STENCH_FORM;

      // Spooky is vulnerable to Stench
      state().badelement2 = Element.SPOOKY;
      state().badeffect2 = BasementRequest.SPOOKY_FORM;

      // Hot is vulnerable to Sleaze and Stench
      state().badelement3 = Element.HOT;
      state().badeffect3 = BasementRequest.HOT_FORM;
    } else if (responseText.contains("<b>Singled Out</b>")) {
      state().element1 = Element.COLD;
      state().element2 = Element.SLEAZE;

      state().goodelement = state().element1;
      state().goodphial = BasementRequest.COLD_PHIAL;
      state().goodeffect = BasementRequest.COLD_FORM;

      // Sleaze is vulnerable to Cold
      state().badelement1 = Element.SLEAZE;
      state().badeffect1 = BasementRequest.SLEAZE_FORM;

      // Stench is vulnerable to Cold
      state().badelement2 = Element.STENCH;
      state().badeffect2 = BasementRequest.STENCH_FORM;

      // Hot is vulnerable to Sleaze
      state().badelement3 = Element.HOT;
      state().badeffect3 = BasementRequest.HOT_FORM;
    } else if (responseText.contains("<b>Still Better than Pistachio</b>")) {
      state().element1 = Element.STENCH;
      state().element2 = Element.HOT;

      state().goodelement = state().element1;
      state().goodphial = BasementRequest.STENCH_PHIAL;
      state().goodeffect = BasementRequest.STENCH_FORM;

      // Cold is vulnerable to Hot
      state().badelement1 = Element.COLD;
      state().badeffect1 = BasementRequest.COLD_FORM;

      // Spooky is vulnerable to Hot
      state().badelement2 = Element.SPOOKY;
      state().badeffect2 = BasementRequest.SPOOKY_FORM;

      // Hot is vulnerable to Stench
      state().badelement3 = Element.HOT;
      state().badeffect3 = BasementRequest.HOT_FORM;
    } else if (responseText.contains("<b>Unholy Writes</b>")) {
      state().element1 = Element.HOT;
      state().element2 = Element.SPOOKY;

      state().goodelement = state().element1;
      state().goodphial = BasementRequest.HOT_PHIAL;
      state().goodeffect = BasementRequest.HOT_FORM;

      // Cold is vulnerable to Spooky
      state().badelement1 = Element.COLD;
      state().badeffect1 = BasementRequest.COLD_FORM;

      // Spooky is vulnerable to Hot
      state().badelement2 = Element.SPOOKY;
      state().badeffect2 = BasementRequest.SPOOKY_FORM;

      // Sleaze is vulnerable to Spooky
      state().badelement3 = Element.SLEAZE;
      state().badeffect3 = BasementRequest.SLEAZE_FORM;
    } else if (responseText.contains("<b>The Unthawed</b>")) {
      state().element1 = Element.COLD;
      state().element2 = Element.SPOOKY;

      state().goodelement = state().element2;
      state().goodphial = BasementRequest.SPOOKY_PHIAL;
      state().goodeffect = BasementRequest.SPOOKY_FORM;

      // Cold is vulnerable to Spooky
      state().badelement1 = Element.COLD;
      state().badeffect1 = BasementRequest.COLD_FORM;

      // Stench is vulnerable to Cold
      state().badelement2 = Element.STENCH;
      state().badeffect2 = BasementRequest.STENCH_FORM;

      // Sleaze is vulnerable to Cold
      state().badelement3 = Element.SLEAZE;
      state().badeffect3 = BasementRequest.SLEAZE_FORM;
    } else {
      // Not a known elemental test
      return false;
    }

    state().actualStatNeeded = DoubleModifier.HP;
    state().primaryBoost = DoubleModifier.MUS_PCT;
    state().secondaryBoost = DoubleModifier.MUS;

    // Add the only beneficial elemental form for this test

    boolean hasGoodEffect = KoLConstants.activeEffects.contains(state().goodeffect);

    if (!hasGoodEffect) {
      state().desirableEffects.add(state().goodeffect);
    }

    BasementRequest.addDesiredEqualizer();

    // Add effects that resist the specific elements being tested
    // unless we have elemental immunity to that element.

    if (state().element1 != state().goodelement || !hasGoodEffect) {
      BasementRequest.addDesirableEffects(
          getPotentialChanges(ModifierDatabase.elementalResistance(state().element1)));
    }

    if (state().element2 != state().goodelement || !hasGoodEffect) {
      BasementRequest.addDesirableEffects(
          getPotentialChanges(ModifierDatabase.elementalResistance(state().element2)));
    }

    // Add some effects that resist all elements
    if (!KoLConstants.activeEffects.contains(EffectPool.get(EffectPool.ASTRAL_SHELL))) {
      state().desirableEffects.add(EffectPool.get(EffectPool.ASTRAL_SHELL));
    }

    if (!KoLConstants.activeEffects.contains(EffectPool.get(EffectPool.ELEMENTAL_SPHERE))) {
      state().desirableEffects.add(EffectPool.get(EffectPool.ELEMENTAL_SPHERE));
    }

    if (!KoLConstants.activeEffects.contains(BasementRequest.BLACK_PAINT)) {
      state().desirableEffects.add(BasementRequest.BLACK_PAINT);
    }

    if (BasementRequest.canHandleElementTest(autoSwitch, false)) {
      return true;
    }

    if (!autoSwitch) {
      return true;
    }

    BasementRequest.changeBasementOutfit("element");
    BasementRequest.canHandleElementTest(true, true);
    return true;
  }

  public static float getSafetyMargin() {
    return Preferences.getFloat("basementSafetyMargin");
  }

  private static void updateElementalResistanceParameters() {
    state().basementTestString = "Elemental Resist";

    // According to http://forums.hardcoreoxygenation.com/viewtopic.php?t=3973,
    // total elemental damage is roughly 4.48 * x^1.4.  Assume the worst-case.

    double damage1 = (Math.pow(state().basementLevel, 1.4) * 4.48 + 8.0) * getSafetyMargin();
    double damage2 = damage1;

    state().level1 = KoLCharacter.getElementalResistanceLevels(state().element1);
    state().resistance1 = KoLCharacter.elementalResistanceByLevel(state().level1);
    state().level2 = KoLCharacter.getElementalResistanceLevels(state().element2);
    state().resistance2 = KoLCharacter.elementalResistanceByLevel(state().level2);

    if (KoLConstants.activeEffects.contains(state().goodeffect)) {
      if (state().element1 == state().goodelement) {
        state().resistance1 = 100.0;
      } else {
        state().resistance2 = 100.0;
      }
    }

    state().vulnerability = 0;

    // If you have an elemental form which gives you vulnerability
    // to an element, you retain your elemental resistance (as
    // shown on the Character Sheet), but damage taken seems to be
    // quadrupled.
    if (KoLConstants.activeEffects.contains(state().badeffect1)
        || KoLConstants.activeEffects.contains(state().badeffect2)
        || KoLConstants.activeEffects.contains(state().badeffect3)) {
      if (state().element1 == state().badelement1
          || state().element1 == state().badelement2
          || state().element1 == state().badelement3) {
        state().vulnerability = 1;
        damage1 *= 4;
      } else {
        state().vulnerability = 2;
        damage2 *= 4;
      }
    }

    state().expected1 = Math.max(1.0, damage1 * (100.0 - state().resistance1) / 100.0);
    state().expected2 = Math.max(1.0, damage2 * (100.0 - state().resistance2) / 100.0);

    state().averageResistanceNeeded =
        Math.max(0.0, Math.ceil(100.0 * (1.0 - KoLCharacter.getMaximumHP() / (damage1 + damage2))));

    state().basementTestValue = state().expected1 + state().expected2;
    state().basementTestCurrent = KoLCharacter.getMaximumHP();
  }

  private static boolean canHandleElementTest(boolean autoSwitch, boolean switchedOutfits) {
    BasementRequest.updateElementalResistanceParameters();

    // If you can survive the current elemental test even without a phial,
    // then don't bother with any extra buffing.

    if (state().expected1 + state().expected2 < KoLCharacter.getCurrentHP()) {
      return true;
    }

    if (state().expected1 + state().expected2 < KoLCharacter.getMaximumHP()) {
      if (autoSwitch) {
        RecoveryManager.recoverHP((long) (state().expected1 + state().expected2));
      }

      return KoLmafia.permitsContinue();
    }

    // If you already have the right phial effect, check to see if
    // it's sufficient.

    if (KoLConstants.activeEffects.contains(state().goodeffect)) {
      return false;
    }

    // If you haven't switched outfits yet, it's possible that a simple
    // outfit switch will be sufficient to buff up.

    if (!switchedOutfits) {
      return false;
    }

    // If you can't survive the test, even after an outfit switch, then
    // automatically fail.

    if (state().expected1 >= state().expected2) {
      if (1.0 + state().expected2 >= KoLCharacter.getMaximumHP()) {
        state().basementErrorMessage =
            "You must have at least " + state().basementTestValue + "% elemental resistance.";
        return false;
      }
    } else if (1.0 + state().expected1 >= KoLCharacter.getMaximumHP()) {
      state().basementErrorMessage =
          "You must have at least " + state().basementTestValue + "% elemental resistance.";
      return false;
    }

    if (!autoSwitch) {
      state().basementErrorMessage =
          "You must have at least " + state().basementTestValue + "% elemental resistance.";
      return false;
    }

    // You can survive, but you need an elemental phial in order to
    // do so.  Go ahead and use one, which will automatically
    // uneffect any competing phials, first

    RequestThread.postRequest(UseItemRequest.getInstance(state().goodphial));

    double damage = Math.min(state().expected1, state().expected2);
    RecoveryManager.recoverHP((long) (1.0 + damage));

    return KoLmafia.permitsContinue();
  }

  private static AdventureResult getDesiredEqualizer() {
    if (KoLCharacter.getBaseMuscle() >= KoLCharacter.getBaseMysticality()
        && KoLCharacter.getBaseMuscle() >= KoLCharacter.getBaseMoxie()) {
      return BasementRequest.MUS_EQUAL;
    }

    if (KoLCharacter.getBaseMysticality() >= KoLCharacter.getBaseMuscle()
        && KoLCharacter.getBaseMysticality() >= KoLCharacter.getBaseMoxie()) {
      return BasementRequest.MYS_EQUAL;
    }

    return BasementRequest.MOX_EQUAL;
  }

  private static void addDesiredEqualizer() {
    AdventureResult equalizer = BasementRequest.getDesiredEqualizer();
    if (!KoLConstants.activeEffects.contains(equalizer)) {
      state().desirableEffects.add(equalizer);
    }
  }

  private static double updateMuscleParameters() {
    // According to http://forums.hardcoreoxygenation.com/viewtopic.php?t=3973,
    // stat requirement is x^1.4 + 2.  Assume the worst-case.

    double statRequirement = (Math.pow(state().basementLevel, 1.4) + 2.0) * getSafetyMargin();

    state().basementTestString = "Buffed Muscle";
    state().basementTestCurrent = KoLCharacter.getAdjustedMuscle();
    state().basementTestValue = (long) statRequirement;

    state().actualStatNeeded = DoubleModifier.MUS;
    state().primaryBoost = DoubleModifier.MUS_PCT;
    state().secondaryBoost = DoubleModifier.MUS;

    return statRequirement;
  }

  private static double updateMysticalityParameters() {
    // According to http://forums.hardcoreoxygenation.com/viewtopic.php?t=3973,
    // stat requirement is x^1.4 + 2.  Assume the worst-case.

    double statRequirement = (Math.pow(state().basementLevel, 1.4) + 2.0) * getSafetyMargin();

    state().basementTestString = "Buffed Mysticality";
    state().basementTestCurrent = KoLCharacter.getAdjustedMysticality();
    state().basementTestValue = (long) statRequirement;

    state().actualStatNeeded = DoubleModifier.MYS;
    state().primaryBoost = DoubleModifier.MYS_PCT;
    state().secondaryBoost = DoubleModifier.MYS;

    return statRequirement;
  }

  private static double updateMoxieParameters() {
    // According to http://forums.hardcoreoxygenation.com/viewtopic.php?t=3973,
    // stat requirement is x^1.4 + 2.  Assume the worst-case.

    double statRequirement = (Math.pow(state().basementLevel, 1.4) + 2.0) * getSafetyMargin();

    state().basementTestString = "Buffed Moxie";
    state().basementTestCurrent = KoLCharacter.getAdjustedMoxie();
    state().basementTestValue = (long) statRequirement;

    state().actualStatNeeded = DoubleModifier.MOX;
    state().primaryBoost = DoubleModifier.MOX_PCT;
    state().secondaryBoost = DoubleModifier.MOX;

    return statRequirement;
  }

  private static boolean checkForStatTest(final boolean autoSwitch, final String responseText) {
    if (responseText.contains("Lift 'em")
        || responseText.contains("Push it Real Good")
        || responseText.contains("Ring that Bell")) {
      double statRequirement = BasementRequest.updateMuscleParameters();
      state().basementTest = TestType.MUSCLE;
      BasementRequest.addDesiredEqualizer();

      if (KoLCharacter.getAdjustedMuscle() < statRequirement) {
        if (autoSwitch) {
          BasementRequest.changeBasementOutfit("muscle");
          if (KoLCharacter.getAdjustedMuscle() < statRequirement) {
            KoLmafiaCLI.DEFAULT_SHELL.executeCommand("maximize", "mus " + statRequirement + " min");
          }
        }

        if (KoLCharacter.getAdjustedMuscle() < statRequirement) {
          state().basementErrorMessage =
              "You must have at least " + state().basementTestValue + " muscle.";
        }
      }

      return true;
    }

    if (responseText.contains("Gathering:  The Magic")
        || responseText.contains("Mop the Floor")
        || responseText.contains("'doo")) {
      double statRequirement = BasementRequest.updateMysticalityParameters();
      state().basementTest = TestType.MYSTICALITY;
      BasementRequest.addDesiredEqualizer();

      if (KoLCharacter.getAdjustedMysticality() < statRequirement) {
        if (autoSwitch) {
          BasementRequest.changeBasementOutfit("mysticality");
          if (KoLCharacter.getAdjustedMysticality() < statRequirement) {
            KoLmafiaCLI.DEFAULT_SHELL.executeCommand("maximize", "mys " + statRequirement + " min");
          }
        }

        if (KoLCharacter.getAdjustedMysticality() < statRequirement) {
          state().basementErrorMessage =
              "You must have at least " + state().basementTestValue + " mysticality.";
        }
      }

      return true;
    }

    if (responseText.contains("Don't Wake the Baby")
        || responseText.contains("Grab a cue")
        || responseText.contains("Smooth Moves")) {
      double statRequirement = BasementRequest.updateMoxieParameters();
      state().basementTest = TestType.MOXIE;
      BasementRequest.addDesiredEqualizer();

      if (KoLCharacter.getAdjustedMoxie() < statRequirement) {
        if (autoSwitch) {
          BasementRequest.changeBasementOutfit("moxie");
          if (KoLCharacter.getAdjustedMoxie() < statRequirement) {
            KoLmafiaCLI.DEFAULT_SHELL.executeCommand("maximize", "mox " + statRequirement + " min");
          }
        }

        if (KoLCharacter.getAdjustedMoxie() < statRequirement) {
          state().basementErrorMessage =
              "You must have at least " + state().basementTestValue + " moxie.";
        }
      }

      return true;
    }

    return false;
  }

  private static double updateMPDrainParameters() {
    // According to
    // http://forums.hardcoreoxygenation.com/viewtopic.php?t=3973,
    // drain requirement is 1.67 * x^1.4 Assume worst-case.

    double drainRequirement = Math.pow(state().basementLevel, 1.4) * 1.67 * getSafetyMargin();

    state().basementTestString = "Maximum MP";
    state().basementTestCurrent = KoLCharacter.getMaximumMP();
    state().basementTestValue = (long) drainRequirement;

    state().actualStatNeeded = DoubleModifier.MP;
    if (StatBooster.moxieControlsMP()) {
      state().primaryBoost = DoubleModifier.MOX_PCT;
      state().secondaryBoost = DoubleModifier.MOX;
    } else {
      state().primaryBoost = DoubleModifier.MYS_PCT;
      state().secondaryBoost = DoubleModifier.MYS;
    }

    return drainRequirement;
  }

  private static double updateHPDrainParameters() {
    // According to starwed at
    // http://forums.kingdomofloathing.com/viewtopic.php?t=83342&start=201
    // drain requirement is 10.0 * x^1.4. Assume worst-case.

    double drainRequirement = Math.pow(state().basementLevel, 1.4) * 10.0 * getSafetyMargin();

    state().basementTestString = "Maximum HP";
    state().basementTestCurrent = KoLCharacter.getMaximumHP();

    state().actualStatNeeded = DoubleModifier.HP;
    state().primaryBoost = DoubleModifier.MUS_PCT;
    state().secondaryBoost = DoubleModifier.MUS;

    double damageAbsorb =
        1.0 - (Math.sqrt(Math.min(1000, KoLCharacter.getDamageAbsorption()) / 10.0) - 1.0) / 10.0;
    double healthRequirement = drainRequirement * damageAbsorb;

    state().basementTestValue = (long) healthRequirement;
    state().gauntletString =
        (long) drainRequirement
            + " * "
            + KoLConstants.FLOAT_FORMAT.format(damageAbsorb)
            + " ("
            + KoLCharacter.getDamageAbsorption()
            + " DA) = "
            + KoLConstants.COMMA_FORMAT.format(healthRequirement);

    return drainRequirement;
  }

  private static boolean checkForDrainTest(final boolean autoSwitch, final String responseText) {
    if (responseText.contains("Grab the Handles")) {
      double drainRequirement = BasementRequest.updateMPDrainParameters();
      state().basementTest = TestType.MPDRAIN;
      BasementRequest.addDesiredEqualizer();

      if (KoLCharacter.getMaximumMP() < drainRequirement) {
        if (autoSwitch) {
          BasementRequest.changeBasementOutfit("mpdrain");
          if (KoLCharacter.getMaximumMP() < drainRequirement) {
            KoLmafiaCLI.DEFAULT_SHELL.executeCommand("maximize", "MP " + drainRequirement + " min");
          }
        }

        if (KoLCharacter.getMaximumMP() < drainRequirement) {
          state().basementErrorMessage = "Insufficient mana to continue.";
          return true;
        }
      }

      if (autoSwitch) {
        RecoveryManager.recoverMP((long) drainRequirement);
      }

      return true;
    }

    if (responseText.contains("Run the Gauntlet Gauntlet")) {
      double drainRequirement = BasementRequest.updateHPDrainParameters();
      state().basementTest = TestType.HPDRAIN;
      BasementRequest.addDesiredEqualizer();

      // Add some effects that improve Damage Absorption
      if (!KoLConstants.activeEffects.contains(EffectPool.get(EffectPool.ASTRAL_SHELL))) {
        state().desirableEffects.add(EffectPool.get(EffectPool.ASTRAL_SHELL));
      }

      if (!KoLConstants.activeEffects.contains(EffectPool.get(EffectPool.GHOSTLY_SHELL))) {
        state().desirableEffects.add(EffectPool.get(EffectPool.GHOSTLY_SHELL));
      }

      double damageAbsorb =
          1.0 - (Math.sqrt(Math.min(1000, KoLCharacter.getDamageAbsorption()) / 10.0) - 1.0) / 10.0;
      double healthRequirement = drainRequirement * damageAbsorb;

      if (KoLCharacter.getMaximumHP() < healthRequirement) {
        if (autoSwitch) {
          BasementRequest.changeBasementOutfit("gauntlet");

          damageAbsorb =
              1.0
                  - (Math.sqrt(Math.min(1000, KoLCharacter.getDamageAbsorption()) / 10.0) - 1.0)
                      / 10.0;
          healthRequirement = drainRequirement * damageAbsorb;
          state().basementTestValue = (long) healthRequirement;
        }

        if (KoLCharacter.getMaximumHP() < healthRequirement) {
          state().basementErrorMessage = "Insufficient health to continue.";
          return true;
        }
      }

      if (autoSwitch) {
        RecoveryManager.recoverHP((long) healthRequirement);
      }

      return true;
    }

    return false;
  }

  private static boolean checkForReward(final String responseText) {
    if (responseText.contains("De Los Dioses")) {
      state().basementTestString = "Encounter: De Los Dioses";
      return true;
    }

    if (responseText.contains("The Dusk Zone")) {
      state().basementTestString = "Encounter: The Dusk Zone";
      return true;
    }

    if (responseText.contains("Giggity Bobbity Boo!")) {
      state().basementTestString = "Encounter: Giggity Bobbity Boo!";
      return true;
    }

    if (responseText.contains("No Good Deed")) {
      state().basementTestString = "Encounter: No Good Deed";
      return true;
    }

    if (responseText.contains(">Fernswarthy's Basement, Level 500</b>")) {
      state().basementTestString = "Encounter: Fernswarthy's Basement, Level 500";
      return true;
    }

    if (responseText.contains("Got Silk?")) {
      state().basementTestString = "Encounter: Got Silk?/Leather is Betther";
      return true;
    }

    if (responseText.contains("Save the Dolls")) {
      state().basementTestString = "Encounter: Save the Dolls/Save the Cardboard";
      return true;
    }

    if (responseText.contains("Take the Red Pill")) {
      state().basementTestString = "Encounter: Take the Red Pill/Take the Blue Pill";
      return true;
    }

    return false;
  }

  private static String monsterLevelString() {
    double level =
        2.0 * Math.pow(state().basementLevel, 1.4) + KoLCharacter.getMonsterLevelAdjustment();
    return "Monster: Attack/Defense = " + (long) level;
  }

  private static boolean checkForMonster(final String responseText) {
    if (responseText.contains("Don't Fear the Ear")) {
      // Beast with X Ears
      state().basementMonster = "Beast with X Ears";
      state().basementTestString = BasementRequest.monsterLevelString();
      return true;
    }

    if (responseText.contains("Commence to Pokin")) {
      // Beast with X Eyes
      state().basementMonster = "Beast with X Eyes";
      state().basementTestString = BasementRequest.monsterLevelString();
      return true;
    }

    if (responseText.contains("Stone Golem")) {
      // X Stone Golem
      state().basementMonster = "X Stone Golem";
      state().basementTestString = BasementRequest.monsterLevelString();
      return true;
    }

    if (responseText.contains("Hydra")) {
      // X-headed Hydra
      state().basementMonster = "X-headed Hydra";
      state().basementTestString = BasementRequest.monsterLevelString();
      return true;
    }

    if (responseText.contains("Toast that Ghost")) {
      // Ghost of Fernswarthy's Grandfather
      state().basementMonster = "Ghost of Fernswarthy's Grandfather";
      state().basementTestString =
          BasementRequest.monsterLevelString() + "<br>Physically resistant";
      return true;
    }

    if (responseText.contains("Bottles of Beer on a Golem")) {
      // X Bottles of Beer on a Golem
      state().basementMonster = "X Bottles of Beer on a Golem";
      state().basementTestString = BasementRequest.monsterLevelString() + "<br>Blocks most spells";
      return true;
    }

    if (responseText.contains("Collapse That Waveform")) {
      // X-dimensional horror
      state().basementMonster = "X-dimensional horror";
      state().basementTestString =
          BasementRequest.monsterLevelString() + "<br>Blocks physical attacks";
      return true;
    }

    return false;
  }

  private static void newBasementLevel(final String responseText) {
    state().basementErrorMessage = null;
    state().basementTestString = "None";
    state().basementTestValue = 0;

    state().element1 = Element.NONE;
    state().element2 = Element.NONE;
    state().vulnerability = 0;

    state().goodelement = Element.NONE;
    state().goodphial = null;
    state().goodeffect = null;

    state().badeffect1 = null;
    state().badeffect2 = null;
    state().badeffect3 = null;
    state().badelement1 = Element.NONE;
    state().badelement2 = Element.NONE;
    state().badelement3 = Element.NONE;

    Matcher levelMatcher = BasementRequest.BASEMENT_PATTERN.matcher(responseText);
    if (!levelMatcher.find()) {
      return;
    }

    state().basementLevel = StringUtilities.parseInt(levelMatcher.group(1));
    KoLAdventure.setLastLocationName(BasementRequest.getBasementLevelName());
  }

  public static final void checkBasement() {
    BasementRequest.checkBasement(true, state().lastResponseText);
  }

  public static final void checkBasement(final String responseText) {
    BasementRequest.checkBasement(false, responseText);
  }

  public static final void checkBasement(final boolean autoSwitch, final String responseText) {
    state().lastResponseText = responseText;

    state().desirableEffects.clear();
    BasementRequest.newBasementLevel(responseText);

    if (BasementRequest.checkForReward(responseText)) {
      state().basementTest = TestType.REWARD;
      return;
    }

    if (BasementRequest.checkForElementalTest(autoSwitch, responseText)) {
      state().basementTest = TestType.ELEMENT;
      return;
    }

    if (BasementRequest.checkForStatTest(autoSwitch, responseText)) {
      return;
    }

    if (BasementRequest.checkForDrainTest(autoSwitch, responseText)) {
      return;
    }

    if (!BasementRequest.checkForMonster(responseText)) {
      return;
    }

    state().basementTest = TestType.MONSTER;

    state().basementTestCurrent = 0;
    state().basementTestValue = 0;

    state().actualStatNeeded = DoubleModifier.HP;
    state().primaryBoost = DoubleModifier.MUS_PCT;
    state().secondaryBoost = DoubleModifier.MUS;

    BasementRequest.addDesiredEqualizer();

    if (autoSwitch) {
      BasementRequest.changeBasementOutfit("damage");
    }
  }

  private static void getStatBoosters(
      final List<AdventureResult> sourceList, final List<StatBooster> targetList) {
    // Cache skills to avoid lots of string lookups
    StatBooster.checkSkills();

    for (AdventureResult effect : sourceList) {
      if (!BasementRequest.wantEffect(effect)) {
        continue;
      }

      StatBooster addition = new StatBooster(effect.getName());

      if (!targetList.contains(addition)) {
        targetList.add(addition);
      }
    }
  }

  private static void addDesirableEffects(final List<AdventureResult> sourceList) {
    for (AdventureResult effect : sourceList) {
      if (BasementRequest.wantEffect(effect) && !state().desirableEffects.contains(effect)) {
        state().desirableEffects.add(effect);
      }
    }
  }

  private static boolean wantEffect(final AdventureResult effect) {
    String action = MoodManager.getDefaultAction("lose_effect", effect.getName());
    if (action.equals("")) {
      return false;
    }

    if (action.startsWith("cast")) {
      return KoLCharacter.hasSkill(UneffectRequest.effectToSkill(effect.getName()));
    }

    return true;
  }

  public static final List<StatBooster> getStatBoosters() {
    List<StatBooster> targetList = new ArrayList<>();

    BasementRequest.getStatBoosters(state().desirableEffects, targetList);

    BasementRequest.getStatBoosters(getPotentialChanges(state().primaryBoost), targetList);
    BasementRequest.getStatBoosters(getPotentialChanges(state().secondaryBoost), targetList);

    if (state().actualStatNeeded == DoubleModifier.HP) {
      BasementRequest.getStatBoosters(getPotentialChanges(DoubleModifier.HP_PCT), targetList);
      BasementRequest.getStatBoosters(getPotentialChanges(DoubleModifier.HP), targetList);
    } else if (state().actualStatNeeded == DoubleModifier.MP) {
      BasementRequest.getStatBoosters(getPotentialChanges(DoubleModifier.MP_PCT), targetList);
      BasementRequest.getStatBoosters(getPotentialChanges(DoubleModifier.MP), targetList);
    }

    Collections.sort(targetList);
    return targetList;
  }

  public static long getBasementTestCurrent() {
    return Double.valueOf(state().basementTestCurrent).longValue();
  }

  public static long getBasementTestValue() {
    return Double.valueOf(state().basementTestValue).longValue();
  }

  public static DoubleModifier getActualStatNeeded() {
    return state().actualStatNeeded;
  }

  public static DoubleModifier getPrimaryBoost() {
    return state().primaryBoost;
  }

  public static DoubleModifier getSecondaryBoost() {
    return state().secondaryBoost;
  }

  private static List<AdventureResult> getPotentialChanges(final DoubleModifier modifier) {
    ArrayList<AdventureResult> available = new ArrayList<>();

    for (Entry<IntOrString, String> entry :
        ModifierDatabase.getAllModifiersOfType(ModifierType.EFFECT)) {
      IntOrString key = entry.getKey();
      if (!key.isString()) continue;
      String effectName = key.getStringValue();
      int effectId = EffectDatabase.getEffectId(effectName);

      if (effectId == -1) {
        continue;
      }

      Modifiers currentTest = ModifierDatabase.getEffectModifiers(effectId);
      double value = currentTest.getDouble(modifier);

      if (value == 0.0) {
        continue;
      }

      AdventureResult currentEffect = EffectPool.get(effectId);
      boolean hasEffect = KoLConstants.activeEffects.contains(currentEffect);

      if (value > 0.0 && !hasEffect) {
        available.add(currentEffect);
      } else if (value < 0.0 && hasEffect) {
        available.add(currentEffect);
      }
    }

    return available;
  }
}
