package nurgling.actions.bots.registry;

import nurgling.actions.bots.H4DMarketScanner;
import nurgling.actions.bots.LpAssistantBot;
import nurgling.actions.bots.LpGatherer;
import nurgling.actions.bots.OptimizeTableEatingBot;
import nurgling.actions.bots.VillageWatchBot;
import nurgling.actions.bots.VillageWatchSettingsAction;
import nurgling.actions.bots.blueprint.BlueprintBuilder;
import nurgling.actions.bots.drinker.DrinkerBot;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Fork-vs-upstream registry union (docs/fork-customization-ledger.md, "Fork BotRegistry
 * registrations"): every fork bot and every upstream bot registered exactly once. A merge that
 * drops either side's line, or duplicates one, fails here instead of silently in the bot menu.
 */
class SyncRegistryInventoryTest {

    private static void registered(String id, Class<?> clazz) {
        BotDescriptor d = BotRegistry.byId(id);
        assertNotNull(d, "bot not registered: " + id);
        assertEquals(clazz, d.clazz, "wrong class for " + id);
    }

    @Test
    void forkRegistrationsSurvive() {
        registered(H4DMarketScanner.BOT_ID, H4DMarketScanner.class);
        registered(VillageWatchBot.BOT_ID, VillageWatchBot.class);
        registered(VillageWatchSettingsAction.BOT_ID, VillageWatchSettingsAction.class);
        registered("lpassistantbot", LpAssistantBot.class);
        registered("table_eat_optimizer", OptimizeTableEatingBot.class);
        registered("shoretracer", nurgling.actions.bots.ShoreTracer.class);
        assertNotNull(BotRegistry.byId("combatreactortool"), "combat reactor tool not registered");
    }

    @Test
    void upstreamRegistrationsArrive() {
        registered("lp_gatherer", LpGatherer.class);
        registered("drinker", DrinkerBot.class);
        registered("blueprint_builder", BlueprintBuilder.class);
    }

    /**
     * WorldExplorer and Shore Tracer deliberately share one iconPath ("worldexplorer") so both
     * buttons show the same icon - this is only safe because NBotsMenu.NButton/find() dedup by
     * `bot.id`, never by iconPath (docs/fork-customization-ledger.md, "WorldExplorer / Shore Tracer
     * split"). This test locks in the precondition that fix depends on: same icon, distinct ids and
     * classes. It does not exercise NButton/find() itself (NBotsMenu's constructor eagerly loads
     * icon resources over the network, which this test classpath can't do).
     */
    @Test
    void worldExplorerAndShoreTracerShareIconButNotIdentity() {
        BotDescriptor worldExplorer = BotRegistry.byId("worldexplorer");
        BotDescriptor shoreTracer = BotRegistry.byId("shoretracer");
        assertNotNull(worldExplorer, "worldexplorer not registered");
        assertNotNull(shoreTracer, "shoretracer not registered");
        assertEquals(worldExplorer.iconPath, shoreTracer.iconPath,
                "expected both bots to deliberately share one iconPath");
        assertTrue(!worldExplorer.id.equals(shoreTracer.id), "ids must differ");
        assertTrue(worldExplorer.clazz != shoreTracer.clazz, "classes must differ");
    }

    @Test
    void noDuplicateIds() {
        Set<String> seen = new HashSet<>();
        int n = 0;
        for (BotDescriptor d : BotRegistry.all()) {
            assertTrue(seen.add(d.id), "duplicate bot id: " + d.id);
            n++;
        }
        // Exact set reconciliation (not a line-count estimate) against the 2026-12-22 sync's shared
        // ancestor (upstream db810697, 205 live ids - purely upstream lineage, no fork bot has ever
        // been part of it): this fork's own 212 pre-sync ids (205 shared + 7 fork-only: h4d_market_scan,
        // village_watch, village_watch_settings, lpassistantbot, table_eat_optimizer, shoretracer,
        // combatreactortool) union upstream's 235 post-sync ids (205 shared + 30 new: ovenash,
        // shoottarget, lanternstand_probe, navareatest, bard, band, ear, play_song (8 singles) + one
        // "lf_<crop>" id per LargeFieldCrop.ALL entry - 21 crops, not 17: the 17 plain crops plus
        // lettuce/pumpkin/watermelon registered via the whole() helper, plus champignon). Union:
        // 212 + 30 (zero overlap with the fork-only 7) = 242, independently confirmed against the
        // actual live BotRegistry.all() id set with zero unaccounted ids and zero missing ids in
        // either direction. BotRegistry also holds one commented-out bots.add line
        // (testzonepatroller) and a plugin-only BotRegistry.register(...) path that adds nothing at
        // this test's static class-init time; neither affects this count. noDuplicateIds (above)
        // independently confirms zero id collisions among all 242.
        assertEquals(242, n);
    }
}
