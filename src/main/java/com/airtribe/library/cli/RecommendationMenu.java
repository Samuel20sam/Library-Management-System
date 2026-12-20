package com.airtribe.library.cli;

import com.airtribe.library.model.Patron;
import com.airtribe.library.recommendation.Recommendation;
import com.airtribe.library.recommendation.RecommendationType;
import com.airtribe.library.service.RecommendationService;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Book recommendations from borrowing history and preferences. */
final class RecommendationMenu extends BaseSection {

    private final RecommendationService recommendations;

    RecommendationMenu(ConsoleIO io, Pickers pick, LibrarySession session, RecommendationService recommendations) {
        super(io, pick, session);
        this.recommendations = recommendations;
        add("Recommend books for a patron", this::recommend);
        add("Compare every strategy for a patron", this::compare);
        add("How the recommendations work", this::explain);
    }

    @Override
    public String title() {
        return "Recommendations";
    }

    private void recommend() {
        Patron patron = pick.patron("Patron");
        RecommendationType type = io.chooseInline("Strategy", List.of(RecommendationType.values()),
                RecommendationType::label, RecommendationType.HYBRID);
        int limit = io.readInt("How many books (press Enter for 5): ", 1, RecommendationService.MAX_LIMIT, 5);
        List<Recommendation> result = recommendations.recommend(patron.getId(), type, limit);
        io.println("Recommended for " + patron.getName() + " (" + type.label() + "):");
        print(result);
    }

    private void compare() {
        Patron patron = pick.patron("Patron");
        for (RecommendationType type : RecommendationType.values()) {
            io.println(type.label() + ":");
            print(recommendations.recommend(patron.getId(), type, 3));
        }
    }

    private void explain() {
        io.println("""
                  Each strategy scores the books the patron has not borrowed yet, and the best ones are kept
                  with a min-heap of size N (O(n log N)). Equal scores are listed by title.
                  - Favourite genres: +1 for each book borrowed in a genre, +2 for each preferred genre.
                  - Favourite authors: how many books by the same author the patron borrowed.
                  - Readers with similar taste: patrons who borrowed the same books (Jaccard similarity of the
                    two histories) vote for the other books they borrowed.
                  - Most popular: how many times each book was borrowed. Works for brand-new patrons.
                  - Hybrid: each of the four scaled to 0..1 and mixed 35% genres, 30% similar readers,
                    20% authors, 15% popularity. The reason shown is the strongest signal.""");
    }

    private void print(List<Recommendation> result) {
        if (result.isEmpty()) {
            io.println("  (nothing to recommend yet: this strategy needs some borrowing history or preferred genres)");
            return;
        }
        List<List<String>> rows = new ArrayList<>();
        for (int i = 0; i < result.size(); i++) {
            Recommendation r = result.get(i);
            rows.add(List.of(String.valueOf(i + 1), r.book().getTitle(), r.book().getAuthor(), r.book().getGenre().label(),
                    String.format(Locale.ROOT, "%.2f", r.score()), r.availableNow() ? "yes" : "no", r.reason()));
        }
        table(List.of("#", "Title", "Author", "Genre", "Score", "On shelf", "Why"), rows);
    }
}
