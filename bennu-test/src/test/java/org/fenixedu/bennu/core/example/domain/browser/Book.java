package org.fenixedu.bennu.core.example.domain.browser;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import pt.ist.fenixframework.Atomic;
import pt.ist.fenixframework.Atomic.TxMode;

public class Book extends Book_Base {

    protected Book() {
    }

    protected Book(String title) {
        setTitle(title);
    }

    public static Book create(String title, Shelf shelf) {
        Book book = new Book(title);
        book.setShelf(shelf);
        return book;
    }

    /** Overrides a protected accessor */
    @Override
    public String getTitle() {
        return super.getTitle();
    }

    @Atomic(mode = TxMode.WRITE)
    public Optional<Integer> addPages(int count) {
        setPages((getPages() == null ? 0 : getPages()) + count);
        return Optional.of(getPages());
    }

    @SuppressWarnings("unused")
    private String join(List<String> words, TimeUnit unit) {
        return String.join("-", words) + ":" + unit;
    }

    public void failHalfway() {
        setPages(-1);
        throw new IllegalStateException("ran out of paper");
    }

    public void failWithError() {
        throw new AssertionError("this is an error, not an exception");
    }

    public void unsupported(Runnable runnable) {
    }

    /** Only leaves the shelf, since the in-memory backend does not implement deleteDomainObject() */
    public void delete() {
        setShelf(null);
    }

}
