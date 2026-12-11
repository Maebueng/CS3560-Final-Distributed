package com.example.bookclub.shelves.state;

public sealed interface ShelfStatusState permits WantToReadState, ReadingState, FinishedState {
    String name();
    ShelfStatusState transitionTo(String targetStatus);
    int normalizePageOnTransition(int currentPage, int totalPages);
}