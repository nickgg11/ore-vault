package com.orevault.orevault.gametest;

import com.orevault.orevault.OreVault;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Every gametest of the mod is registered here, in a source set of its own so none of it ships in the jar.
 * {@code harness/deliberate_failure} stays as manual-only: it proved a failure is reported and fails the run
 * (E1-S2), and setting {@code manualOnly} to false repeats that proof.
 */
@EventBusSubscriber(modid = OreVault.MOD_ID)
public final class GameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final int MAX_TICKS = 20;

    private static final ResourceKey<Consumer<GameTestHelper>> PASSES = function("harness/passes");
    private static final ResourceKey<Consumer<GameTestHelper>> DELIBERATE_FAILURE = function("harness/deliberate_failure");
    private static final ResourceKey<Consumer<GameTestHelper>> LANG_COVERAGE = function("lang/coverage");
    private static final ResourceKey<Consumer<GameTestHelper>> FROZEN_IDS = function("registry/frozen_ids");
    private static final ResourceKey<Consumer<GameTestHelper>> FRAME_PICKAXE_DROP = function("vault/frame_pickaxe_drop");
    private static final ResourceKey<Consumer<GameTestHelper>> FRAME_HAND_NO_DROP = function("vault/frame_hand_no_drop");
    private static final ResourceKey<Consumer<GameTestHelper>> FRAME_RECIPE = function("vault/frame_recipe");
    private static final ResourceKey<Consumer<GameTestHelper>> FRAME_PROPERTIES = function("vault/frame_properties");
    private static final ResourceKey<Consumer<GameTestHelper>> FRAME_CONNECTS = function("vault/frame_connects");
    private static final ResourceKey<Consumer<GameTestHelper>> FRAME_ROUNDED = function("vault/frame_rounded");
    private static final ResourceKey<Consumer<GameTestHelper>> SIGNET_STACK_SIZE = function("vault/signet_stack_size");
    private static final ResourceKey<Consumer<GameTestHelper>> SIGNET_RECIPE = function("vault/signet_recipe");
    private static final ResourceKey<Consumer<GameTestHelper>> TEAM_UNKNOWN = function("team/unknown_is_one");
    private static final ResourceKey<Consumer<GameTestHelper>> TEAM_SOLO = function("team/solo");
    private static final ResourceKey<Consumer<GameTestHelper>> TEAM_PARTY = function("team/party_and_disband");
    private static final ResourceKey<Consumer<GameTestHelper>> DEBUG_GATE = function("debug/gate");
    private static final ResourceKey<Consumer<GameTestHelper>> DEBUG_BREAK = function("debug/break_removes_the_block");
    private static final ResourceKey<Consumer<GameTestHelper>> DEBUG_BREAK_EMPTY = function("debug/break_on_air_fails");
    private static final ResourceKey<Consumer<GameTestHelper>> DEBUG_BREAK_UNLOADED = function("debug/break_loads_the_chunk");
    private static final ResourceKey<Consumer<GameTestHelper>> DEBUG_DIAG_LEVEL = function("debug/diag_reads_the_players_level");
    private static final ResourceKey<Consumer<GameTestHelper>> DEBUG_DIAG = function("debug/diag_prints_the_break_state");

    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_SEALS = function("portal/seals_on_the_last_block");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_SEALS_Z = function("portal/seals_along_z");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_PISTON = function("portal/piston_completes_a_ring");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_FAKE_PLAYER = function("portal/placement_and_press_by_a_player");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_SIGNET_PASSES = function("portal/signet_passes_on_other_blocks");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_OBSTRUCTED = function("portal/obstructed_ring_gets_no_door");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_RESEAL = function("portal/placing_again_seals_an_empty_ring");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_LIVE_GUARD = function("portal/corner_added_later_leaves_a_live_portal");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_CROSSING_SEALED = function("portal/crossing_rings_sealed_by_one_block");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_CROSSING_REFUSED = function("portal/crossing_rings_refuse_the_other_axis");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_SWAP = function("portal/press_on_a_door_swaps_it");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_TIERS = function("portal/lower_signet_refused_higher_upgrades");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_ORPHAN = function("portal/door_with_no_ring_refuses");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_SIDE_DOOR = function("portal/side_break_dissolves_a_door");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_SIDE_PORTAL = function("portal/side_break_dissolves_a_portal");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_CORNER = function("portal/corner_break_leaves_it_standing");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_HOLE_DOOR = function("portal/hole_in_a_door_dissolves_the_rest");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_HOLE_PORTAL = function("portal/hole_in_a_portal_dissolves_the_rest");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_SHARED_SURVIVES = function("portal/shared_bar_survives_one_dissolve");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_SHARED_BOTH = function("portal/breaking_a_shared_bar_dissolves_both");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_WATER = function("portal/water_leaves_a_portal_alone");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_CREATIVE = function("portal/creative_break_refused_unless_sneaking");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_ENTITY = function("portal/only_a_player_starts_a_charge");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_PROPERTIES = function("portal/block_properties");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_NO_LOAD = function("portal/scan_never_loads_a_chunk");
    private static final ResourceKey<Consumer<GameTestHelper>> PORTAL_DISSOLVE_WATER = function("portal/dissolve_lets_water_in");

    private static final ResourceKey<Consumer<GameTestHelper>> TEAM_DATA_CODEC = function("team_data/codec_round_trips");
    private static final ResourceKey<Consumer<GameTestHelper>> TEAM_DATA_STORAGE = function("team_data/write_lands_in_the_servers_storage");
    private static final ResourceKey<Consumer<GameTestHelper>> TEAM_DATA_READ = function("team_data/read_writes_nothing");
    private static final ResourceKey<Consumer<GameTestHelper>> TEAM_DATA_LOGIN = function("team_data/first_login_and_party_join_write_nothing");
    private static final ResourceKey<Consumer<GameTestHelper>> TEAM_DATA_FAKE = function("team_data/fake_player_refused");
    private static final ResourceKey<Consumer<GameTestHelper>> TEAM_DATA_REAL = function("team_data/real_player_written_through");
    private static final ResourceKey<Consumer<GameTestHelper>> TEAM_DATA_DISBAND = function("team_data/disband_sets_disbanded_at");
    private static final ResourceKey<Consumer<GameTestHelper>> TEAM_DATA_DISBAND_EMPTY = function("team_data/disband_with_nothing_writes_nothing");
    private static final ResourceKey<Consumer<GameTestHelper>> TEAM_DATA_DISBAND_FOLDER = function("team_data/disband_with_only_a_folder_is_recorded");
    private static final ResourceKey<Consumer<GameTestHelper>> TEAM_DATA_UNREADABLE = function("team_data/unreadable_file_copied_aside");
    private static final ResourceKey<Consumer<GameTestHelper>> TEAM_DATA_RESONANCE = function("team_data/resonance_added_and_saved");
    private static final ResourceKey<Consumer<GameTestHelper>> WORLDGEN_BASE = function("worldgen/fills_the_base_stack");
    private static final ResourceKey<Consumer<GameTestHelper>> WORLDGEN_EXPANDED = function("worldgen/fills_the_expanded_stack");
    private static final ResourceKey<Consumer<GameTestHelper>> WORLDGEN_ONE_READ = function("worldgen/reads_the_snapshot_once_a_chunk");
    private static final ResourceKey<Consumer<GameTestHelper>> WORLDGEN_VARIANT = function("worldgen/refuses_the_other_variant");
    private static final ResourceKey<Consumer<GameTestHelper>> WORLDGEN_NO_MOBS = function("worldgen/no_mobs_at_for_every_category");
    private static final ResourceKey<Consumer<GameTestHelper>> WORLDGEN_SEED = function("worldgen/seed_from_team_and_chunk");
    private static final ResourceKey<Consumer<GameTestHelper>> WORLDGEN_HEIGHTS = function("worldgen/height_questions");
    private static final ResourceKey<Consumer<GameTestHelper>> WORLDGEN_CODEC = function("worldgen/codec_is_a_unit");
    private static final ResourceKey<Consumer<GameTestHelper>> WORLDGEN_DIMENSION_TYPES = function("worldgen/dimension_types_load");
    private static final ResourceKey<Consumer<GameTestHelper>> WORLDGEN_BIOME = function("worldgen/biome_loads_with_no_spawns");
    private static final ResourceKey<Consumer<GameTestHelper>> WORLDGEN_LAYERS = function("worldgen/layer_files_load");
    private static final ResourceKey<Consumer<GameTestHelper>> TEAM_DATA_FAILED_COPY = function("team_data/failed_copy_leaves_the_file");
    private static final ResourceKey<Consumer<GameTestHelper>> TEAM_DATA_DISBAND_LOST = function("team_data/unrecorded_disband_logs_an_error");
    private static final ResourceKey<Consumer<GameTestHelper>> WORLDGEN_NO_FEATURES = function("worldgen/no_features_and_no_structures");
    private static final ResourceKey<Consumer<GameTestHelper>> WORLDGEN_FIRST_FREE = function("worldgen/first_free_block_from_the_state");
    private static final ResourceKey<Consumer<GameTestHelper>> WORLDGEN_PLAN_WRITTEN = function("worldgen/writes_every_planned_block");
    private static final ResourceKey<Consumer<GameTestHelper>> WORLDGEN_FILLER = function("worldgen/refuses_a_band_that_is_not_one_filler");
    private static final ResourceKey<Consumer<GameTestHelper>> WORLDGEN_OTHER_AIR = function("worldgen/refuses_a_band_of_another_air");
    private static final ResourceKey<Consumer<GameTestHelper>> LIFE_RESTORE_NO_TABLE = function("vault/restore_without_an_ore_table_stops");
    private static final ResourceKey<Consumer<GameTestHelper>> DEBUG_VAULT_CREATE = function("debug/vault_create_then_break_in_it");
    private static final ResourceKey<Consumer<GameTestHelper>> DEBUG_BREAK_RESTORED = function("debug/break_in_a_restored_vault");
    private static final ResourceKey<Consumer<GameTestHelper>> DEBUG_DENSITY_REFUSES = function("debug/density_refuses_a_level_that_is_not_a_vault");
    private static final ResourceKey<Consumer<GameTestHelper>> DEBUG_DENSITY_PLAN = function("debug/density_tallies_what_the_plan_placed");
    private static final ResourceKey<Consumer<GameTestHelper>> DEBUG_TEAM_DUMP = function("debug/team_dump_and_grant");
    private static final ResourceKey<Consumer<GameTestHelper>> DEBUG_TEAM_WIPE = function("debug/team_wipe_resets_progress_and_keeps_the_vault");
    private static final ResourceKey<Consumer<GameTestHelper>> DEBUG_TEAM_GRANT = function("debug/team_grant_pays_every_level");
    private static final ResourceKey<Consumer<GameTestHelper>> DEBUG_GRANT_PARTY = function("debug/team_grant_is_not_scaled");
    private static final ResourceKey<Consumer<GameTestHelper>> DEBUG_GRANT_UNREADABLE = function("debug/team_grant_refuses_an_unreadable_file");
    private static final ResourceKey<Consumer<GameTestHelper>> LIFE_LOGIN = function("vault/login_creates_no_vault");
    private static final ResourceKey<Consumer<GameTestHelper>> LIFE_TICKS = function("vault/created_after_the_first_tick_ticks");
    private static final ResourceKey<Consumer<GameTestHelper>> LIFE_IDEMPOTENT = function("vault/find_or_create_is_idempotent");
    private static final ResourceKey<Consumer<GameTestHelper>> LIFE_DAMAGED = function("vault/damaged_type_file_refuses");
    private static final ResourceKey<Consumer<GameTestHelper>> LIFE_RESTORE_TYPE = function("vault/restore_reads_the_folders_type");
    private static final ResourceKey<Consumer<GameTestHelper>> LIFE_OLD_LAYOUT = function("vault/old_layout_is_archived_and_replaced");
    private static final ResourceKey<Consumer<GameTestHelper>> LIFE_RESTORE_DISBANDED = function("vault/restore_skips_a_disbanded_team");
    private static final ResourceKey<Consumer<GameTestHelper>> LIFE_RESTORE_UNREADABLE = function("vault/restore_keeps_an_unreadable_teams_vault");
    private static final ResourceKey<Consumer<GameTestHelper>> LIFE_ABSENT = function("vault/absent_team_file_is_not_unreadable");
    private static final ResourceKey<Consumer<GameTestHelper>> TRAVEL_SAVED_AFTER = function("travel/return_pos_saved_after_the_teleport");
    private static final ResourceKey<Consumer<GameTestHelper>> TRAVEL_BOUNCED = function("travel/bounced_teleport_keeps_return_pos");
    private static final ResourceKey<Consumer<GameTestHelper>> TRAVEL_HOME = function("travel/home_or_world_spawn");
    private static final ResourceKey<Consumer<GameTestHelper>> TRAVEL_FAKE = function("travel/fake_player_goes_nowhere");
    private static final ResourceKey<Consumer<GameTestHelper>> PLAYER_ROUND_TRIP = function("player/attachment_round_trips");
    private static final ResourceKey<Consumer<GameTestHelper>> PLAYER_NO_IN_VAULT = function("player/tag_without_in_vault_loads");
    private static final ResourceKey<Consumer<GameTestHelper>> PLAYER_DEATH = function("player/attachment_survives_death");
    private static final ResourceKey<Consumer<GameTestHelper>> PLAYER_RESPAWN = function("player/death_inside_clears_in_vault");
    private static final ResourceKey<Consumer<GameTestHelper>> PLAYER_LOGIN_HOME = function("player/login_from_an_unloaded_vault_goes_home");
    private static final ResourceKey<Consumer<GameTestHelper>> PLAYER_LOGIN_OTHER = function("player/login_in_another_teams_vault_goes_home");
    private static final ResourceKey<Consumer<GameTestHelper>> PLAYER_LOGIN_OLD_LAYOUT = function("player/login_under_an_older_layout_goes_home");
    private static final ResourceKey<Consumer<GameTestHelper>> LIFE_RESTORE_NO_FOLDER = function("vault/restore_refuses_a_team_with_no_folder");
    private static final ResourceKey<Consumer<GameTestHelper>> PLAYER_LOGIN_STUCK = function("player/failed_login_move_keeps_in_vault");
    private static final ResourceKey<Consumer<GameTestHelper>> RETURN_BUILT = function("travel/return_portal_built_on_first_entry");
    private static final ResourceKey<Consumer<GameTestHelper>> RETURN_ONE = function("travel/return_portal_one_and_idempotent");
    private static final ResourceKey<Consumer<GameTestHelper>> RETURN_TIERS = function("travel/return_portal_upgrades_never_downgrades");
    private static final ResourceKey<Consumer<GameTestHelper>> RETURN_REBUILT = function("travel/return_portal_rebuilt_after_a_dissolve");
    private static final ResourceKey<Consumer<GameTestHelper>> ARRIVAL_PILLAR = function("travel/arrival_stands_on_a_pillar");
    private static final ResourceKey<Consumer<GameTestHelper>> RETURN_BLOCKED = function("travel/blocked_return_portal_says_so");
    private static final ResourceKey<Consumer<GameTestHelper>> ARRIVAL_TORCH = function("travel/arrival_beside_a_torch_over_a_tunnel");
    private static final ResourceKey<Consumer<GameTestHelper>> ORE_CLASSES = function("ore/classifies_the_eight_vanilla_ores");
    private static final ResourceKey<Consumer<GameTestHelper>> ORE_FEATURES = function("ore/uses_the_right_features");
    private static final ResourceKey<Consumer<GameTestHelper>> ORE_NO_ENTRY = function("ore/non_ores_and_ancient_debris_have_no_entry");
    private static final ResourceKey<Consumer<GameTestHelper>> ORE_TWO_RUNS = function("ore/two_runs_give_the_same_table");
    private static final ResourceKey<Consumer<GameTestHelper>> ORE_PUBLISHED = function("ore/published_at_start_with_both_types_pickers");
    private static final ResourceKey<Consumer<GameTestHelper>> ORB_NON_MEMBER = function("orb/non_member_neither_attracts_nor_collects");
    private static final ResourceKey<Consumer<GameTestHelper>> ORB_MEMBER = function("orb/member_attracts_and_collects");
    private static final ResourceKey<Consumer<GameTestHelper>> ORB_PAYS_NOTHING = function("orb/disbanded_or_teamless_pays_nothing");
    private static final ResourceKey<Consumer<GameTestHelper>> ORB_ROUND_TRIP = function("orb/entity_tag_round_trips");
    private static final ResourceKey<Consumer<GameTestHelper>> ORB_ZERO = function("orb/zero_value_discarded_on_first_tick");
    private static final ResourceKey<Consumer<GameTestHelper>> ORB_DAMAGE = function("orb/nothing_damages_it");
    private static final ResourceKey<Consumer<GameTestHelper>> ORB_MERGE = function("orb/same_team_merge_conserves_value");
    private static final ResourceKey<Consumer<GameTestHelper>> ORB_TYPE = function("orb/type_updates_every_two_ticks");
    private static final ResourceKey<Consumer<GameTestHelper>> DEBUG_ORB_SPAWN = function("debug/orb_spawn_and_refuse_zero");
    private static final ResourceKey<Consumer<GameTestHelper>> DROP_HAND = function("drop/hand_break_pays_by_rarity");
    private static final ResourceKey<Consumer<GameTestHelper>> DROP_XP = function("drop/vanilla_xp_still_drops");
    private static final ResourceKey<Consumer<GameTestHelper>> DROP_MACHINE = function("drop/machine_breaks_pay_nothing");
    private static final ResourceKey<Consumer<GameTestHelper>> DROP_NON_MEMBER = function("drop/non_member_pays_and_records_nothing");
    private static final ResourceKey<Consumer<GameTestHelper>> DROP_CANCELLED = function("drop/cancelled_event_and_stone_pay_nothing");
    private static final ResourceKey<Consumer<GameTestHelper>> DROP_XP_HELPER = function("drop/xp_helper_never_lowers_vanilla");
    private static final ResourceKey<Consumer<GameTestHelper>> LEVEL_UP = function("drop/pickup_across_levels_raises_the_level");
    private static final ResourceKey<Consumer<GameTestHelper>> DROP_PACING = function("drop/pacing_session_counts_hand_breaks_and_pickups");
    /** The orb tests wait 40 ticks for a pull, longer than {@link #MAX_TICKS}. */
    private static final int ORB_MAX_TICKS = 100;

    private GameTests() {
    }

    private static ResourceKey<Consumer<GameTestHelper>> function(String path) {
        return ResourceKey.create(Registries.TEST_FUNCTION, id(path));
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(OreVault.MOD_ID, path);
    }

    /** A test that throws fails with what it threw, so a test around file or reflection calls need not catch. */
    private static Consumer<GameTestHelper> unchecked(ThrowingTest test) {
        return helper -> {
            try {
                test.run(helper);
            } catch (Exception e) {
                helper.fail(Component.literal(e.toString()));
            }
        };
    }

    @FunctionalInterface
    private interface ThrowingTest {
        void run(GameTestHelper helper) throws Exception;
    }

    @SubscribeEvent
    static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry -> {
            registry.register(PASSES, GameTestHelper::succeed);
            registry.register(DELIBERATE_FAILURE, helper -> helper.fail(Component.literal("deliberate failure")));
            registry.register(LANG_COVERAGE, LangCoverage::everyKeyHasAValue);
            registry.register(FROZEN_IDS, FrozenIdsTests::everyIdIsListed);
            registry.register(FRAME_PICKAXE_DROP, VaultFrameTests::dropsItselfToAPickaxe);
            registry.register(FRAME_HAND_NO_DROP, VaultFrameTests::dropsNothingByHand);
            registry.register(FRAME_RECIPE, VaultFrameTests::recipeYieldsExactlyOne);
            registry.register(FRAME_PROPERTIES, VaultFrameTests::hasTheSpecProperties);
            registry.register(FRAME_CONNECTS, VaultFrameTests::connectsOnlyToFrames);
            registry.register(FRAME_ROUNDED, VaultFrameTests::roundedCornerHasItsShapeAndStillDropsItself);
            registry.register(SIGNET_STACK_SIZE, SignetTests::stacksToOne);
            registry.register(SIGNET_RECIPE, SignetTests::recipeTakesIronAndRedstoneSideBySide);
            registry.register(TEAM_UNKNOWN, TeamTests::anUnknownIdIsATeamOfOne);
            registry.register(TEAM_SOLO, TeamTests::aSoloPlayerIsTheirOwnTeam);
            registry.register(TEAM_PARTY, TeamTests::aPartyChangesTheTeamAndItsLastMemberDisbandsIt);
            registry.register(DEBUG_GATE, DebugCommandTests::theRootIsAlwaysThereAndTheSubcommandsAreGated);
            registry.register(DEBUG_BREAK, DebugCommandTests::breakRemovesTheBlockAndSaysSo);
            registry.register(DEBUG_BREAK_EMPTY, DebugCommandTests::breakOnAirFails);
            registry.register(DEBUG_BREAK_UNLOADED, DebugCommandTests::breakLoadsTheChunkItNeeds);
            registry.register(DEBUG_DIAG_LEVEL, DebugCommandTests::diagReadsThePlayersLevelUnderExecuteIn);
            registry.register(DEBUG_DIAG, DebugCommandTests::diagPrintsTheBreakState);
            registry.register(PORTAL_SEALS, PortalTests::sealsOnTheLastBlock);
            registry.register(PORTAL_SEALS_Z, PortalTests::sealsAlongZ);
            registry.register(PORTAL_PISTON, PortalTests::aPistonCompletesARing);
            registry.register(PORTAL_FAKE_PLAYER, PortalTests::placementAndThePressThroughAFakePlayer);
            registry.register(PORTAL_SIGNET_PASSES, PortalTests::aSignetPassesOnOtherBlocks);
            registry.register(PORTAL_OBSTRUCTED, PortalTests::anObstructedRingGetsNoDoor);
            registry.register(PORTAL_RESEAL, PortalTests::placingAFrameAgainSealsAnEmptyRing);
            registry.register(PORTAL_LIVE_GUARD, PortalTests::aCornerAddedLaterLeavesALivePortal);
            registry.register(PORTAL_CROSSING_SEALED, PortalTests::crossingRingsAreSealedByOneBlock);
            registry.register(PORTAL_CROSSING_REFUSED, PortalTests::crossingRingsRefuseTheOtherAxis);
            registry.register(PORTAL_SWAP, PortalTests::aPressOnADoorSwapsItForThePortal);
            registry.register(PORTAL_TIERS, PortalTests::aLowerSignetIsRefusedAndAHigherUpgrades);
            registry.register(PORTAL_ORPHAN, PortalTests::aDoorWithNoRingRefuses);
            registry.register(PORTAL_SIDE_DOOR, PortalTests::aSideBreakDissolvesADoor);
            registry.register(PORTAL_SIDE_PORTAL, PortalTests::aSideBreakDissolvesAPortal);
            registry.register(PORTAL_CORNER, PortalTests::aCornerBreakLeavesItStanding);
            registry.register(PORTAL_HOLE_DOOR, PortalTests::aHoleInADoorDissolvesTheRest);
            registry.register(PORTAL_HOLE_PORTAL, PortalTests::aHoleInAPortalDissolvesTheRest);
            registry.register(PORTAL_SHARED_SURVIVES, PortalTests::aSharedBarSurvivesOnePortalDissolving);
            registry.register(PORTAL_SHARED_BOTH, PortalTests::breakingASharedBarDissolvesBoth);
            registry.register(PORTAL_WATER, PortalTests::waterLeavesAPortalAlone);
            registry.register(PORTAL_CREATIVE, PortalTests::creativeBreakingIsRefusedUnlessSneaking);
            registry.register(PORTAL_ENTITY, PortalTests::onlyAPlayerStartsACharge);
            registry.register(PORTAL_PROPERTIES, PortalTests::theBlocksHaveTheSpecProperties);
            registry.register(PORTAL_NO_LOAD, PortalTests::theScanNeverLoadsAChunk);
            registry.register(PORTAL_DISSOLVE_WATER, PortalTests::aDissolveLetsWaterIn);
            registry.register(TEAM_DATA_CODEC, TeamDataTests::theCodecRoundTrips);
            registry.register(TEAM_DATA_STORAGE, TeamDataTests::aWriteLandsInTheServersStorage);
            registry.register(TEAM_DATA_READ, TeamDataTests::aReadWritesNothing);
            registry.register(TEAM_DATA_LOGIN, unchecked(TeamDataTests::aFirstLoginAndAPartyJoinWriteNothing));
            registry.register(TEAM_DATA_FAKE, TeamDataTests::aFakePlayerIsRefusedBeforeAnythingIsWritten);
            registry.register(TEAM_DATA_REAL, TeamDataTests::aRealPlayerIsWrittenThrough);
            registry.register(TEAM_DATA_DISBAND, unchecked(TeamDataTests::aDisbandSetsDisbandedAtAndSaves));
            registry.register(TEAM_DATA_DISBAND_EMPTY, unchecked(TeamDataTests::aDisbandWithNothingToArchiveWritesNothing));
            registry.register(TEAM_DATA_DISBAND_FOLDER, unchecked(TeamDataTests::aDisbandWithOnlyAVaultFolderIsRecorded));
            registry.register(TEAM_DATA_UNREADABLE, unchecked(TeamDataTests::anUnreadableFileIsCopiedAsideBeforeTheFirstWrite));
            registry.register(TEAM_DATA_RESONANCE, unchecked(TeamDataTests::resonanceIsAddedAndSaved));
            registry.register(WORLDGEN_BASE, WorldgenTests::fillsTheBaseStack);
            registry.register(WORLDGEN_EXPANDED, WorldgenTests::fillsTheExpandedStack);
            registry.register(WORLDGEN_ONE_READ, WorldgenTests::readsTheSnapshotOnceAChunk);
            registry.register(WORLDGEN_VARIANT, WorldgenTests::refusesASnapshotOfTheOtherVariant);
            registry.register(WORLDGEN_NO_MOBS, WorldgenTests::anyBiomesSpawnsAreRefused);
            registry.register(WORLDGEN_SEED, WorldgenTests::theSeedComesFromTheTeamAndTheChunk);
            registry.register(WORLDGEN_HEIGHTS, WorldgenTests::answersTheHeightQuestions);
            registry.register(WORLDGEN_CODEC, unchecked(WorldgenTests::theCodecIsAUnitOfTheGenerator));
            registry.register(WORLDGEN_DIMENSION_TYPES, WorldgenTests::theDimensionTypesLoadWithTheHeightsInJava);
            registry.register(WORLDGEN_BIOME, WorldgenTests::theBiomeLoadsWithNoSpawnsAndInNoBroadTag);
            registry.register(WORLDGEN_LAYERS, WorldgenTests::theLayerFilesLoadFromTheDataPack);
            registry.register(TEAM_DATA_FAILED_COPY, unchecked(TeamDataTests::aFailedCopyLeavesTheFileAndTheNextWriteCopies));
            registry.register(TEAM_DATA_DISBAND_LOST, unchecked(TeamDataTests::aDisbandThatCouldNotBeRecordedLogsAnError));
            registry.register(WORLDGEN_NO_FEATURES, WorldgenTests::placesNoFeaturesAndNoStructures);
            registry.register(WORLDGEN_FIRST_FREE, WorldgenTests::theFirstFreeBlockComesFromTheResolvedState);
            registry.register(WORLDGEN_PLAN_WRITTEN, WorldgenTests::writesEveryPlannedBlock);
            registry.register(WORLDGEN_FILLER, WorldgenTests::refusesABandThatIsNotOneFiller);
            registry.register(WORLDGEN_OTHER_AIR, WorldgenTests::refusesABandOfAnotherAir);
            registry.register(LIFE_RESTORE_NO_TABLE, unchecked(VaultLifecycleTests::restoreWithoutAnOreTableStops));
            registry.register(DEBUG_VAULT_CREATE, DebugCommandTests::vaultCreateMakesAVaultTheBreakWorksIn);
            registry.register(DEBUG_BREAK_RESTORED, unchecked(DebugCommandTests::breakWorksInARestoredVault));
            registry.register(DEBUG_DENSITY_REFUSES, DebugCommandTests::densityRefusesALevelThatIsNotAVault);
            registry.register(DEBUG_DENSITY_PLAN, DebugCommandTests::densityTalliesWhatThePlanPlaced);
            registry.register(DEBUG_TEAM_DUMP, DebugCommandTests::teamDumpAndGrant);
            registry.register(DEBUG_TEAM_WIPE, DebugCommandTests::teamWipeResetsProgressAndKeepsTheVault);
            registry.register(DEBUG_TEAM_GRANT, DebugCommandTests::teamGrantPaysEveryLevelAndLevelStopsOnTheThreshold);
            registry.register(DEBUG_GRANT_PARTY, unchecked(DebugCommandTests::teamGrantIsNotScaledByTeamSize));
            registry.register(DEBUG_GRANT_UNREADABLE, unchecked(DebugCommandTests::teamGrantRefusesAnUnreadableFile));
            registry.register(LIFE_LOGIN, VaultLifecycleTests::aLoginCreatesNoVault);
            registry.register(LIFE_TICKS, VaultLifecycleTests::aVaultCreatedAfterTheFirstTickTicks);
            registry.register(LIFE_IDEMPOTENT, VaultLifecycleTests::findOrCreateIsIdempotentAndWritesOnlyTheTypeFile);
            registry.register(LIFE_DAMAGED, unchecked(VaultLifecycleTests::aDamagedTypeFileRefusesTheVault));
            registry.register(LIFE_RESTORE_TYPE, unchecked(VaultLifecycleTests::restoreReadsTheTypeFromTheFolder));
            registry.register(LIFE_OLD_LAYOUT, unchecked(VaultLifecycleTests::aFolderOfTheOldLayoutIsArchivedAndReplaced));
            registry.register(LIFE_RESTORE_DISBANDED, unchecked(VaultLifecycleTests::restoreSkipsADisbandedTeam));
            registry.register(LIFE_RESTORE_UNREADABLE, unchecked(VaultLifecycleTests::restoreKeepsTheVaultOfAnUnreadableTeam));
            registry.register(LIFE_ABSENT, VaultLifecycleTests::anAbsentTeamFileIsNotUnreadable);
            registry.register(TRAVEL_SAVED_AFTER, VaultLifecycleTests::theReturnPositionIsSavedAfterTheTeleport);
            registry.register(TRAVEL_BOUNCED, VaultLifecycleTests::aBouncedTeleportKeepsTheOldReturnPosition);
            registry.register(TRAVEL_HOME, VaultLifecycleTests::homeIsTheReturnPositionOrWorldSpawn);
            registry.register(TRAVEL_FAKE, VaultLifecycleTests::aFakePlayerGoesNowhere);
            registry.register(PLAYER_ROUND_TRIP, VaultLifecycleTests::theAttachmentRoundTripsThroughTheEntitySave);
            registry.register(PLAYER_NO_IN_VAULT, VaultLifecycleTests::aTagWithoutInVaultLoads);
            registry.register(PLAYER_DEATH, VaultLifecycleTests::theAttachmentSurvivesDeath);
            registry.register(PLAYER_RESPAWN, VaultLifecycleTests::aDeathInsideClearsInVaultAtRespawn);
            registry.register(PLAYER_LOGIN_HOME, VaultLifecycleTests::aLoginRecordedInAVaultThatDidNotLoadGoesHome);
            registry.register(PLAYER_LOGIN_OTHER, VaultLifecycleTests::aLoginInsideAnotherTeamsVaultGoesHome);
            registry.register(PLAYER_LOGIN_OLD_LAYOUT, VaultLifecycleTests::aLoginRecordedUnderAnOlderLayoutGoesHomeFromTheFreshVault);
            registry.register(LIFE_RESTORE_NO_FOLDER, VaultLifecycleTests::restoreRefusesATeamWithNoFolder);
            registry.register(PLAYER_LOGIN_STUCK, VaultLifecycleTests::aLoginMoveThatFailsKeepsInVault);
            registry.register(RETURN_BUILT, ReturnPortalTests::builtOnTheFirstEntry);
            registry.register(RETURN_ONE, ReturnPortalTests::oneAndIdempotent);
            registry.register(RETURN_TIERS, ReturnPortalTests::upgradesAndNeverDowngrades);
            registry.register(RETURN_REBUILT, ReturnPortalTests::rebuiltAfterADissolve);
            registry.register(ARRIVAL_PILLAR, ReturnPortalTests::arrivalStandsOnAPillarOverTheAnchor);
            registry.register(RETURN_BLOCKED, ReturnPortalTests::aBlockedReturnPortalSaysSo);
            registry.register(ARRIVAL_TORCH, ReturnPortalTests::arrivalStandsBesideATorchOverATunnel);
            registry.register(ORE_CLASSES, OreClassifierTests::classifiesTheEightVanillaOres);
            registry.register(ORE_FEATURES, OreClassifierTests::usesTheRightFeatures);
            registry.register(ORE_NO_ENTRY, OreClassifierTests::nonOresAndAncientDebrisHaveNoEntry);
            registry.register(ORE_TWO_RUNS, OreClassifierTests::twoRunsGiveTheSameTable);
            registry.register(ORE_PUBLISHED, OreClassifierTests::publishedAtStartWithBothTypesPickers);
            registry.register(ORB_NON_MEMBER, OrbTests::aNonMemberNeitherAttractsNorCollects);
            registry.register(ORB_MEMBER, OrbTests::aMemberAttractsAndCollects);
            registry.register(ORB_PAYS_NOTHING, OrbTests::aDisbandedOrTeamlessOrbPaysNothing);
            registry.register(ORB_ROUND_TRIP, OrbTests::theEntityTagRoundTrips);
            registry.register(ORB_ZERO, OrbTests::aZeroValueOrbIsDiscardedOnItsFirstTick);
            registry.register(ORB_DAMAGE, OrbTests::nothingDamagesIt);
            registry.register(ORB_MERGE, OrbTests::sameTeamOrbsMergeAndConserveValue);
            registry.register(ORB_TYPE, OrbTests::theTypeUpdatesEveryTwoTicks);
            registry.register(DEBUG_ORB_SPAWN, DebugCommandTests::orbSpawnSpawnsTheValueAndRefusesZero);
            registry.register(DROP_HAND, DropTests::aHandBreakPaysByRarity);
            registry.register(DROP_XP, DropTests::vanillaXpStillDrops);
            registry.register(DROP_MACHINE, DropTests::machineBreaksPayNothing);
            registry.register(DROP_NON_MEMBER, DropTests::aNonMemberPaysAndRecordsNothing);
            registry.register(DROP_CANCELLED, DropTests::aCancelledEventAndStonePayNothing);
            registry.register(DROP_XP_HELPER, DropTests::theXpHelperNeverLowersVanilla);
            registry.register(DROP_PACING, DropTests::aPacingSessionCountsHandBreaksAndPickups);
            registry.register(LEVEL_UP, DropTests::aPickupAcrossSeveralLevelsRaisesTheLevelAndKeepsThePool);
        });
    }

    @SubscribeEvent
    static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(id("default"));
        for (ResourceKey<Consumer<GameTestHelper>> test : List.of(
                PASSES, LANG_COVERAGE, FRAME_PICKAXE_DROP, FRAME_HAND_NO_DROP, FRAME_RECIPE, FRAME_PROPERTIES,
                FRAME_CONNECTS, FRAME_ROUNDED, SIGNET_RECIPE, SIGNET_STACK_SIZE, TEAM_UNKNOWN, TEAM_SOLO, TEAM_PARTY,
                DEBUG_GATE, DEBUG_BREAK, DEBUG_BREAK_EMPTY, DEBUG_BREAK_UNLOADED, DEBUG_DIAG, DEBUG_DIAG_LEVEL,
                PORTAL_SEALS, PORTAL_SEALS_Z, PORTAL_PISTON, PORTAL_FAKE_PLAYER, PORTAL_SIGNET_PASSES,
                PORTAL_OBSTRUCTED, PORTAL_RESEAL, PORTAL_LIVE_GUARD, PORTAL_CROSSING_SEALED,
                PORTAL_CROSSING_REFUSED, PORTAL_SWAP, PORTAL_TIERS, PORTAL_ORPHAN, PORTAL_SIDE_DOOR,
                PORTAL_SIDE_PORTAL, PORTAL_CORNER, PORTAL_HOLE_DOOR, PORTAL_HOLE_PORTAL,
                PORTAL_SHARED_SURVIVES, PORTAL_SHARED_BOTH, PORTAL_WATER, PORTAL_CREATIVE, PORTAL_ENTITY,
                PORTAL_PROPERTIES, PORTAL_NO_LOAD, PORTAL_DISSOLVE_WATER,
                TEAM_DATA_CODEC, TEAM_DATA_STORAGE, TEAM_DATA_READ, TEAM_DATA_LOGIN, TEAM_DATA_FAKE,
                TEAM_DATA_REAL, TEAM_DATA_DISBAND, TEAM_DATA_DISBAND_EMPTY, TEAM_DATA_DISBAND_FOLDER,
                TEAM_DATA_UNREADABLE, WORLDGEN_BASE, WORLDGEN_EXPANDED, WORLDGEN_ONE_READ, WORLDGEN_VARIANT,
                WORLDGEN_NO_MOBS, WORLDGEN_SEED, WORLDGEN_HEIGHTS, WORLDGEN_CODEC, WORLDGEN_DIMENSION_TYPES,
                WORLDGEN_BIOME, WORLDGEN_LAYERS, TEAM_DATA_FAILED_COPY,
                TEAM_DATA_DISBAND_LOST, WORLDGEN_NO_FEATURES, WORLDGEN_FIRST_FREE, WORLDGEN_PLAN_WRITTEN, WORLDGEN_FILLER,
                WORLDGEN_OTHER_AIR, LIFE_RESTORE_NO_TABLE,
                DEBUG_VAULT_CREATE, DEBUG_BREAK_RESTORED, LIFE_LOGIN, LIFE_TICKS, LIFE_IDEMPOTENT, LIFE_DAMAGED,
                LIFE_RESTORE_TYPE, LIFE_OLD_LAYOUT, LIFE_RESTORE_DISBANDED, LIFE_RESTORE_UNREADABLE, LIFE_ABSENT, TRAVEL_SAVED_AFTER,
                TRAVEL_BOUNCED, TRAVEL_HOME, TRAVEL_FAKE, PLAYER_ROUND_TRIP, PLAYER_NO_IN_VAULT, PLAYER_DEATH,
                PLAYER_RESPAWN, PLAYER_LOGIN_HOME, PLAYER_LOGIN_OTHER, PLAYER_LOGIN_OLD_LAYOUT, LIFE_RESTORE_NO_FOLDER, PLAYER_LOGIN_STUCK,
                RETURN_BUILT, RETURN_ONE, RETURN_TIERS, RETURN_REBUILT, ARRIVAL_PILLAR, RETURN_BLOCKED, ARRIVAL_TORCH,
                FROZEN_IDS, ORE_CLASSES, ORE_FEATURES, ORE_NO_ENTRY, ORE_TWO_RUNS, ORE_PUBLISHED, DEBUG_DENSITY_REFUSES,
                DEBUG_DENSITY_PLAN, TEAM_DATA_RESONANCE, DEBUG_TEAM_DUMP, ORB_PAYS_NOTHING, ORB_ROUND_TRIP, ORB_ZERO,
                ORB_DAMAGE, ORB_TYPE, DEBUG_ORB_SPAWN, DROP_HAND, DROP_XP, DROP_MACHINE, DROP_NON_MEMBER, DROP_CANCELLED,
                DROP_XP_HELPER, DEBUG_TEAM_WIPE, DEBUG_TEAM_GRANT, DEBUG_GRANT_PARTY,
                DEBUG_GRANT_UNREADABLE, DROP_PACING, LEVEL_UP)) {
            event.registerTest(test.identifier(), new FunctionGameTestInstance(test, data(environment, false)));
        }
        for (ResourceKey<Consumer<GameTestHelper>> test : List.of(ORB_NON_MEMBER, ORB_MEMBER, ORB_MERGE)) {
            event.registerTest(test.identifier(),
                    new FunctionGameTestInstance(test, data(environment, false, ORB_MAX_TICKS)));
        }
        event.registerTest(DELIBERATE_FAILURE.identifier(),
                new FunctionGameTestInstance(DELIBERATE_FAILURE, data(environment, true)));
    }

    private static TestData<Holder<TestEnvironmentDefinition<?>>> data(
            Holder<TestEnvironmentDefinition<?>> environment, boolean manualOnly) {
        return data(environment, manualOnly, MAX_TICKS);
    }

    private static TestData<Holder<TestEnvironmentDefinition<?>>> data(
            Holder<TestEnvironmentDefinition<?>> environment, boolean manualOnly, int maxTicks) {
        return new TestData<>(environment, EMPTY_STRUCTURE, maxTicks, 0, true, Rotation.NONE, manualOnly, 1, 1, false, 0);
    }
}
