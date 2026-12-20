package com.airtribe.library.search;

import com.airtribe.library.model.Book;

public class AuthorSearchStrategy extends TextFieldSearchStrategy {

    @Override
    protected String fieldValue(Book book) {
        return book.getAuthor();
    }
}
