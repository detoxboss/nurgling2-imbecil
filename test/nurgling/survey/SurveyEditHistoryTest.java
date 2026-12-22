package nurgling.survey;

import haven.Area;
import haven.Coord;
import haven.res.ui.surv.Data;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exercises {@link SurveyEditHistory} against a synthetic {@link Data} grid, independent of
 * {@code LandSurvey} (which cannot be unit-tested -- it needs a live {@code MapView}/{@code
 * GameUI}). This is also the regression-coverage vehicle for the 2026-12-22 sync's leveling-plan
 * integration: {@code LandSurvey.applyplan()} was changed to push through the same {@code
 * commit(float[] before)} helper {@code initsurf()}/{@code initplane()} already use, i.e. a single
 * whole-array push covering every vertex, exactly like the pushes this test drives directly.
 */
class SurveyEditHistoryTest {
    private static Data data(int w, int h, float gran) {
        return new Data(Area.corni(Coord.z, new Coord(w, h)), gran);
    }

    private static int[] allIdx(Data d) {
        int[] idx = new int[d.wz.length];
        for (int i = 0; i < idx.length; i++) idx[i] = i;
        return idx;
    }

    @Test
    void wholeArrayPushThenUndoRestoresWzAndDz() {
        Data d = data(2, 2, 1f);
        for (int i = 0; i < d.wz.length; i++) { d.wz[i] = 5; d.dz[i] = 5; }
        float[] before = d.wz.clone();

        // Simulate commit(): set every vertex to a new height (as applyplan()/initsurf()/
        // initplane() all do), then push the whole-array edit.
        for (int i = 0; i < d.wz.length; i++) { d.wz[i] = 12; d.dz[i] = 12; }
        SurveyEditHistory h = new SurveyEditHistory();
        h.push(allIdx(d), before, d.wz.clone());

        assertTrue(h.canUndo());
        assertFalse(h.canRedo());

        assertTrue(h.undo(d));
        for (float v : d.wz) assertEquals(5f, v);
        // SurveyEditHistory.undo() only touches wz; LandSurvey.undo() calls data.dupdate()
        // immediately after to resync dz from wz for the whole array -- do that here too, since
        // that resync is what actually keeps wz/dz synchronized after an undo.
        d.dupdate();
        for (int v : d.dz) assertEquals(5, v);

        assertFalse(h.canUndo());
        assertTrue(h.canRedo());
    }

    @Test
    void redoReappliesTheSameWholeArrayEdit() {
        Data d = data(2, 2, 1f);
        for (int i = 0; i < d.wz.length; i++) { d.wz[i] = 5; d.dz[i] = 5; }
        float[] before = d.wz.clone();
        for (int i = 0; i < d.wz.length; i++) { d.wz[i] = 12; d.dz[i] = 12; }
        SurveyEditHistory h = new SurveyEditHistory();
        h.push(allIdx(d), before, d.wz.clone());

        h.undo(d);
        d.dupdate();

        assertTrue(h.redo(d));
        for (float v : d.wz) assertEquals(12f, v);
        d.dupdate();
        for (int v : d.dz) assertEquals(12, v);
        assertTrue(h.canUndo());
        assertFalse(h.canRedo());
    }

    /**
     * Re-applying a plan whose targets already match the committed shape (checkplan()'s own
     * "already applied" check, shown to the player as a checkmark on the Apply Plan button) must
     * not create a spurious undo entry -- push() is a no-op when every index's before == after.
     */
    @Test
    void reapplyingAnAlreadyAppliedWholeArrayEditIsANoOp() {
        Data d = data(2, 2, 1f);
        for (int i = 0; i < d.wz.length; i++) { d.wz[i] = 9; d.dz[i] = 9; }
        SurveyEditHistory h = new SurveyEditHistory();

        float[] before = d.wz.clone();
        // No mutation: this is the "plan already applied" case -- targets already equal current.
        h.push(allIdx(d), before, d.wz.clone());

        assertFalse(h.canUndo(), "no-op edit must not be recorded");
    }

    /** One push produces exactly one undo entry covering every vertex, not one per vertex. */
    @Test
    void wholeArrayEditIsOneCoherentHistoryEntry() {
        Data d = data(3, 3, 1f);
        for (int i = 0; i < d.wz.length; i++) { d.wz[i] = 1; d.dz[i] = 1; }
        float[] before = d.wz.clone();
        for (int i = 0; i < d.wz.length; i++) { d.wz[i] = 1 + i; d.dz[i] = 1 + i; }
        SurveyEditHistory h = new SurveyEditHistory();
        h.push(allIdx(d), before, d.wz.clone());

        assertTrue(h.undo(d));
        for (float v : d.wz) assertEquals(1f, v, "one undo must revert every vertex the plan touched");
        // A second undo must find nothing left (not "one more vertex of the same edit").
        assertFalse(h.undo(d));
    }

    /** External (server-authored) data that disagrees with the last local edit drops the whole history. */
    @Test
    void externalDataMismatchDropsHistory() {
        Data d = data(2, 2, 1f);
        for (int i = 0; i < d.wz.length; i++) { d.wz[i] = 5; d.dz[i] = 5; }
        float[] before = d.wz.clone();
        for (int i = 0; i < d.wz.length; i++) d.wz[i] = 12;
        SurveyEditHistory h = new SurveyEditHistory();
        h.push(allIdx(d), before, d.wz.clone());
        assertTrue(h.canUndo());

        float[] preDecode = d.wz.clone();
        float[] postDecode = preDecode.clone();
        postDecode[0] = 99; // someone/something else's change, not ours
        h.onExternalData(preDecode, postDecode);

        assertFalse(h.canUndo(), "a mismatching external update must drop stale local history");
    }
}
