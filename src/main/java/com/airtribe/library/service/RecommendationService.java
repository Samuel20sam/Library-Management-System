package com.airtribe.library.service;

import com.airtribe.library.model.Book;
import com.airtribe.library.model.BookCopy;
import com.airtribe.library.model.Loan;
import com.airtribe.library.model.Patron;
import com.airtribe.library.recommendation.Recommendation;
import com.airtribe.library.recommendation.RecommendationContext;
import com.airtribe.library.recommendation.RecommendationStrategy;
import com.airtribe.library.recommendation.RecommendationStrategyFactory;
import com.airtribe.library.recommendation.RecommendationType;
import com.airtribe.library.repository.Repository;
import com.airtribe.library.util.Validator;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Recommends books for a patron from their borrowing history and preferred genres. The
 * strategy is chosen by {@link RecommendationType}; another one can be plugged in with
 * {@link #register} without changing this class (Open/Closed).
 */
public class RecommendationService {

    public static final int MAX_LIMIT = 20;

    private final Repository<Book> books;
    private final Repository<Loan> loans;
    private final Repository<BookCopy> copies;
    private final Repository<Patron> patrons;
    private final Map<RecommendationType, RecommendationStrategy> strategies = new EnumMap<>(RecommendationType.class);

    public RecommendationService(Repository<Book> books, Repository<Loan> loans, Repository<BookCopy> copies,
                                 Repository<Patron> patrons) {
        this.books = Objects.requireNonNull(books);
        this.loans = Objects.requireNonNull(loans);
        this.copies = Objects.requireNonNull(copies);
        this.patrons = Objects.requireNonNull(patrons);
        for (RecommendationType type : RecommendationType.values()) {
            strategies.put(type, RecommendationStrategyFactory.create(type));
        }
    }

    public void register(RecommendationType type, RecommendationStrategy strategy) {
        strategies.put(Objects.requireNonNull(type), Objects.requireNonNull(strategy));
    }

    public List<Recommendation> recommend(String patronId, RecommendationType type, int limit) {
        Patron patron = patrons.getRequired(patronId, "Patron");
        new Validator().notNull("strategy", type).range("limit", limit, 1, MAX_LIMIT).throwIfInvalid();
        RecommendationContext context = new RecommendationContext(books.findAll(), loans.findAll(), copies.findAll());
        return strategies.get(type).recommend(patron, context, limit);
    }

    public String strategyName(RecommendationType type) {
        return strategies.get(type).name();
    }
}
