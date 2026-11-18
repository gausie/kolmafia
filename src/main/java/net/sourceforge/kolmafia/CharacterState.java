package net.sourceforge.kolmafia;

import net.sourceforge.kolmafia.persistence.SkillDatabase;
import net.sourceforge.kolmafia.request.DwarfFactoryRequest;
import net.sourceforge.kolmafia.request.StorageRequest;
import net.sourceforge.kolmafia.session.CrystalBallManager;
import net.sourceforge.kolmafia.session.LocketManager;

public class CharacterState {
  public final KoLCharacter.State kolCharacter = new KoLCharacter.State();
  public final LocketManager.State locketManager = new LocketManager.State();
  public final CrystalBallManager.State crystalBallManager = new CrystalBallManager.State();
  public final DwarfFactoryRequest.State dwarfFactoryRequest = new DwarfFactoryRequest.State();
  public final SkillDatabase.State skillDatabase = new SkillDatabase.State();
  public final SpecialOutfit.State specialOutfit = new SpecialOutfit.State();
  public final StorageRequest.State storageRequest = new StorageRequest.State();
}
