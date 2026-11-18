package net.sourceforge.kolmafia.session;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.sourceforge.kolmafia.KoLCharacter;
import net.sourceforge.kolmafia.KoLConstants.MafiaState;
import net.sourceforge.kolmafia.KoLmafia;
import net.sourceforge.kolmafia.RequestThread;
import net.sourceforge.kolmafia.objectpool.ItemPool;
import net.sourceforge.kolmafia.objectpool.SkillPool;
import net.sourceforge.kolmafia.preferences.Preferences;
import net.sourceforge.kolmafia.request.LeafletRequest;
import net.sourceforge.kolmafia.textui.command.CouncilCommand;

public class LeafletManager {
  private final LeafletRequest request = new LeafletRequest();

  private LeafletManager() {}

  private static final Pattern FOREST_PATTERN =
      Pattern.compile("Gaps in the dense, forbidding foliage lead (.*?),");

  // This script assumes that the leaflet can be in any state; the player
  // can open the leaflet, move around, and manipulate objects in any way
  // desired, and then invoke this script, which will detect what has been
  // done and carry on from there to complete everything still possible.
  //
  // Needless to say, the player could have done things that prohibit
  // earlier actions: lighting the fireplace precludes recovering the
  // parchment, and entering the forest maze precludes doing anything
  // from the first half of the map, for example.

  // There are ten locations within the Strange Leaflet:

  //                 Cave
  //                   ^
  //                   | N/S
  //          E/W      v
  // Clearing <-> Forest Path
  //                   ^
  //                   | N/S
  //                   v      E/W
  //               Open Field <-> Inside House
  //                   ^
  //                   | N/S
  //                   v
  //               South Bank           Table top
  //                   |                     ^
  //                   | S + S               | U/D
  //                   v                     v
  //               Forest Maze         Middle of tree
  //                   |                     ^
  //         N/S/E/W   |                     | U/D
  //                   |                     v
  //                   +-------------> Bottom of tree

  private static final int HOUSE = 0;
  private static final int FIELD = 1;
  private static final int PATH = 2;
  private static final int CLEARING = 3;
  private static final int CAVE = 4;
  private static final int BANK = 5;
  private static final int FOREST = 6;
  private static final int BOTTOM = 7;
  private static final int TREE = 8;
  private static final int TABLE = 9;

  // Strings that unambiguously identify current location

  private static final String[][] LOCATIONS = {
    {
      ">In the House</b>", "in the house",
    },
    {
      ">West of House</b>", "west of the house",
    },
    {
      ">North of the Field</b>", "north of the field",
    },
    {
      ">Forest Clearing</b>", "in the forest clearing",
    },
    {
      ">Cave</b>", "in the cave",
    },
    {
      ">South Bank</b>", "on the south bank",
    },
    {
      ">Forest</b>", "in the forest",
    },
    {
      ">On the other side of the forest maze...</b>", "past maze",
    },
    {
      ">Halfway Up The Tree</b>", "halfway up the tree",
    },
    {
      ">Tabletop</b>", "on the tabletop",
    }
  };

  // Current location

  private int location;

  // Items we can pick up: true if in inventory, false otherwise

  private boolean leaflet;
  private boolean sword;
  private boolean stick;
  private boolean boots;
  private boolean parchment;
  private boolean egg;
  private boolean ruby;
  private boolean scroll;
  private boolean ring;
  private boolean trophy;

  // Things we can manipulate

  private boolean wornboots; // true if we are wearing the boots

  private boolean door; // true if door is open
  private boolean hedge; // true if hedge is done
  private boolean torch; // true if torch is lit
  private boolean serpent; // true if serpent is done
  private boolean chest; // true if chest is done
  private boolean fireplace; // true if fireplace is lit
  private String magic; // non-null if magic invoked
  private String exit; // non-null if in maze
  private boolean roadrunner; // true if roadrunner is done
  private boolean petunias; // true if petunias are done
  private boolean giant; // true if giant is done

  public static final String locationName() {
    var manager = new LeafletManager();
    String response = manager.executeCommand("inv");
    return manager.locationName(response);
  }

  public static final String leafletWithMagic() {
    return LeafletManager.robStrangeLeaflet(true);
  }

  public static final String leafletNoMagic() {
    return LeafletManager.robStrangeLeaflet(false);
  }

  public static final String robStrangeLeaflet(final boolean invokeMagic) {
    return new LeafletManager().rob(invokeMagic);
  }

  private String rob(final boolean invokeMagic) {
    // Make sure the player has the Strange Leaflet.
    if (!InventoryManager.hasItem(ItemPool.STRANGE_LEAFLET)) {
      if (KoLCharacter.getLevel() >= 9) {
        RequestThread.postRequest(CouncilCommand.COUNCIL_VISIT);
      } else {
        KoLmafia.updateDisplay(MafiaState.ERROR, "You are too low level for that quest.");
        return CouncilCommand.COUNCIL_VISIT.responseText;
      }
    }

    try {
      // Deduce location and status of items and actions
      this.initialize();

      // Solve the puzzles.
      this.solveLeaflet(invokeMagic);
    } catch (LeafletException e) {
      KoLmafia.updateDisplay(MafiaState.ERROR, e.getMessage());
    }

    return this.request.responseText;
  }

  private void initialize() throws LeafletException {
    // We know nothing about the state of the objects.

    this.door = false;
    this.hedge = false;
    this.torch = false;
    this.serpent = false;
    this.chest = false;
    this.fireplace = false;
    this.magic = null;
    this.exit = null;
    this.roadrunner = false;
    this.petunias = false;
    this.giant = false;

    // Find out where we are in the leaflet by using the "inv"
    // command -- this will return your current virtual inventory
    // and also shows your current location in the page title

    KoLmafia.updateDisplay("Determining current leaflet progress...");
    String response = this.executeCommand("inv");

    this.leaflet = response.contains("A junk mail leaflet");
    this.sword =
        response.contains("An ornate sword") && !response.contains("hangs above the mantel");
    this.torch = response.contains("A burning torch");
    this.stick =
        this.torch
            || response.contains("A hefty stick") && !response.contains("lies on the ground");
    this.boots = response.contains("A pair of large rubber wading boots");
    this.wornboots = this.boots && response.contains("boots (equipped)");
    this.parchment = response.contains("A piece of parchment");
    this.egg = response.contains("A jewel-encrusted egg");
    this.ruby = response.contains("A fiery ruby");
    this.scroll = response.contains("A rolled-up scroll");
    this.ring = response.contains("A giant's pinky ring");
    this.trophy = response.contains("A shiny bowling trophy");
  }

  private void solveLeaflet(final boolean invokeMagic) throws LeafletException {
    // For completeness, get the leaflet
    this.getLeaflet();

    // Open the chest to get the house
    this.openChest();

    // Get the grue egg from the hole
    this.robHole();

    // Invoke the magic word, if the player wants to;
    // otherwise, retrieve the trophy in all cases.

    if (!this.invokeMagic(invokeMagic)) {
      KoLmafia.updateDisplay("Serpent-slaying quest complete.");
      return;
    }

    // Get the ring
    this.getRing();

    String extra =
        this.trophy ? " (trophy available)" : this.magic != null ? " (magic invoked)" : "";
    KoLmafia.updateDisplay("Strange leaflet completed" + extra + ".");

    Preferences.setBoolean("leafletCompleted", true);

    if (this.magic != null) {
      KoLCharacter.updateStatus();
    }
  }

  private String executeCommand(final String command) {
    this.request.setCommand(command);
    RequestThread.postRequest(this.request);

    // Figure out where we are
    this.parseLocation(this.request.responseText);

    // Let the caller look at the results, if desired
    return this.request.responseText;
  }

  private int getLocation(final String response) {
    for (int location = 0; location < LeafletManager.LOCATIONS.length; ++location) {
      String[] names = LeafletManager.LOCATIONS[location];
      if (response.contains(names[0])) {
        return location;
      }
    }

    return -1;
  }

  private String locationName(final String response) {
    return this.locationName(this.getLocation(response));
  }

  private String locationName(final int location) {
    if (location < 0 || location >= LeafletManager.LOCATIONS.length) {
      return "Unknown";
    }

    return LeafletManager.LOCATIONS[location][1];
  }

  private void parseLocation(final String response) {
    // Find out where we are in the leaflet
    this.location = this.getLocation(response);

    // Assume no maze exit
    this.exit = null;

    switch (this.location) {
      case HOUSE:
        this.fireplace = response.contains("fireplace is lit");
        // You cannot close the door. "close door" =>
        // "You feel a sudden streak of malevolence and
        // decide to leave the door wide open. Serves
        // 'em right for not locking it."
        this.door = true;
        break;

      case FIELD:
        this.door = !response.contains("front door is closed");
        break;

      case PATH:
        this.hedge = !response.contains("thick hedge");
        break;

      case CLEARING:
        this.hedge = true;
        break;

      case CAVE:
        this.hedge = true;
        this.chest = response.contains("empty treasure chest");
        this.serpent = !response.contains("dangerous-looking serpent");
        break;

      case BANK:
        this.fireplace = true;
        break;

      case FOREST:
        Matcher matcher = LeafletManager.FOREST_PATTERN.matcher(response);
        if (matcher.find()) {
          this.exit = matcher.group(1);
        }
        break;

      case BOTTOM:
        break;

      case TREE:
        this.roadrunner = !response.contains("large ruby in its beak");
        this.petunias = !response.contains("scroll entangled in the flowers");
        break;

      case TABLE:
        this.giant = !response.contains("The Giant himself");
        break;

      default:
        throw new LeafletException("Server-side change detected. Script aborted.");
    }
  }

  private void parseMantelpiece(final String response) {
    if (response.contains("brass bowling trophy")) {
      // "A brass bowling trophy sits on the mantelpiece."
      this.magic = null;
    } else if (response.contains("carved driftwood bird")) {
      // "A carved driftwood bird sits on the mantelpiece."
      this.magic = "plover";
    } else if (response.contains("white house")) {
      // "A ceramic model of a small white house sits on the mantelpiece."
      this.magic = "xyzzy";
    } else if (response.contains("brick building")) {
      // "A ceramic model of a brick building sits on the mantelpiece."
      this.magic = "plugh";
    } else if (response.contains("model ship")) {
      // "A model ship inside a bottle sits on the mantelpiece."
      this.magic = "yoho";
    }
  }

  private void parseMagic(final String response) {
    // Bail if we didn't invoke a magic word.
    if (this.magic == null) {
      return;
    }

    // Check for failures
    if (response.contains("That only works once.")
        ||
        // The player already invoked the correct word
        response.contains("send the plover over")
        ||
        // "Red rover, red rover, send the plover over"
        response.contains("nothing happens")) {
      // "You chant the magic word, and nothing happens. You
      // hear thunder rumbling in the distance..."
      this.magic = null;
    }
  }

  private void getLeaflet() {
    // Can't go back
    if (this.location > LeafletManager.BANK) {
      return;
    }

    if (this.leaflet) {
      return;
    }

    KoLmafia.updateDisplay("Retrieving mail...");

    this.goTo(LeafletManager.FIELD);

    // We can't tell if the mailbox is already open. But, there's
    // no harm in opening it twice.
    this.executeCommand("open mailbox");
    this.executeCommand("take leaflet");
    this.leaflet = true;
  }

  private void openChest() {
    // Can't go back
    if (this.location > LeafletManager.BANK) {
      return;
    }

    if (this.chest) {
      return;
    }

    KoLmafia.updateDisplay("Looking for treasure...");

    this.goTo(LeafletManager.CAVE);
    this.killSerpent();

    if (!this.chest) {
      this.executeCommand("open chest");
    }
  }

  private void robHole() {
    // Can't go back
    if (this.location > LeafletManager.BANK) {
      return;
    }

    KoLmafia.updateDisplay("Hunting eggs...");

    // We can't tell if we've already done this. But, there's no
    // harm in doing it twice.
    this.goTo(LeafletManager.CAVE);
    this.executeCommand("look behind chest");
    this.executeCommand("look in hole");
  }

  // Returns true if should proceed, false if should stop now
  private boolean invokeMagic(boolean invokeMagic) {
    // Can't go back
    if (this.location > LeafletManager.BANK) {
      return true;
    }

    if (this.trophy) {
      return true;
    }

    KoLmafia.updateDisplay("Looking for knick-knacks...");

    this.goTo(LeafletManager.HOUSE);
    this.parseMantelpiece(this.executeCommand("examine fireplace"));

    if (this.magic == null) {
      this.executeCommand("take trophy");
      this.trophy = true;
      return true;
    }

    if (!invokeMagic) {
      return false;
    }

    this.parseMagic(this.executeCommand(this.magic));
    return true;
  }

  private void getRing() {
    if (this.ring) {
      return;
    }

    if (this.location < LeafletManager.BOTTOM) {
      this.goTo(LeafletManager.BOTTOM);
    }

    KoLmafia.updateDisplay("Finding the giant...");
    this.getScroll();

    if (this.parchment && !KoLCharacter.hasSkill(SkillPool.CLEESH)) {
      this.executeCommand("GNUSTO CLEESH");
      ResponseTextParser.learnSkill("CLEESH");
      this.parchment = false;
      this.scroll = false;
    }

    this.goTo(LeafletManager.TABLE);

    if (!this.giant) {
      this.executeCommand("CLEESH giant");
    }

    this.executeCommand("take ring");
    this.ring = true;
  }

  private void getScroll() {
    if (this.scroll) {
      return;
    }

    this.goTo(LeafletManager.TREE);

    // If it's not in the bowl of petunias, we've gotten it and memorized it
    if (this.petunias) {
      return;
    }

    this.getRuby();
    this.goTo(LeafletManager.TREE);
    this.executeCommand("throw ruby at petunias");
    this.ruby = false;
    this.executeCommand("read scroll");
  }

  private void getRuby() {
    if (this.ruby) {
      return;
    }

    this.goTo(LeafletManager.TREE);
    if (!this.roadrunner) {
      if (!this.egg) {
        this.executeCommand("take egg");
      }
      this.executeCommand("throw egg at roadrunner");
      this.egg = false;
    }

    this.goTo(LeafletManager.BOTTOM);
    this.executeCommand("move leaves");
    this.ruby = true;
  }

  private void goTo(final int destination) {
    // If you've already reached your destination,
    // you do not need to move.

    if (this.location == destination) {
      return;
    }

    // Otherwise, get necessary items and go where
    // you need to go.

    switch (destination) {
      case HOUSE:
        switch (this.location) {
          case BANK:
          case PATH:
          case CLEARING:
          case CAVE:
            this.goTo(LeafletManager.FIELD);
          // Fall through
          case FIELD:
            this.openDoor();
            this.executeCommand("east");
            break;
          default:
            break;
        }

        break;

      case FIELD:
        switch (this.location) {
          case HOUSE:
            this.executeCommand("west");
            break;
          case CLEARING:
          case CAVE:
            this.goTo(LeafletManager.PATH);
          // Fall through
          case PATH:
            this.executeCommand("south");
            break;
          case BANK:
            this.executeCommand("north");
            break;
          default:
            break;
        }

        break;

      case PATH:
        switch (this.location) {
          case HOUSE:
          case BANK:
            this.goTo(LeafletManager.FIELD);
          // Fall through
          case FIELD:
            this.executeCommand("north");
            break;
          case CLEARING:
            this.executeCommand("east");
            break;
          case CAVE:
            this.executeCommand("south");
            break;
          default:
            break;
        }

        break;

      case CLEARING:
        this.cutHedge();
        this.goTo(LeafletManager.PATH);
        this.executeCommand("west");
        break;

      case CAVE:
        this.getTorch();
        this.goTo(LeafletManager.PATH);
        this.executeCommand("north");
        break;

      case BANK:
        this.wearBoots();
        this.goTo(LeafletManager.FIELD);
        this.executeCommand("south");
        break;

      // From here on we've entered the maze and can't go back
      case FOREST:

        // No return
        if (this.location > LeafletManager.FOREST) {
          return;
        }
        this.goTo(LeafletManager.BANK);
        this.executeCommand("south");
        this.executeCommand("south");
        break;

      case BOTTOM:
        switch (this.location) {
          default:
            this.goTo(LeafletManager.FOREST);
          // Fall through
          case FOREST:
            // Stumble around until we get out
            KoLmafia.updateDisplay("Navigating the forest...");
            while (this.exit != null) {
              this.executeCommand(this.exit);
            }
            break;
          case TABLE:
            this.goTo(LeafletManager.TREE);
          // Fall through
          case TREE:
            this.executeCommand("down");
            break;
        }

        break;

      case TREE:
        switch (this.location) {
          case BOTTOM -> this.executeCommand("up");
          case TABLE -> this.executeCommand("down");
        }

        break;

      case TABLE:
        this.goTo(LeafletManager.TREE);
        this.executeCommand("up");
        break;
    }
  }

  private void getSword() {
    if (this.sword) {
      return;
    }

    this.goTo(LeafletManager.HOUSE);
    this.executeCommand("take sword");
    this.sword = true;
  }

  private void getStick() {
    if (this.stick || this.torch) {
      return;
    }

    this.goTo(LeafletManager.PATH);
    this.executeCommand("take stick");
    this.stick = true;
  }

  private void cutHedge() {
    if (this.hedge) {
      return;
    }

    this.getSword();
    this.goTo(LeafletManager.PATH);

    if (!this.hedge) {
      this.executeCommand("cut hedge");
    }
  }

  private void openDoor() {
    if (this.door) {
      return;
    }

    this.goTo(LeafletManager.FIELD);

    if (!this.door) {
      this.executeCommand("open door");
    }
  }

  private void getTorch() {
    if (this.torch) {
      return;
    }

    this.cutHedge();

    if (!this.stick) {
      this.getStick();
    }

    this.goTo(LeafletManager.CLEARING);
    this.executeCommand("light stick");
    this.torch = true;
  }

  private void killSerpent() {
    if (this.serpent) {
      return;
    }

    this.goTo(LeafletManager.CAVE);

    if (!this.serpent) {
      this.executeCommand("kill serpent");
    }
  }

  private void wearBoots() {
    if (this.wornboots) {
      return;
    }

    this.getBoots();
    this.executeCommand("wear boots");
    this.wornboots = true;
  }

  private void getBoots() {
    if (this.boots) {
      return;
    }

    this.lightFire();
    this.executeCommand("take boots");
    this.boots = true;
  }

  private void lightFire() {
    this.getTorch();
    this.goTo(LeafletManager.HOUSE);

    if (this.fireplace) {
      return;
    }

    if (!this.parchment) {
      this.executeCommand("examine fireplace");
      this.executeCommand("examine tinder");
      this.parchment = true;
    }

    this.executeCommand("light fireplace");
    this.fireplace = true;
  }

  private static class LeafletException extends RuntimeException {
    public LeafletException(final String s) {
      super(s == null ? "" : s);
    }
  }
}
