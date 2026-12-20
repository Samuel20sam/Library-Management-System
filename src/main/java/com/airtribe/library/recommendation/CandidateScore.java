package com.airtribe.library.recommendation;

/** A strategy's score for one candidate book, with the reason behind it. */
public record CandidateScore(double value, String reason) {
}
