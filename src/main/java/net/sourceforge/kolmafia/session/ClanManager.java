package net.sourceforge.kolmafia.session;

import java.io.BufferedReader;
import java.io.File;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.java.dev.spellcast.utilities.DataUtilities;
import net.java.dev.spellcast.utilities.LockableListModel;
import net.java.dev.spellcast.utilities.SortedListModel;
import net.sourceforge.kolmafia.AdventureResult;
import net.sourceforge.kolmafia.KoLCharacter;
import net.sourceforge.kolmafia.KoLConstants;
import net.sourceforge.kolmafia.KoLConstants.CraftingType;
import net.sourceforge.kolmafia.KoLConstants.MafiaState;
import net.sourceforge.kolmafia.KoLmafia;
import net.sourceforge.kolmafia.RequestLogger;
import net.sourceforge.kolmafia.RequestThread;
import net.sourceforge.kolmafia.StaticEntity;
import net.sourceforge.kolmafia.chat.ChatManager;
import net.sourceforge.kolmafia.objectpool.Concoction;
import net.sourceforge.kolmafia.objectpool.ConcoctionPool;
import net.sourceforge.kolmafia.objectpool.ItemPool;
import net.sourceforge.kolmafia.persistence.AscensionSnapshot;
import net.sourceforge.kolmafia.persistence.AscensionSnapshot.AscensionFilter;
import net.sourceforge.kolmafia.persistence.ConcoctionDatabase;
import net.sourceforge.kolmafia.persistence.ProfileSnapshot;
import net.sourceforge.kolmafia.persistence.ProfileSnapshot.ProfileFilter;
import net.sourceforge.kolmafia.preferences.Preferences;
import net.sourceforge.kolmafia.request.AscensionHistoryRequest;
import net.sourceforge.kolmafia.request.ClanLogRequest;
import net.sourceforge.kolmafia.request.ClanLoungeRequest;
import net.sourceforge.kolmafia.request.ClanLoungeRequest.Action;
import net.sourceforge.kolmafia.request.ClanMembersRequest;
import net.sourceforge.kolmafia.request.ClanRumpusRequest;
import net.sourceforge.kolmafia.request.ClanRumpusRequest.RequestType;
import net.sourceforge.kolmafia.request.ClanStashRequest;
import net.sourceforge.kolmafia.request.FightRequest;
import net.sourceforge.kolmafia.request.GenericRequest;
import net.sourceforge.kolmafia.request.ProfileRequest;
import net.sourceforge.kolmafia.utilities.FileUtilities;
import net.sourceforge.kolmafia.utilities.LogStream;
import net.sourceforge.kolmafia.webui.RelayLoader;

public abstract class ClanManager {
  private static final Pattern WHITELIST_PATTERN = Pattern.compile("<b>([^<]+)</b> \\(#(\\d+)\\)");

  private static String snapshotFolder = "clan/";

  private static final Map<String, String> profileMap = ProfileSnapshot.getProfileMap();
  private static final Map<String, String> ascensionMap = AscensionSnapshot.getAscensionMap();

  public static class State {
    private int clanId = 0;
    private String clanName = null;
    private boolean stashRetrieved = false;
    private boolean ranksRetrieved = false;

    private final ArrayList<String> currentMembers = new ArrayList<>();
    private final ArrayList<String> whiteListMembers = new ArrayList<>();

    private final Map<String, String> titleMap = new HashMap<>();
    private final Map<Integer, List<AdventureResult>> clanLounge = new HashMap<>();
    private final Map<Integer, List<String>> clanRumpus = new LinkedHashMap<>();
    private final Map<Integer, List<String>> clanHotdogs = new HashMap<>();

    private final List<?> battleList = new ArrayList<>();
  }

  private static State state() {
    return KoLmafia.characterState().clanManager;
  }

  private static final LockableListModel<String> rankList = new LockableListModel<>();
  private static final SortedListModel<AdventureResult> stashContents = new SortedListModel<>();

  public static final AdventureResult HOT_DOG_STAND = ItemPool.get(ItemPool.CLAN_HOT_DOG_STAND, 1);
  public static final AdventureResult SPEAKEASY = ItemPool.get(ItemPool.CLAN_SPEAKEASY, 1);
  public static final AdventureResult FLOUNDRY = ItemPool.get(ItemPool.CLAN_FLOUNDRY, 1);

  public static final void clearCache(boolean newCharacter) {
    ProfileSnapshot.clearCache();
    AscensionSnapshot.clearCache();
    ChatManager.resetClanMessages();
    ClanLoungeRequest.resetHotdogs();
    ClanLoungeRequest.resetSpeakeasy();
    ClanLoungeRequest.resetFloundry();
    FightRequest.resetKisses();

    state().clanId = 0;
    state().clanName = null;
    state().stashRetrieved = false;
    state().ranksRetrieved = false;

    state().currentMembers.clear();
    state().whiteListMembers.clear();

    ClanManager.profileMap.clear();
    ClanManager.ascensionMap.clear();
    state().titleMap.clear();
    state().battleList.clear();
    ClanManager.rankList.clear();
    ClanManager.stashContents.clear();

    if (newCharacter) {
      state().clanLounge.clear();
      state().clanRumpus.clear();
      state().clanHotdogs.clear();
    }
  }

  public static final void resetClanId() {
    state().clanId = 0;
    state().clanName = null;
    KoLCharacter.setClan(false);
  }

  // For testing
  public static void setClan(int clanId, String clanName) {
    // Drop all saved clan information
    ClanManager.clearCache(true);

    // Save new clan information
    state().clanId = clanId;
    state().clanName = clanName;
  }

  private static void retrieveClanIdAndName() {
    if (state().clanId != 0) {
      return;
    }

    ProfileRequest request = new ProfileRequest(KoLCharacter.getPlayerName());
    RequestThread.postRequest(request);
  }

  public static final int getClanId() {
    ClanManager.retrieveClanIdAndName();
    return state().clanId;
  }

  public static final String getClanName(boolean update) {
    if (update) {
      ClanManager.retrieveClanIdAndName();
    }

    return state().clanName;
  }

  public static final void setClanId(int id) {
    state().clanId = id;
  }

  public static final void changeClan(final int clanId, String clanName) {
    // Drop all saved clan information
    ClanManager.clearCache(false);

    // Save new clan information
    state().clanId = clanId;
    state().clanName = clanName;

    // Visit lounge and rumpus room to see what is there
    if (clanName != null && !clanName.equals("")) {
      RequestLogger.updateSessionLog("You are currently a member of " + clanName);
      RequestLogger.printLine("You are currently a member of " + clanName);

      if (!ClanManager.getClanRumpus().isEmpty()) {
        // All of this stuff has already been checked, but hot dogs and
        // such need to be re-added as concoctions for the returned-to clan
        for (AdventureResult item : ClanManager.getClanLounge()) {
          if (ClanLoungeRequest.maybeAddSpeakeasyDrink(item)) {
            continue;
          }
          if (ClanLoungeRequest.isFloundryItem(item)) {
            Concoction c = ConcoctionPool.get(item);
            c.setMixingMethod(CraftingType.FLOUNDRY);
            ConcoctionDatabase.getUsables().add(c);
          }
        }
        for (String hotdog : ClanManager.getHotdogs()) {
          Concoction c = ClanLoungeRequest.addHotDog(hotdog);
          if (c != null) {
            ConcoctionDatabase.getUsables().add(c);
          }
        }
        ConcoctionDatabase.refreshConcoctions();
        KoLCharacter.recalculateAdjustments();
        KoLCharacter.updateStatus();
        return;
      }

      // Equipment can be on either the first or second floor
      ClanLoungeRequest.visitLounge();
      ClanLoungeRequest.visitLoungeFloor2();

      // Check hotdog stand, speakeasy, and floundry, if present
      if (ClanManager.getClanLounge().contains(HOT_DOG_STAND)) {
        ClanLoungeRequest.visitLounge(Action.HOT_DOG_STAND);
      }
      if (ClanManager.getClanLounge().contains(SPEAKEASY)) {
        ClanLoungeRequest.visitLounge(Action.SPEAKEASY);
      }
      if (ClanManager.getClanLounge().contains(FLOUNDRY)) {
        ClanLoungeRequest.visitLounge(Action.FLOUNDRY);
      }

      RequestThread.postRequest(new ClanRumpusRequest(RequestType.SEARCH));
    } else {
      RequestLogger.printLine("You are not currently a member of a clan.");
    }
  }

  public static final void setClanName(String name) {
    boolean changed =
        (name == null)
            ? state().clanName != null
            : (state().clanName != null) ? !state().clanName.equals(name) : true;

    KoLCharacter.setClan(name != null && !name.equals(""));
    if (changed) {
      ClanManager.changeClan(state().clanId, name);
    }
  }

  public static final boolean isStashRetrieved() {
    return state().stashRetrieved;
  }

  public static final void setStashRetrieved() {
    state().stashRetrieved = true;
  }

  public static final LockableListModel<AdventureResult> getStash() {
    if (!ClanManager.isStashRetrieved() && !GenericRequest.abortIfInFightOrChoice(true)) {
      RequestThread.postRequest(new ClanStashRequest());
    }
    return ClanManager.stashContents;
  }

  public static final LockableListModel<String> getRankList() {
    if (!state().ranksRetrieved) {
      RequestThread.postRequest(new ClanMembersRequest(ClanManager.rankList));
      state().ranksRetrieved = true;
    }

    return ClanManager.rankList;
  }

  private static void updateCurrentMembers() {
    state().currentMembers.clear();

    ClanMembersRequest cmr = new ClanMembersRequest(false);
    RequestThread.postRequest(cmr);
    Collections.sort(state().currentMembers);

    ClanManager.snapshotFolder =
        "clan/" + state().clanId + "/" + KoLConstants.WEEKLY_FORMAT.format(new Date()) + "/";

    KoLmafia.updateDisplay("Clan data retrieved.");
  }

  private static void updateWhiteList() {
    state().whiteListMembers.clear();

    GenericRequest whiteListFinder = new GenericRequest("clan_office.php");
    RequestThread.postRequest(whiteListFinder);

    if (whiteListFinder.responseText == null
        || !whiteListFinder.responseText.contains("clan_whitelist.php")) {
      return;
    }

    whiteListFinder = new GenericRequest("clan_whitelist.php");
    RequestThread.postRequest(whiteListFinder);

    Matcher whiteListMatcher = ClanManager.WHITELIST_PATTERN.matcher(whiteListFinder.responseText);
    while (whiteListMatcher.find()) {
      String currentName = whiteListMatcher.group(1);
      ContactManager.registerPlayerId(currentName, whiteListMatcher.group(2));

      currentName = currentName.toLowerCase();
      if (!state().currentMembers.contains(currentName)) {
        state().whiteListMembers.add(currentName);
      }
    }

    Collections.sort(state().whiteListMembers);
  }

  private static void retrieveClanData() {
    if (KoLmafia.isAdventuring()) {
      return;
    }

    if (!ClanManager.profileMap.isEmpty()) {
      return;
    }

    ClanManager.retrieveClanIdAndName();
    ClanManager.updateCurrentMembers();
    ClanManager.updateWhiteList();
  }

  private static boolean retrieveMemberData(
      final boolean retrieveProfileData, final boolean retrieveAscensionData) {
    // First, determine how many member profiles need to be retrieved
    // before this happens.

    int requestsNeeded = 0;

    String filename;
    File profile, ascensionData;
    String currentProfile, currentAscensionData;

    String[] names = new String[ClanManager.profileMap.size()];
    ClanManager.profileMap.keySet().toArray(names);

    for (int i = 0; i < names.length; ++i) {
      KoLmafia.updateDisplay(
          "Cache data lookup for member " + (i + 1) + " of " + names.length + "...");

      currentProfile = ClanManager.profileMap.get(names[i]);
      currentAscensionData = ClanManager.ascensionMap.get(names[i]);

      filename = ClanManager.getFileName(names[i]);
      profile =
          new File(KoLConstants.ROOT_LOCATION, ClanManager.snapshotFolder + "profiles/" + filename);
      ascensionData =
          new File(
              KoLConstants.ROOT_LOCATION, ClanManager.snapshotFolder + "ascensions/" + filename);

      if (retrieveProfileData) {
        if (currentProfile.equals("") && !profile.exists()) {
          ++requestsNeeded;
        }

        if (currentProfile.equals("") && profile.exists()) {
          ClanManager.initializeProfile(names[i]);
        }
      }

      if (retrieveAscensionData) {
        if (currentAscensionData.equals("") && !ascensionData.exists()) {
          ++requestsNeeded;
        }

        if (currentAscensionData.equals("") && ascensionData.exists()) {
          ClanManager.initializeAscensionData(names[i]);
        }
      }
    }

    // If all the member profiles have already been retrieved, then
    // you won't need to look up any profiles, so it takes no time.
    // No need to confirm with the user.  Therefore, return.

    if (requestsNeeded == 0) {
      return true;
    }

    // Now that it's known what the user wishes to continue,
    // you begin initializing all the data.

    // Create a special HTML file for each of the
    // players in the ProfileSnapshot so that it can be
    // navigated at leisure.

    for (int i = 0; i < names.length && KoLmafia.permitsContinue(); ++i) {
      KoLmafia.updateDisplay(
          "Loading profile for member " + (i + 1) + " of " + names.length + "...");

      currentProfile = ClanManager.profileMap.get(names[i]);
      currentAscensionData = ClanManager.ascensionMap.get(names[i]);

      if (retrieveProfileData && currentProfile.equals("")) {
        ClanManager.initializeProfile(names[i]);
      }

      if (retrieveAscensionData && currentAscensionData.equals("")) {
        ClanManager.initializeAscensionData(names[i]);
      }
    }

    return true;
  }

  public static final String getURLName(final String name) {
    return Preferences.baseUserName(name)
        + "_(%23"
        + ContactManager.getPlayerId(name)
        + ")"
        + ".htm";
  }

  public static final String getFileName(final String name) {
    return Preferences.baseUserName(name) + "_(#" + ContactManager.getPlayerId(name) + ")" + ".htm";
  }

  private static void initializeProfile(final String name) {
    File profile =
        new File(
            KoLConstants.ROOT_LOCATION,
            ClanManager.snapshotFolder + "profiles/" + ClanManager.getFileName(name));

    if (profile.exists()) {
      try {
        StringBuilder profileString = new StringBuilder();
        String currentLine;
        try (BufferedReader istream = FileUtilities.getReader(profile)) {
          while ((currentLine = istream.readLine()) != null) {
            profileString.append(currentLine);
            profileString.append(KoLConstants.LINE_BREAK);
          }
        }

        ClanManager.profileMap.put(name.toLowerCase(), profileString.toString());
      } catch (Exception e) {
        // This should not happen.  Therefore, print
        // a stack trace for debug purposes.

        StaticEntity.printStackTrace(e, "Failed to load cached profile");
        return;
      }
    } else {
      // Otherwise, run the request and pull the data from the
      // web server.

      ProfileRequest request = new ProfileRequest(name);
      request.initialize();

      String data =
          KoLConstants.LINE_BREAK_PATTERN
              .matcher(
                  KoLConstants.COMMENT_PATTERN
                      .matcher(
                          KoLConstants.STYLE_PATTERN
                              .matcher(
                                  KoLConstants.SCRIPT_PATTERN
                                      .matcher(request.responseText)
                                      .replaceAll(""))
                              .replaceAll(""))
                      .replaceAll(""))
              .replaceAll("")
              .replaceAll(
                  "ascensionhistory.php\\?back=other&who=" + ContactManager.getPlayerId(name),
                  "../ascensions/" + ClanManager.getURLName(name));

      ClanManager.profileMap.put(name, data);

      // To avoid retrieving the file again, store the intermediate
      // result in a local file.

      try (PrintStream ostream = LogStream.openStream(profile, true)) {
        ostream.println(data);
      }
    }
  }

  private static void initializeAscensionData(final String name) {
    File ascension =
        new File(
            KoLConstants.ROOT_LOCATION,
            ClanManager.snapshotFolder + "ascensions/" + ClanManager.getFileName(name));

    if (ascension.exists()) {
      try {
        StringBuilder ascensionString = new StringBuilder();
        String currentLine;
        try (BufferedReader istream = FileUtilities.getReader(ascension)) {
          while ((currentLine = istream.readLine()) != null) {
            ascensionString.append(currentLine);
            ascensionString.append(KoLConstants.LINE_BREAK);
          }
        }

        ClanManager.ascensionMap.put(name, ascensionString.toString());
      } catch (Exception e) {
        // This should not happen.  Therefore, print
        // a stack trace for debug purposes.

        StaticEntity.printStackTrace(e, "Failed to load cached ascension history");
        return;
      }
    } else {
      // Otherwise, run the request and pull the data from the
      // web server.

      AscensionHistoryRequest request =
          new AscensionHistoryRequest(name, ContactManager.getPlayerId(name));
      request.initialize();

      String data =
          KoLConstants.LINE_BREAK_PATTERN
              .matcher(
                  KoLConstants.COMMENT_PATTERN
                      .matcher(
                          KoLConstants.STYLE_PATTERN
                              .matcher(
                                  KoLConstants.SCRIPT_PATTERN
                                      .matcher(request.responseText)
                                      .replaceAll(""))
                              .replaceAll(""))
                      .replaceAll(""))
              .replaceAll("")
              .replaceAll(
                  "<a href=\"charsheet.php\">",
                  "<a href=../profiles/" + ClanManager.getURLName(name));

      ClanManager.ascensionMap.put(name, data);

      // To avoid retrieving the file again, store the intermediate
      // result in a local file.

      try (PrintStream ostream = LogStream.openStream(ascension, true)) {
        ostream.println(data);
      }
    }
  }

  public static String getTitle(final String name) {
    return state().titleMap.get(name.toLowerCase());
  }

  public static final void registerMember(
      final String name, final String level, final String title) {
    String lowercase = name.toLowerCase();

    if (!state().currentMembers.contains(lowercase)) {
      state().currentMembers.add(lowercase);
    }
    if (!state().whiteListMembers.contains(lowercase)) {
      state().whiteListMembers.add(lowercase);
    }

    ProfileSnapshot.registerMember(name, level);
    AscensionSnapshot.registerMember(name);

    state().titleMap.put(lowercase, title);
  }

  public static final void unregisterMember(final String playerId) {
    String lowercase = ContactManager.getPlayerName(playerId).toLowerCase();

    state().currentMembers.remove(lowercase);
    state().whiteListMembers.remove(lowercase);

    ProfileSnapshot.unregisterMember(playerId);
    AscensionSnapshot.unregisterMember(playerId);
  }

  /**
   * Takes a ProfileSnapshot of clan member data for this clan. The user will be prompted for the
   * data they would like to include in this ProfileSnapshot, including complete player profiles,
   * favorite food, and any other data gathered by KoLmafia. If the clan member list was not
   * previously initialized, this method will also initialize that list.
   */
  public static final void takeSnapshot(
      final int mostAscensionsBoardSize,
      final int mainBoardSize,
      final int classBoardSize,
      final int maxAge,
      final boolean playerMoreThanOnce,
      final boolean localProfileLink) {
    ClanManager.retrieveClanData();

    File standardFile =
        new File(KoLConstants.ROOT_LOCATION, ClanManager.snapshotFolder + "standard.htm");
    File softcoreFile =
        new File(KoLConstants.ROOT_LOCATION, ClanManager.snapshotFolder + "softcore.htm");
    File hardcoreFile =
        new File(KoLConstants.ROOT_LOCATION, ClanManager.snapshotFolder + "hardcore.htm");
    File casualFile =
        new File(KoLConstants.ROOT_LOCATION, ClanManager.snapshotFolder + "casual.htm");
    File sortingScript =
        new File(
            KoLConstants.ROOT_LOCATION, ClanManager.snapshotFolder + KoLConstants.SORTTABLE_JS);

    // If initialization was unsuccessful, then there isn't
    // enough data to create a clan ProfileSnapshot.

    if (!ClanManager.retrieveMemberData(true, true)) {
      KoLmafia.updateDisplay(MafiaState.ERROR, "Initialization failed.");
      return;
    }

    // Now, store the clan snapshot into the appropriate
    // data folder.

    KoLmafia.updateDisplay("Storing clan snapshot...");

    try {
      try (PrintStream ostream = LogStream.openStream(standardFile, true)) {
        ostream.println(ProfileSnapshot.getStandardData(localProfileLink));
      }

      String line;
      BufferedReader script = DataUtilities.getReader("relay", KoLConstants.SORTTABLE_JS);

      try (PrintStream ostream = LogStream.openStream(sortingScript, true)) {
        while ((line = script.readLine()) != null) {
          ostream.println(line);
        }
      }

      KoLmafia.updateDisplay("Storing ascension snapshot...");

      try (PrintStream ostream = LogStream.openStream(softcoreFile, true)) {
        ostream.println(
            AscensionSnapshot.getAscensionData(
                AscensionFilter.NORMAL,
                mostAscensionsBoardSize,
                mainBoardSize,
                classBoardSize,
                maxAge,
                playerMoreThanOnce,
                localProfileLink));
      }

      try (PrintStream ostream = LogStream.openStream(hardcoreFile, true)) {
        ostream.println(
            AscensionSnapshot.getAscensionData(
                AscensionFilter.HARDCORE,
                mostAscensionsBoardSize,
                mainBoardSize,
                classBoardSize,
                maxAge,
                playerMoreThanOnce,
                localProfileLink));
      }

      try (PrintStream ostream = LogStream.openStream(casualFile, true)) {
        ostream.println(
            AscensionSnapshot.getAscensionData(
                AscensionFilter.CASUAL,
                mostAscensionsBoardSize,
                mainBoardSize,
                classBoardSize,
                maxAge,
                playerMoreThanOnce,
                localProfileLink));
      }
    } catch (Exception e) {
      StaticEntity.printStackTrace(e);
    }

    KoLmafia.updateDisplay("Snapshot generation completed.");

    // To make things less confusing, load the summary
    // file inside of the default browser after completion.

    RelayLoader.openSystemBrowser(standardFile);
    RelayLoader.openSystemBrowser(softcoreFile);
    RelayLoader.openSystemBrowser(hardcoreFile);
    RelayLoader.openSystemBrowser(casualFile);
  }

  /**
   * Stores all of the transactions made in the clan stash. This loads the existing clan stash log
   * and updates it with all transactions made by every clan member. this format allows people to
   * see WHO is using the stash, rather than just what is being done with the stash.
   */
  public static final void saveStashLog() {
    ClanManager.retrieveClanData();
    RequestThread.postRequest(new ClanLogRequest());
  }

  /** Retrieves the clan membership in the form of a list object. */
  public static final List<String> getWhiteList() {
    ClanManager.retrieveClanData();
    return state().whiteListMembers;
  }

  public static final boolean isCurrentMember(final String memberName) {
    // If we are busy, we can't go and fetch the member list.
    if (KoLmafia.isAdventuring()) {
      return false;
    }

    // Force an update every time for this, since players can come and go asynchronously.
    ClanManager.updateCurrentMembers();
    return Collections.binarySearch(state().currentMembers, memberName.toLowerCase()) > -1;
  }

  public static final boolean isMember(final String memberName) {
    ClanManager.retrieveClanData();
    return Collections.binarySearch(state().whiteListMembers, memberName.toLowerCase()) > -1;
  }

  public static final void applyFilter(
      final int matchType, final ProfileFilter filterType, final String filter) {
    ClanManager.retrieveClanData();

    // Certain filter types do not require the player profiles
    // to be looked up.  These can be processed immediately,
    // without prompting the user for confirmation.

    switch (filterType) {
      case NAME:
      case LEVEL:
      case KARMA:
        break;

      default:
        ClanManager.retrieveMemberData(true, false);
    }

    ProfileSnapshot.applyFilter(matchType, filterType, filter);
  }

  public static final List<AdventureResult> getClanLounge() {
    List<AdventureResult> list = state().clanLounge.get(state().clanId);
    return list == null ? new ArrayList<>() : list;
  }

  public static final void addToLounge(AdventureResult item) {

    List<AdventureResult> list = state().clanLounge.get(state().clanId);
    if (list == null) {
      state().clanLounge.put(state().clanId, new ArrayList<>());
      list = state().clanLounge.get(state().clanId);
    }
    list.add(item);
  }

  public static final List<String> getClanRumpus() {
    List<String> list = state().clanRumpus.get(state().clanId);
    return list == null ? new ArrayList<>() : list;
  }

  public static final void setClanRumpus(List<String> rumpus) {
    state().clanRumpus.put(state().clanId, rumpus);
  }

  public static void addToRumpus(final String it) {
    state().clanRumpus.computeIfAbsent(state().clanId, (id) -> new ArrayList<>()).add(it);
  }

  public static void removeFromRumpus(final String it) {
    state()
        .clanRumpus
        .computeIfPresent(
            state().clanId,
            (id, list) -> {
              list.remove(it);
              return list;
            });
  }

  public static final List<String> getHotdogs() {
    List<String> list = state().clanHotdogs.get(state().clanId);
    return list == null ? new ArrayList<>() : list;
  }

  public static final void addHotdog(String hotdog) {
    List<String> list = state().clanHotdogs.get(state().clanId);
    if (list == null) {
      state().clanHotdogs.put(state().clanId, new ArrayList<>());
      list = state().clanHotdogs.get(state().clanId);
    }
    list.add(hotdog);
  }
}
