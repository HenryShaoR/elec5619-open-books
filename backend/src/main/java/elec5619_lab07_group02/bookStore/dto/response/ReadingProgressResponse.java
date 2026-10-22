package elec5619_lab07_group02.bookStore.dto.response;

import java.time.Instant;

public record ReadingProgressResponse(String location, Instant lastReadAt) {
}

