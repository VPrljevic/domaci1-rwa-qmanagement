package org.exmaple.store;

import org.exmaple.model.Quote;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class QuoteStore {
    private final List<Quote> quotes = Collections.synchronizedList(new ArrayList<>());

    public void addQuote(Quote quote) {
        quotes.add(quote);
    }

    public List<Quote> getAllQuotes() {
        synchronized (quotes) {
            return new ArrayList<>(quotes);
        }
    }
}

