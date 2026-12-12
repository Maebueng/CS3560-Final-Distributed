### UC-1: Search & Enrich a Book from the Public API
- **Actor:** User (via Terminal CLI)
- **Goal:** Look up a book's metadata and make it available in the catalog.
- **Main Flow:**
    1. User enters a search query or ISBN in the terminal CLI.
    2. CLI sends an HTTP request to `catalog-service`.
    3. `catalog-service` uses its Open Library adapter to fetch and map external JSON data, saves the book record, and publishes a `book.enriched` event to RabbitMQ.
    4. CLI displays the book details to the user.
- **Alternative / Invalid Flow:**
    - Empty query or book not found / external API error: service returns a clear error status/message without crashing.

### UC-2: Add a Book to a Reading Shelf
- **Actor:** User (via Terminal CLI)
- **Goal:** Place a book onto a shelf (`WANT_TO_READ`, `READING`, or `FINISHED`).
- **Main Flow:**
    1. User selects a book and target shelf state in the CLI.
    2. CLI sends a `POST /shelves` request to `shelves-api`.
    3. Request passes through the validation chain and `State` transition logic, updates the shelf store, and publishes a `shelf.updated` event to RabbitMQ.
    4. `activity-service` consumes the event and updates user activity/stats asynchronously.
- **Alternative / Invalid Flow:**
    - Unknown shelf status or missing book/user ID: validation chain rejects the request with a `400` error and does not publish a broker event.

### UC-3: Update Reading Progress
- **Actor:** User (via Terminal CLI)
- **Goal:** Log pages read for a book currently on a shelf.
- **Main Flow:**
    1. User submits a new page count via the CLI (`PATCH /shelves/{bookId}/progress`).
    2. `shelves-api` validates the progress value, updates state/progress (e.g., transitioning to `FINISHED` if total pages are reached), and emits a `shelf.updated` event.
    3. `activity-service` consumes the event and updates reading totals.
- **Alternative / Invalid Flow:**
    - Negative page count or pages exceeding total book length: validation rejects the update and returns a clear error.

### UC-4: Post a Rating & Review
- **Actor:** User (via Terminal CLI)
- **Goal:** Rate a book (e.g., `1–5`) and attach a short review.
- **Main Flow:**
    1. User submits a rating and review text via the CLI (`POST /reviews`).
    2. `shelves-api` validates rating bounds and review content, stores the review, and publishes a `review.posted` event to RabbitMQ.
    3. `activity-service` consumes the event and recalculates average rating / recent review activity.
- **Alternative / Invalid Flow:**
    - Rating outside `1–5` or blank review: validation chain blocks it and returns a `400` error.

### UC-5: View Reading Stats & Ranked Summaries
- **Actor:** User (via Terminal CLI)
- **Goal:** View reading statistics or a sorted list of books/stats.
- **Main Flow:**
    1. User requests stats/summaries and chooses a sort strategy (e.g., highest rating or most recent activity).
    2. Service applies the selected `Strategy` and returns the formatted summary (JSON or XML/text).
- **Alternative / Invalid Flow:**
    - Unknown sort option: falls back to a default strategy or returns a clear validation message.