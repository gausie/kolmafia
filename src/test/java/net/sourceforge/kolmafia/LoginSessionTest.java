package net.sourceforge.kolmafia;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.sameInstance;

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
}
