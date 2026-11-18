package net.sourceforge.kolmafia;

import static internal.helpers.Player.withSavePreferencesToFile;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.sameInstance;

import java.io.File;
import net.sourceforge.kolmafia.preferences.Preferences;
import net.sourceforge.kolmafia.request.GenericRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

public class LoginSessionTest {
  @AfterEach
  public void afterEach() {
    KoLCharacter.reset("");
  }

  @Test
  void newPlayerAdoptsTheLoginConnection() {
    var connection = new LoginSession.Connection();
    connection.setSessionId("PHPSESSID=abc");

    KoLCharacter.reset("");
    KoLCharacter.reset("LoginSessionTest", connection);

    assertThat(KoLmafia.loginSession().connection(), sameInstance(connection));
    assertThat(GenericRequest.getSessionId(), equalTo("PHPSESSID=abc"));
  }

  @Test
  void samePlayerKeepsItsSession() {
    var connection = new LoginSession.Connection();
    KoLCharacter.reset("");
    KoLCharacter.reset("LoginSessionTest", connection);
    var session = KoLmafia.loginSession();

    KoLCharacter.reset("LoginSessionTest", new LoginSession.Connection());

    assertThat(KoLmafia.loginSession(), sameInstance(session));
    assertThat(KoLmafia.loginSession().connection(), sameInstance(connection));
  }

  @Test
  void ascensionKeepsSessionAndReplacesCharacterState() {
    KoLCharacter.reset("");
    KoLCharacter.reset("LoginSessionTest");
    var session = KoLmafia.loginSession();
    var character = KoLmafia.characterState();

    KoLCharacter.reset(false);

    assertThat(KoLmafia.loginSession(), sameInstance(session));
    assertThat(KoLmafia.characterState() == character, equalTo(false));
  }

  @Test
  void switchingPlayerSavesThePreviousPlayersPreferences() {
    try (var cleanups = withSavePreferencesToFile()) {
      KoLCharacter.reset("");
      KoLCharacter.reset("LoginSessionTestA");
      Preferences.setString("loginSessionTestProp", "a");

      KoLCharacter.reset("LoginSessionTestB");
      assertThat(Preferences.getString("loginSessionTestProp"), equalTo(""));

      KoLCharacter.reset("LoginSessionTestA");
      assertThat(Preferences.getString("loginSessionTestProp"), equalTo("a"));
    } finally {
      KoLCharacter.reset("");
      for (var name : new String[] {"loginsessiontesta", "loginsessiontestb"}) {
        for (var suffix : new String[] {"txt", "bak", "journal"}) {
          new File("settings/" + name + "_prefs." + suffix).delete();
        }
      }
    }
  }

  @Test
  void ascensionKeepsPreferences() {
    KoLCharacter.reset("");
    KoLCharacter.reset("LoginSessionTest");
    Preferences.setString("loginSessionTestProp", "kept");

    KoLCharacter.reset(false);

    assertThat(Preferences.getString("loginSessionTestProp"), equalTo("kept"));
  }

  @Test
  void eachSessionHasItsOwnPreferences() {
    KoLCharacter.reset("");
    var anonymous = KoLmafia.loginSession().preferences();
    KoLCharacter.reset("LoginSessionTest");

    assertThat(KoLmafia.loginSession().preferences() == anonymous, equalTo(false));
  }
}
