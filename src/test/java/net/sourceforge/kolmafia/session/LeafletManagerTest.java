package net.sourceforge.kolmafia.session;

import static internal.helpers.Networking.assertPostRequest;
import static internal.helpers.Networking.getPostRequestBody;
import static internal.helpers.Player.withHttpClientBuilder;
import static internal.helpers.Player.withItem;
import static internal.helpers.Player.withProperty;
import static internal.matchers.Preference.isSetTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

import internal.helpers.Cleanups;
import internal.network.FakeHttpClientBuilder;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.sourceforge.kolmafia.KoLCharacter;
import net.sourceforge.kolmafia.objectpool.ItemPool;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

public class LeafletManagerTest {
  private static final String CAVE =
      "<b>Cave</b><p>There is an empty treasure chest here.<p>"
          + "You are carrying: A junk mail leaflet. A burning torch. A giant's pinky ring.";
  private static final String PATH = "<b>North of the Field</b><p>A path leads north.";
  private static final String FIELD = "<b>West of House</b><p>The front door is open.";
  private static final String HOUSE = "<b>In the House</b><p>You are in a small house.";
  private static final String MANTELPIECE =
      HOUSE + "<p>A brass bowling trophy sits on the mantelpiece.";
  private static final String TABLETOP =
      "<b>Tabletop</b><p>You are carrying: A giant's pinky ring.";

  @BeforeAll
  public static void beforeAll() {
    KoLCharacter.reset("LeafletManagerTest");
  }

  private static String command(final FakeHttpClientBuilder builder, final int index) {
    var body = getPostRequestBody(builder.client.getRequests().get(index));
    return URLDecoder.decode(body.replaceFirst("^.*command=", ""), StandardCharsets.UTF_8);
  }

  @Test
  void reportsLocationName() {
    var builder = new FakeHttpClientBuilder();

    try (var cleanups = withHttpClientBuilder(builder)) {
      builder.client.addResponse(200, CAVE);

      assertThat(LeafletManager.locationName(), equalTo("in the cave"));
      assertThat(builder.client.getRequests(), hasSize(1));
      assertPostRequest(builder.client.getRequests().get(0), "/leaflet.php", "command=inv");
    }
  }

  @Test
  void finishedLeafletOnlyChecksInventory() {
    var builder = new FakeHttpClientBuilder();
    var cleanups =
        new Cleanups(
            withHttpClientBuilder(builder),
            withItem(ItemPool.STRANGE_LEAFLET),
            withProperty("leafletCompleted", false));

    try (cleanups) {
      builder.client.addResponse(200, TABLETOP);

      LeafletManager.robStrangeLeaflet(false);

      assertThat(builder.client.getRequests(), hasSize(1));
      assertThat(command(builder, 0), equalTo("inv"));
      assertThat("leafletCompleted", isSetTo(true));
    }
  }

  @Test
  void takesTrophyWhenThereIsNoMagicWord() {
    var builder = new FakeHttpClientBuilder();
    var cleanups =
        new Cleanups(
            withHttpClientBuilder(builder),
            withItem(ItemPool.STRANGE_LEAFLET),
            withProperty("leafletCompleted", false));

    try (cleanups) {
      for (var page : new String[] {CAVE, CAVE, CAVE, PATH, FIELD, HOUSE, MANTELPIECE, HOUSE}) {
        builder.client.addResponse(200, page);
      }

      LeafletManager.robStrangeLeaflet(false);

      var commands = new String[builder.client.getRequests().size()];
      for (int i = 0; i < commands.length; ++i) {
        commands[i] = command(builder, i);
      }
      assertThat(
          List.of(commands),
          contains(
              "inv",
              "look behind chest",
              "look in hole",
              "south",
              "south",
              "east",
              "examine fireplace",
              "take trophy"));
      assertThat("leafletCompleted", isSetTo(true));
    }
  }
}
