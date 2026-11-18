package net.sourceforge.kolmafia.request;

import static internal.helpers.Player.withHttpClientBuilder;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;

import internal.network.FakeHttpClientBuilder;
import net.sourceforge.kolmafia.KoLCharacter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

public class UntinkerRequestTest {
  private static final String CAN_UNTINKER =
      "I can take apart anything that's put together with meat paste, but you don't have anything like that...";

  @BeforeAll
  public static void beforeAll() {
    KoLCharacter.reset("UntinkerRequestTest");
  }

  @Test
  void checksAvailabilityOncePerCharacter() {
    var builder = new FakeHttpClientBuilder();
    var client = builder.client;

    try (var cleanups = withHttpClientBuilder(builder)) {
      client.addResponse(200, CAN_UNTINKER);
      client.addResponse(200, CAN_UNTINKER);

      assertThat(UntinkerRequest.canUntinker(), is(true));
      assertThat(UntinkerRequest.canUntinker(), is(true));
      assertThat(client.getRequests(), hasSize(1));

      KoLCharacter.reset("");
      KoLCharacter.reset("UntinkerRequestTest");

      try (var newConnection = withHttpClientBuilder(builder)) {
        assertThat(UntinkerRequest.canUntinker(), is(true));
        assertThat(client.getRequests(), hasSize(2));
      }
    }
  }
}
