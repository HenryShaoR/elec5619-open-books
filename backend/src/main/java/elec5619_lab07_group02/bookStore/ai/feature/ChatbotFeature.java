package elec5619_lab07_group02.bookStore.ai.feature;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import elec5619_lab07_group02.bookStore.ai.AiFunctionCall;
import elec5619_lab07_group02.bookStore.ai.AiMessage;
import elec5619_lab07_group02.bookStore.ai.AiResponse;
import elec5619_lab07_group02.bookStore.ai.client.AiModelClient;
import elec5619_lab07_group02.bookStore.ai.tool.AiTool;
import elec5619_lab07_group02.bookStore.ai.tool.DisplayBookCardsTool;
import elec5619_lab07_group02.bookStore.ai.tool.FindBooksByTagsTool;
import elec5619_lab07_group02.bookStore.model.BookTag;

/**
 * Refined Abstraction in the Bridge Pattern for the interactive AI Chatbot assistant.
 *
 * <p>Equips the LLM with book discovery tools ({@link FindBooksByTagsTool} and {@link DisplayBookCardsTool}),
 * manages multi-turn conversation history, and propagates UI card RPCs to the frontend.
 */
public class ChatbotFeature extends AiFeature<ChatbotInput, ChatbotOutput> {

	private static final String SYSTEM_INSTRUCTION_TEMPLATE = """
			You are OpenBook's AI book assistant, helping users discover and explore books in the bookstore catalogue.

			Available category tags in the catalogue:
			[%s]

			Guidelines:
			1. When a user describes books they want to read, identify the most relevant category tags from the list above and invoke find_books_by_tags.
			2. Review the returned books. Select the best matches and ALWAYS call display_book_cards with the chosen book IDs so interactive cards appear in the user's chat window.
			3. In your conversational text reply, explain warmly and concisely why you recommended those books.
			4. If no books match or the user is greeting or asking general questions, reply politely and invite them to describe themes or genres they enjoy.
			5. Output ONLY the plain text description.
			6. Do NOT wrap the entire output in quotation marks.
			""";

	private final List<AiTool<?, ?>> tools;
	private final String systemInstruction;

	public ChatbotFeature(AiModelClient modelClient, List<AiTool<?, ?>> tools) {
		super(modelClient);
		this.tools = (tools != null) ? List.copyOf(tools) : List.of();
		String tagsList = Arrays.stream(BookTag.values())
				.map(BookTag::name)
				.collect(Collectors.joining(", "));
		this.systemInstruction = String.format(SYSTEM_INSTRUCTION_TEMPLATE, tagsList);
	}

	public ChatbotFeature(
			AiModelClient modelClient,
			FindBooksByTagsTool findBooksTool,
			DisplayBookCardsTool displayCardsTool) {
		this(modelClient, List.of(findBooksTool, displayCardsTool));
	}

	@Override
	protected boolean isValidInput(ChatbotInput input) {
		return input != null && input.messages() != null && !input.messages().isEmpty();
	}

	@Override
	protected String getSystemInstruction() {
		return systemInstruction;
	}

	@Override
	protected List<AiMessage> buildMessages(ChatbotInput input) {
		return input.messages();
	}

	@Override
	protected Optional<ChatbotOutput> parseResponse(AiResponse response, ChatbotInput input) {
		if (response == null) {
			return Optional.empty();
		}

		String reply = response.content();
		List<AiFunctionCall> functionCalls = response.functionCalls();
		return Optional.of(new ChatbotOutput(reply, functionCalls));
	}

	@Override
	protected List<AiTool<?, ?>> getTools() {
		return tools;
	}

	@Override
	protected Double getTemperature() {
		return 0.7;
	}

	@Override
	protected Integer getMaxOutputTokens() {
		return 1024;
	}
}
