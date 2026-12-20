package com.airtribe.library.recommendation;

import com.airtribe.library.TestLibrary;
import com.airtribe.library.exception.ValidationException;
import com.airtribe.library.model.Genre;
import com.airtribe.library.model.Loan;
import com.airtribe.library.model.MembershipType;
import com.airtribe.library.model.Patron;
import com.airtribe.library.service.RecommendationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;

import static com.airtribe.library.TestLibrary.CLEAN_CODE;
import static com.airtribe.library.TestLibrary.DUNE;
import static com.airtribe.library.TestLibrary.FELLOWSHIP;
import static com.airtribe.library.TestLibrary.FOUNDATION;
import static com.airtribe.library.TestLibrary.HOBBIT;
import static com.airtribe.library.TestLibrary.MARTIAN;
import static com.airtribe.library.TestLibrary.ORIENT_EXPRESS;
import static com.airtribe.library.TestLibrary.TWO_TOWERS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Catalogue: Dune, Foundation, The Martian (science fiction); The Hobbit, Fellowship, Two Towers
 * (fantasy, all Tolkien); Clean Code (technology); Orient Express (mystery).
 * Asha (prefers fantasy) borrowed The Hobbit and Dune. Karan borrowed Dune and Foundation.
 * Meera borrowed Dune, Foundation and Clean Code.
 */
class RecommendationTest {

    private final TestLibrary t = new TestLibrary();
    private final RecommendationService service = t.lib.recommendations();
    private Patron asha;
    private Patron newcomer;

    @BeforeEach
    void history() {
        t.book(DUNE, "Dune", "Frank Herbert", Genre.SCIENCE_FICTION, t.central, 3);
        t.book(FOUNDATION, "Foundation", "Isaac Asimov", Genre.SCIENCE_FICTION, t.central, 2);
        t.book(MARTIAN, "The Martian", "Andy Weir", Genre.SCIENCE_FICTION, t.central, 1);
        t.book(HOBBIT, "The Hobbit", "J.R.R. Tolkien", Genre.FANTASY, t.central, 1);
        t.book(FELLOWSHIP, "The Fellowship of the Ring", "J.R.R. Tolkien", Genre.FANTASY, t.central, 1);
        t.book(TWO_TOWERS, "The Two Towers", "J.R.R. Tolkien", Genre.FANTASY, t.central, 0);
        t.book(CLEAN_CODE, "Clean Code", "Robert C. Martin", Genre.TECHNOLOGY, t.central, 1);
        t.book(ORIENT_EXPRESS, "Murder on the Orient Express", "Agatha Christie", Genre.MYSTERY, t.central, 1);

        asha = t.lib.patrons().register(MembershipType.STUDENT, "Asha Rao", "asha@example.com", null,
                EnumSet.of(Genre.FANTASY));
        Patron karan = t.student("Karan Singh");
        Patron meera = t.standard("Meera Iyer");
        newcomer = t.standard("New Reader");
        borrowAndReturn(asha, HOBBIT, DUNE);
        borrowAndReturn(karan, DUNE, FOUNDATION);
        borrowAndReturn(meera, DUNE, FOUNDATION, CLEAN_CODE);
    }

    @Test
    void neverRecommendsABookThePatronAlreadyBorrowed() {
        for (RecommendationType type : RecommendationType.values()) {
            List<String> titles = titles(service.recommend(asha.getId(), type, 10));
            assertFalse(titles.contains("Dune"), type.name());
            assertFalse(titles.contains("The Hobbit"), type.name());
        }
    }

    @Test
    void genreStrategyWeighsPreferencesAboveSingleBorrows() {
        List<Recommendation> result = service.recommend(asha.getId(), RecommendationType.GENRE, 10);
        // Fantasy: 1 borrowed + 2 preferred = 3; science fiction: 1 borrowed = 1
        assertEquals(List.of("The Fellowship of the Ring", "The Two Towers", "Foundation", "The Martian"), titles(result));
        assertEquals(3.0, result.get(0).score());
        assertEquals("You borrowed 1 Fantasy book and Fantasy is a preferred genre", result.get(0).reason());
        assertEquals("You borrowed 1 Science fiction book", result.get(2).reason());
    }

    @Test
    void authorStrategyFindsMoreByTheSameAuthor() {
        List<Recommendation> result = service.recommend(asha.getId(), RecommendationType.AUTHOR, 10);
        assertEquals(List.of("The Fellowship of the Ring", "The Two Towers"), titles(result));
        assertEquals("You borrowed 1 book by J.R.R. Tolkien", result.get(0).reason());
    }

    @Test
    void similarPatronsStrategyUsesJaccardSimilarity() {
        List<Recommendation> result = service.recommend(asha.getId(), RecommendationType.SIMILAR_PATRONS, 10);
        // Asha {Hobbit, Dune}; Karan {Dune, Foundation}: 1/3; Meera {Dune, Foundation, Clean Code}: 1/4
        assertEquals(List.of("Foundation", "Clean Code"), titles(result));
        assertEquals(1.0 / 3 + 1.0 / 4, result.get(0).score(), 1e-9);
        assertEquals("Borrowed by 2 readers with similar taste", result.get(0).reason());
        assertEquals(0.25, result.get(1).score(), 1e-9);
    }

    @Test
    void popularityWorksForANewPatronWithNoHistory() {
        List<Recommendation> result = service.recommend(newcomer.getId(), RecommendationType.POPULAR, 3);
        assertEquals(List.of("Dune", "Foundation", "Clean Code"), titles(result));
        assertEquals("Borrowed 3 times by members", result.get(0).reason());
        assertTrue(service.recommend(newcomer.getId(), RecommendationType.GENRE, 3).isEmpty());
    }

    @Test
    void hybridFallsBackToPopularityForANewPatron() {
        assertEquals(titles(service.recommend(newcomer.getId(), RecommendationType.POPULAR, 3)),
                titles(service.recommend(newcomer.getId(), RecommendationType.HYBRID, 3)));
    }

    @Test
    void hybridCombinesTheSignals() {
        List<Recommendation> result = service.recommend(asha.getId(), RecommendationType.HYBRID, 3);
        // Fellowship: genre 0.35 + author 0.20 = 0.55; Foundation: genre 0.35/3 + similar 0.30 + popularity 0.15*2/3
        assertEquals(List.of("The Fellowship of the Ring", "The Two Towers", "Foundation"), titles(result));
        assertEquals(0.55, result.get(0).score(), 1e-9);
        assertEquals(0.35 / 3 + 0.30 + 0.15 * 2 / 3, result.get(2).score(), 1e-9);
        assertEquals("Borrowed by 2 readers with similar taste", result.get(2).reason(), "the strongest signal explains it");
    }

    @Test
    void limitKeepsOnlyTheBestAndAvailabilityIsReported() {
        List<Recommendation> result = service.recommend(asha.getId(), RecommendationType.GENRE, 2);
        assertEquals(List.of("The Fellowship of the Ring", "The Two Towers"), titles(result));
        assertTrue(result.get(0).availableNow());
        assertFalse(result.get(1).availableNow(), "The Two Towers has no copies");
    }

    @Test
    void limitMustBeBetweenOneAndTwenty() {
        assertThrows(ValidationException.class, () -> service.recommend(asha.getId(), RecommendationType.HYBRID, 0));
        assertThrows(ValidationException.class, () -> service.recommend(asha.getId(), RecommendationType.HYBRID, 21));
    }

    @Test
    void aCustomStrategyCanBePluggedIn() {
        service.register(RecommendationType.POPULAR, new ScoringRecommendationStrategy() {
            @Override
            public String name() {
                return "Mysteries only";
            }

            @Override
            public java.util.Map<String, CandidateScore> score(Patron patron, RecommendationContext context) {
                return java.util.Map.of(ORIENT_EXPRESS, new CandidateScore(1, "Try a mystery"));
            }
        });
        assertEquals(List.of("Murder on the Orient Express"),
                titles(service.recommend(asha.getId(), RecommendationType.POPULAR, 5)));
    }

    private void borrowAndReturn(Patron patron, String... isbns) {
        for (String isbn : isbns) {
            Loan loan = t.lib.lending().checkout(patron.getId(), isbn, t.central.getId());
            t.lib.lending().returnBook(loan.getCopyId(), t.central.getId());
        }
    }

    private static List<String> titles(List<Recommendation> recommendations) {
        return recommendations.stream().map(r -> r.book().getTitle()).toList();
    }
}
