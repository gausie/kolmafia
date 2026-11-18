package net.sourceforge.kolmafia;

import net.sourceforge.kolmafia.session.CrystalBallManager;
import net.sourceforge.kolmafia.session.LocketManager;

public class CharacterState {
  public final LocketManager.State locketManager = new LocketManager.State();
  public final CrystalBallManager.State crystalBallManager = new CrystalBallManager.State();
}
