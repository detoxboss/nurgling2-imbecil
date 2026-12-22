package nurgling;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Config-key union after the 2026-11-14 upstream sync. (The 75% Auto-drink default itself is not
 * asserted here: constructing NConfig loads font resources the test classpath does not have.)
 */
class NConfigSyncKeysTest {

    @Test
    void keyUnionIsComplete() {
        Set<String> names = new HashSet<>();
        for (NConfig.Key k : NConfig.Key.values())
            names.add(k.name());
        assertEquals(NConfig.Key.values().length, names.size());
        // 363 at the 2026-11-14 merge base (see history above) + the 2026-12-22 sync's union: 318
        // keys shared by both sides at that cycle's merge base, +43 upstream-only keys (Bard,
        // Commander layout/quickbar, navigation map v3/fast pathfinder, cart hauling, horseback,
        // leveling planner, remembered ground, relief map, mine support radius, and others), +45
        // fork-only keys (Combat Reactor, equipment bonuses/durability/spice marks, FocusGuard,
        // Land Survey overhaul and terrain constraints, and the rest already covered above) = 406.
        // Verified by independently diffing each side's enum constant set against the shared merge
        // base: 318/361/363 respectively, zero keys added independently by both sides under the
        // same name, so the union is a plain sum with no collision to reconcile.
        assertEquals(406, names.size());
        for (String fork : new String[] {"gobInstanceConf", "kinGroupLabels", "villageGroupLabels",
                "lpassistantbotprop", "autoDrinkThreshold", "showPlayerCoords", "stackSizeLearning",
                "combatReactorEnabled", "combatReactorDefenseThreshold", "equipBonusesExpanded",
                "showDurabilityBars", "showSpiceMarks", "keyboardFocusGuard", "rememberInvListFilters",
                "shoretracerprop"})
            assertTrue(names.contains(fork), "fork key lost: " + fork);
        for (String up : new String[] {"drinkerprop", "gridDiagonals", "gridDiagonalColor",
                "craftUseStorage", "roadTags", "tunnelingBot", "decoupledRender",
                "mapClaimsShown", "showThingwallLinks", "botFavourites"})
            assertTrue(names.contains(up), "upstream key missing: " + up);
    }
}
