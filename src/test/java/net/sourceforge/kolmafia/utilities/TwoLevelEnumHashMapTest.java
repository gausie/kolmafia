package net.sourceforge.kolmafia.utilities;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.sameInstance;

import java.util.concurrent.ConcurrentHashMap;
import net.sourceforge.kolmafia.ModifierType;
import org.junit.jupiter.api.Test;

public class TwoLevelEnumHashMapTest {
  @Test
  public void level2FactoryCreatesEveryInnerMapUpFront() {
    var map =
        new TwoLevelEnumHashMap<ModifierType, String, Integer>(
            ModifierType.class, ConcurrentHashMap::new);

    for (var type : ModifierType.values()) {
      assertThat(map.getAll(type), instanceOf(ConcurrentHashMap.class));
    }
  }

  @Test
  public void clearKeepsTheInnerMaps() {
    var map =
        new TwoLevelEnumHashMap<ModifierType, String, Integer>(
            ModifierType.class, ConcurrentHashMap::new);
    var inner = map.getAll(ModifierType.ITEM);
    map.put(ModifierType.ITEM, "a", 1);

    map.clear();

    assertThat(map.size(), is(0));
    assertThat(map.getAll(ModifierType.ITEM), sameInstance(inner));
  }
}
