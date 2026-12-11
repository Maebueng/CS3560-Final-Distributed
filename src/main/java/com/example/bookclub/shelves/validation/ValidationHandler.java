package com.example.bookclub.shelves.validation;

public abstract class ValidationHandler<T> {
    private ValidationHandler<T> next;

    public ValidationHandler<T> linkWith(ValidationHandler<T> next) {
        this.next = next;
        return next;
    }

    public void validate(T input) {
        check(input);
        if (next != null) {
            next.validate(input);
        }
    }

    protected abstract void check(T input);
}
