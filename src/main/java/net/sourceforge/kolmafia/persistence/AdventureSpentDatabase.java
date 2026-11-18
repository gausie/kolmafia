package net.sourceforge.kolmafia.persistence;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.sourceforge.kolmafia.KoLAdventure;
import net.sourceforge.kolmafia.KoLCharacter;
import net.sourceforge.kolmafia.KoLConstants;
import net.sourceforge.kolmafia.KoLmafia;
import net.sourceforge.kolmafia.RequestLogger;
import net.sourceforge.kolmafia.request.FightRequest;

/*
 * Instead of packing and unpacking a giant map into user preference files,
 * this is a way of persisting a variable across sessions.
 * Uses the Java Serializable interface.
 */

public class AdventureSpentDatabase implements Serializable {
  @Serial private static final long serialVersionUID = -180241952508113933L;

  public static class State {
    private Map<String, Integer> TURNS = new TreeMap<>();
    // Including free-fights, free-runs, delay burning turns, across all zones
    private Integer totalTrackedTurns = 0;
    private int lastTurnUpdated = -1;
    private boolean noncombatEncountered = false;
  }

  private static State state() {
    return KoLmafia.characterState().adventureSpentDatabase;
  }

  // for testing only, otherwise leave at true;
  public static boolean allowSerializationWrite = true;

  // debugging tool
  public static void showTurns() {
    Set<String> keys = state().TURNS.keySet();

    for (String key : keys) {
      int turns = state().TURNS.get(key);
      RequestLogger.printLine(key + ": " + turns);
    }
  }

  public static void resetTurns() {
    resetTurns(true);
  }

  public static void resetTurns(boolean serializeAfterwards) {
    state().TURNS = new TreeMap<>();
    state().totalTrackedTurns = 0;

    List<KoLAdventure> list = AdventureDatabase.getAsLockableListModel();

    for (KoLAdventure adv : list) {
      state().TURNS.put(adv.getAdventureName(), 0);
    }

    if (serializeAfterwards) {
      AdventureSpentDatabase.serialize();
    }
  }

  private static boolean checkZones() {
    // See if any zones aren't in the Map.  Add them if so.

    List<KoLAdventure> list = AdventureDatabase.getAsLockableListModel();
    Set<String> keys = state().TURNS.keySet();

    boolean keyAdded = false;

    for (KoLAdventure adv : list) {
      if (!keys.contains(adv.getAdventureName())) {
        state().TURNS.put(adv.getAdventureName(), 0);
        keyAdded = true;
      }
    }

    return keyAdded;
  }

  public static void addTurn(KoLAdventure adv) {
    if (FightRequest.edFightInProgress()) {
      return;
    }
    String name = adv.getAdventureName();
    AdventureSpentDatabase.addTurn(name);
  }

  public static void addTurn(final String loc) {
    if (FightRequest.edFightInProgress()) {
      return;
    }
    if (loc == null) {
      return;
    }
    int turns = state().TURNS.getOrDefault(loc, 0);
    state().TURNS.put(loc, turns + 1);
    state().totalTrackedTurns = state().totalTrackedTurns + 1;
  }

  public static void setTurns(KoLAdventure adv, final int turns) {
    // This function should rarely be needed
    String name = adv.getAdventureName();
    AdventureSpentDatabase.setTurns(name, turns);
  }

  public static void setTurns(final String loc, final int turns) {
    // This function should rarely be needed
    if (loc == null) {
      return;
    }
    if (!state().TURNS.containsKey(loc)) {
      RequestLogger.printLine(loc + " is not a recognized location.");
      return;
    }
    int prevTurns = state().TURNS.getOrDefault(loc, 0);
    state().TURNS.put(loc, turns);
    state().totalTrackedTurns = state().totalTrackedTurns + (turns - prevTurns);
  }

  public static int getTurns(KoLAdventure adv) {
    return AdventureSpentDatabase.getTurns(adv.getAdventureName(), false);
  }

  public static int getTurns(KoLAdventure adv, final boolean suppressPrint) {
    return AdventureSpentDatabase.getTurns(adv.getAdventureName(), suppressPrint);
  }

  public static int getTurns(final String loc, final boolean suppressPrint) {
    if (!state().TURNS.containsKey(loc)) {
      if (!suppressPrint) {
        RequestLogger.printLine(loc + " is not a recognized location.");
      }
      return -1;
    }
    return state().TURNS.get(loc);
  }

  public static int getTurns(final String loc) {
    return getTurns(loc, false);
  }

  public static int getTotalTrackedTurns() {
    return state().totalTrackedTurns;
  }

  public static void serialize() {
    if (!allowSerializationWrite) return;
    File file =
        new File(KoLConstants.DATA_LOCATION, KoLCharacter.baseUserName() + "_" + "turns.ser");

    try {
      try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(file))) {
        out.writeObject(state().TURNS);
      }
    } catch (IOException e) {
      e.printStackTrace();
    }
  }

  /*
   * Attempts to load saved adventure spent settings from <username>_turns.ser
   */
  public static void deserialize() {
    File file =
        new File(KoLConstants.DATA_LOCATION, KoLCharacter.baseUserName() + "_" + "turns.ser");

    if (!file.exists()) {
      AdventureSpentDatabase.resetTurns(false);
      return;
    }
    try {
      try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(file))) {
        state().TURNS = (TreeMap<String, Integer>) in.readObject();
      }

      // after successfully loading, check if there were new zones added that aren't yet in the
      // TreeMap.
      AdventureSpentDatabase.checkZones();

      // set totalTrackedTurns to the combined total of all zones
      state().totalTrackedTurns = state().TURNS.values().stream().reduce(0, Integer::sum);
    } catch (FileNotFoundException e) {
      AdventureSpentDatabase.resetTurns(false);
    } catch (ClassNotFoundException | ClassCastException e) {
      // Found the file, but the contents did not contain a properly-serialized treemap or
      // old version of the combat queue handling.
      // Wipe the bogus file.
      file.delete();
      AdventureSpentDatabase.resetTurns();
    } catch (IOException e) {
      e.printStackTrace();
    }
  }

  public static int getLastTurnUpdated() {
    return state().lastTurnUpdated;
  }

  public static void setLastTurnUpdated(final int turnUpdated) {
    state().lastTurnUpdated = turnUpdated;
  }

  public static boolean getNoncombatEncountered() {
    return state().noncombatEncountered;
  }

  public static void setNoncombatEncountered(final boolean encountered) {
    if (encountered && FightRequest.edFightInProgress()) {
      return;
    }
    state().noncombatEncountered = encountered;
  }
}
