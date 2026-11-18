package net.sourceforge.kolmafia;

import java.io.PrintStream;
import java.util.LinkedHashSet;
import java.util.Set;
import net.sourceforge.kolmafia.preferences.UserPreferences;
import net.sourceforge.kolmafia.request.GenericRequest.ServerCookie;
import net.sourceforge.kolmafia.request.GenericRequest.TopMenuStyle;
import net.sourceforge.kolmafia.utilities.NullStream;

public class LoginSession {
  public static class Connection {
    private String sessionId = null;
    private String passwordHash = "";
    private String passwordHashValue = "";
    private final Set<ServerCookie> serverCookies = new LinkedHashSet<>();

    public String getSessionId() {
      return this.sessionId;
    }

    public void setSessionId(final String sessionId) {
      this.sessionId = sessionId;
    }

    public String getPasswordHash() {
      return this.passwordHash;
    }

    public String getPasswordHashValue() {
      return this.passwordHashValue;
    }

    public void setPasswordHash(final String hash) {
      this.passwordHash = hash;
      this.passwordHashValue = "".equals(hash) ? "" : "=" + hash;
    }

    public Set<ServerCookie> getServerCookies() {
      return this.serverCookies;
    }
  }

  private static volatile LoginSession current = new LoginSession("", new Connection());

  public static LoginSession current() {
    return current;
  }

  public static void start(final String playerName, final Connection connection) {
    current = new LoginSession(playerName, connection);
  }

  private final String playerName;
  private int playerId = 0;
  private volatile Connection connection;
  private final UserPreferences preferences = new UserPreferences();
  private volatile CharacterState character = null;
  private TopMenuStyle topMenuStyle = TopMenuStyle.UNKNOWN;
  private boolean ascending = false;
  private volatile PrintStream sessionLog = NullStream.INSTANCE;

  public LoginSession(final String playerName, final Connection connection) {
    this.playerName = playerName;
    this.connection = connection;
  }

  public String getPlayerName() {
    return this.playerName;
  }

  public int getPlayerId() {
    return this.playerId;
  }

  public void setPlayerId(final int playerId) {
    this.playerId = playerId;
  }

  public Connection connection() {
    return this.connection;
  }

  public void setConnection(final Connection connection) {
    this.connection = connection;
  }

  public UserPreferences preferences() {
    return this.preferences;
  }

  public CharacterState character() {
    var character = this.character;
    if (character != null) {
      return character;
    }
    synchronized (this) {
      if (this.character == null) {
        this.character = new CharacterState();
      }
      return this.character;
    }
  }

  public synchronized void resetCharacter() {
    this.character = new CharacterState();
  }

  public TopMenuStyle getTopMenuStyle() {
    return this.topMenuStyle;
  }

  public void setTopMenuStyle(final TopMenuStyle topMenuStyle) {
    this.topMenuStyle = topMenuStyle;
  }

  public boolean isAscending() {
    return this.ascending;
  }

  public void setAscending(final boolean ascending) {
    this.ascending = ascending;
  }

  public PrintStream getSessionLog() {
    return this.sessionLog;
  }

  public void setSessionLog(final PrintStream sessionLog) {
    this.sessionLog = sessionLog;
  }
}
