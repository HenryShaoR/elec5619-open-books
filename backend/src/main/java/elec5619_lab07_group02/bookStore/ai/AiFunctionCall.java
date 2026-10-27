package elec5619_lab07_group02.bookStore.ai;

/**
 * Represents a frontend-targeted RPC / function call emitted by a tool during an AI generation turn.
 *
 * @param name       the function/tool identifier (e.g. "display_book_cards")
 * @param parameters the structured payload for the frontend to render or handle
 */
public record AiFunctionCall(String name, Object parameters) {
}

