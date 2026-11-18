package net.sourceforge.kolmafia;

public class LoginSession {
  private final String playerName;
  private int playerId = 0;
  private volatile CharacterState character = new CharacterState();

  public LoginSession(final String playerName) {
    this.playerName = playerName;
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

  public CharacterState character() {
    return this.character;
  }

  public void resetCharacter() {
    this.character = new CharacterState();
  }
}
