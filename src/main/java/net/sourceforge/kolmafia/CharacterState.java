package net.sourceforge.kolmafia;

import net.sourceforge.kolmafia.persistence.AdventureQueueDatabase;
import net.sourceforge.kolmafia.persistence.AdventureSpentDatabase;
import net.sourceforge.kolmafia.persistence.SkillDatabase;
import net.sourceforge.kolmafia.request.ArcadeRequest;
import net.sourceforge.kolmafia.request.BasementRequest;
import net.sourceforge.kolmafia.request.DwarfFactoryRequest;
import net.sourceforge.kolmafia.request.MallPurchaseRequest;
import net.sourceforge.kolmafia.request.NPCPurchaseRequest;
import net.sourceforge.kolmafia.request.RelayRequest;
import net.sourceforge.kolmafia.request.UntinkerRequest;
import net.sourceforge.kolmafia.session.ClanManager;
import net.sourceforge.kolmafia.session.DvorakManager;
import net.sourceforge.kolmafia.session.EquipmentManager;
import net.sourceforge.kolmafia.session.IslandManager;
import net.sourceforge.kolmafia.session.LocketManager;
import net.sourceforge.kolmafia.session.MonsterManuelManager;
import net.sourceforge.kolmafia.session.ResultProcessor;
import net.sourceforge.kolmafia.session.RumpleManager;
import net.sourceforge.kolmafia.session.VolcanoMazeManager;
import net.sourceforge.kolmafia.session.WumpusManager;

public class CharacterState {
  private final String playerName;
  private int playerId;

  public CharacterState(final String playerName, final int playerId) {
    this.playerName = playerName;
    this.playerId = playerId;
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

  public final KoLCharacter.State kolCharacter = new KoLCharacter.State();
  public final LocketManager.State locketManager = new LocketManager.State();
  public final DwarfFactoryRequest.State dwarfFactoryRequest = new DwarfFactoryRequest.State();
  public final SkillDatabase.State skillDatabase = new SkillDatabase.State();
  public final SpecialOutfit.State specialOutfit = new SpecialOutfit.State();
  public final VolcanoMazeManager.State volcanoMazeManager = new VolcanoMazeManager.State();
  public final WumpusManager.State wumpusManager = new WumpusManager.State();
  public final RelayRequest.State relayRequest = new RelayRequest.State();
  public final ResultProcessor.State resultProcessor = new ResultProcessor.State();
  public final EquipmentManager.State equipmentManager = new EquipmentManager.State();
  public final UntinkerRequest.State untinkerRequest = new UntinkerRequest.State();
  public final NPCPurchaseRequest.State npcPurchaseRequest = new NPCPurchaseRequest.State();
  public final RumpleManager.State rumpleManager = new RumpleManager.State();
  public final DvorakManager.State dvorakManager = new DvorakManager.State();
  public final ArcadeRequest.State arcadeRequest = new ArcadeRequest.State();
  public final BasementRequest.State basementRequest = new BasementRequest.State();
  public final KoLAdventure.State kolAdventure = new KoLAdventure.State();
  public final IslandManager.State islandManager = new IslandManager.State();
  public final ClanManager.State clanManager = new ClanManager.State();
  public final MonsterManuelManager.State monsterManuelManager = new MonsterManuelManager.State();
  public final MallPurchaseRequest.State mallPurchaseRequest = new MallPurchaseRequest.State();
  public final AdventureQueueDatabase.State adventureQueueDatabase =
      new AdventureQueueDatabase.State();
  public final AdventureSpentDatabase.State adventureSpentDatabase =
      new AdventureSpentDatabase.State();
}
