package haven;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Exercises the native (server-driven) inventory sort/compaction request path added to
 * {@link Inventory} by the December 2026 upstream sync, and the narrow integration point
 * ({@link Inventory#requestCompactMenu}) added so {@code nurgling.NInventory}'s header button
 * can reach the same mechanism a Shift+Right-click does.
 *
 * <p>No live UI/session/server is used, and this deliberately never lets {@code compactmenu()}
 * actually build a visible {@code SListMenu} (that needs a real widget tree/{@code ui}, which
 * this harness has none of) - every case here keeps {@code orders} either {@code null} or empty
 * specifically so the private open-a-menu branch is never reached. This only verifies the
 * client-side decode/dispatch logic, never server behavior - the order identifiers themselves,
 * and whether a given container actually offers any, are the server's call and are not asserted
 * here as universal facts.
 */
class InventoryCompactTest {
    private static Inventory inv() {
        try {
            return new Inventory(Coord.of(4, 4));
        } catch(LinkageError e) {
            Assumptions.abort("Inventory's static init needs resources not on the test classpath: " + e);
            return null; // unreachable
        }
    }

    /** uimsg("orders", ...) decodes id/label pairs and sorts them by label, as compactmenu's SListMenu expects. */
    @Test
    void ordersMessageDecodesAndSortsByLabel() {
        Inventory iv = inv();
        iv.uimsg("orders", "qty", "By Quality", "typ", "By Type");
        assertNotNull(iv.orders);
        assertEquals(2, iv.orders.size());
        assertEquals("By Quality", iv.orders.get(0).b);
        assertEquals("By Type", iv.orders.get(1).b);
        assertEquals("qty", iv.orders.get(0).a);
    }

    @Test
    void ordersMessageSortsRegardlessOfArrivalOrder() {
        Inventory iv = inv();
        iv.uimsg("orders", "typ", "By Type", "qty", "By Quality");
        assertEquals("By Quality", iv.orders.get(0).b, "must be sorted by label, not arrival order");
        assertEquals("By Type", iv.orders.get(1).b);
    }

    /** An empty orders list (server has nothing to offer for this container) must not throw, and must not
     *  attempt to open a menu - compactmenu()'s own emptiness guard is what's under test here. */
    @Test
    void emptyOrdersListIsHandledGracefully() {
        Inventory iv = inv();
        iv.uimsg("orders"); // zero pairs
        assertNotNull(iv.orders);
        assertTrue(iv.orders.isEmpty());
        assertDoesNotThrow(() -> iv.requestCompactMenu(Coord.z));
    }

    /** First request, orders not yet known: must ask the server and remember where to open the menu once
     *  it answers, not assume completion or synthesize a result. */
    @Test
    void firstRequestWithNoKnownOrdersAsksTheServerOnce() {
        RequestCounter iv = new RequestCounter();
        iv.requestCompactMenu(Coord.of(5, 5));
        assertEquals(1, iv.compactRequests, "must send exactly one compact request, not assume completion");
        // Once orders arrive, the deferred-open branch must fire without a second server round-trip
        // (ccc itself is private to Inventory; this exercises the same field through its real effect).
        iv.uimsg("orders"); // empty answer - safe to let compactmenu() run for real, it no-ops
        assertEquals(1, iv.compactRequests, "receiving the (empty) answer must not trigger another request");
    }

    /** Subclass that counts without touching real network/menu machinery, isolating pure dispatch logic. */
    private static class RequestCounter extends Inventory {
        int compactRequests = 0;

        RequestCounter() { super(Coord.of(4, 4)); }

        @Override
        public void wdgmsg(String msg, Object... args) {
            if(msg.equals("compact") && args.length == 0)
                compactRequests++;
            else
                super.wdgmsg(msg, args);
        }
    }
}
