package elec5619_lab07_group02.bookStore.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class BookDescriptionFeatureTest {

	private AiModelClient mockModelClient;
	private BookDescriptionFeature feature;

	@BeforeEach
	void setUp() {
		mockModelClient = mock(AiModelClient.class);
		when(mockModelClient.isAvailable()).thenReturn(true);
		feature = new BookDescriptionFeature(mockModelClient);
	}

	@Test
	void rejectsInvalidInput() {
		assertThat(feature.execute(null)).isEmpty();
		assertThat(feature.execute(new BookDescriptionInput("", List.of(), null, null, null, null))).isEmpty();
		assertThat(feature.execute(new BookDescriptionInput("   ", List.of("Author"), null, null, null, null))).isEmpty();
		verify(mockModelClient, never()).generate(any());
	}

	@Test
	void returnsEmptyWhenModelClientIsUnavailable() {
		when(mockModelClient.isAvailable()).thenReturn(false);
		BookDescriptionInput input = BookDescriptionInput.of("Dune", List.of("Frank Herbert"));

		assertThat(feature.execute(input)).isEmpty();
		verify(mockModelClient, never()).generate(any());
	}

	@Test
	void formatsRequestAndParsesGeneratedDescription() {
		BookDescriptionInput input = new BookDescriptionInput(
				"Dune",
				List.of("Frank Herbert"),
				"9780441172719",
				"Chilton Books",
				"1965",
				"PAPERBACK");

		when(mockModelClient.generate(any(AiRequest.class)))
				.thenReturn(Optional.of(new AiResponse("Set on the desert planet Arrakis, Dune tells the story of Paul Atreides.", "gemini-2.5-flash")));

		Optional<String> result = feature.execute(input);

		assertThat(result).isPresent();
		assertThat(result.get()).isEqualTo("Set on the desert planet Arrakis, Dune tells the story of Paul Atreides.");

		ArgumentCaptor<AiRequest> captor = ArgumentCaptor.forClass(AiRequest.class);
		verify(mockModelClient).generate(captor.capture());
		AiRequest request = captor.getValue();

		assertThat(request.systemInstruction()).contains("You are an expert bookstore editor");
		assertThat(request.temperature()).isEqualTo(0.5);
		assertThat(request.maxOutputTokens()).isEqualTo(512);
		assertThat(request.webSearchEnabled()).isTrue();
		assertThat(request.messages()).hasSize(1);

		String userMessage = request.messages().get(0).content();
		assertThat(userMessage).contains("Title: Dune");
		assertThat(userMessage).contains("Author(s): Frank Herbert");
		assertThat(userMessage).contains("ISBN-13: 9780441172719");
		assertThat(userMessage).contains("Publisher: Chilton Books");
		assertThat(userMessage).contains("Publication Year: 1965");
		assertThat(userMessage).contains("Format: PAPERBACK");
	}

	@Test
	void stripsSurroundingQuotesAndLeadingLabelsFromResponse() {
		BookDescriptionInput input = BookDescriptionInput.of("Project Hail Mary", List.of("Andy Weir"));

		when(mockModelClient.generate(any()))
				.thenReturn(Optional.of(new AiResponse("\"Here is a compelling synopsis: A lone astronaut must save the Earth from an extinction-level threat.\"", "gemini-2.5-flash")));

		Optional<String> result = feature.execute(input);

		assertThat(result).isPresent();
		assertThat(result.get()).isEqualTo("A lone astronaut must save the Earth from an extinction-level threat.");
	}

	@Test
	void returnsEmptyWhenModelResponseIsBlank() {
		BookDescriptionInput input = BookDescriptionInput.of("1984", List.of("George Orwell"));

		when(mockModelClient.generate(any()))
				.thenReturn(Optional.of(new AiResponse("   ", "gemini-2.5-flash")));

		assertThat(feature.execute(input)).isEmpty();
	}
}

