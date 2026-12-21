package com.sehatscan360.app.ml;

import static org.junit.Assert.*;

import org.junit.Test;

public class QuizzesTest {
    @Test public void bestAndWorstAnswersGiveDifferentLevels() {
        for (String id : new String[]{"stress", "sleep", "diabetes", "heart", "hydration", "posture", "overthink"}) {
            Quizzes.Quiz z = Quizzes.get(id);
            assertEquals(id, id, z.id);
            assertTrue(id, z.questions.size() >= 4);
            int[] best = new int[z.questions.size()], worst = new int[z.questions.size()];
            for (int i = 0; i < worst.length; i++) {
                Quizzes.Q q = z.questions.get(i);
                int bi = 0, bp = Integer.MIN_VALUE;
                for (int k = 0; k < q.points.length; k++) if (q.points[k] > bp) { bp = q.points[k]; bi = k; }
                worst[i] = bi;
                int li = 0, lp = Integer.MAX_VALUE;
                for (int k = 0; k < q.points.length; k++) if (q.points[k] < lp) { lp = q.points[k]; li = k; }
                best[i] = li;
            }
            assertEquals(id, 0, Quizzes.score(z, best).level);
            Quizzes.Result w = Quizzes.score(z, worst);
            assertEquals(id, 2, w.level);
            assertEquals(z.max(), w.score);
            assertFalse(w.tips.isEmpty());
        }
    }

    @Test public void stressExample() {
        Quizzes.Quiz z = Quizzes.get("stress");
        // sometimes, sometimes(reverse), sometimes(reverse), sometimes => 1+3+3+1 = 8 moderate
        assertEquals(1, Quizzes.score(z, new int[]{1, 2, 2, 1}).level);
        assertEquals(8, Quizzes.score(z, new int[]{1, 2, 2, 1}).score);
    }

    @Test public void unknownIdFallsBack() { assertEquals("stress", Quizzes.get("nope").id); }
}
