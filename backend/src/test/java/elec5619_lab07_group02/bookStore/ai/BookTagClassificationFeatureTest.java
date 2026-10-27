package elec5619_lab07_group02.bookStore.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import elec5619_lab07_group02.bookStore.model.BookTag;

class BookTagClassificationFeatureTest {

	private AiModelClient mockModelClient;
	private BookTagClassificationFeature feature;

	@BeforeEach
	void setUp() {
		mockModelClient = mock(AiModelClient.class);
		when(mockModelClient.isAvailable()).thenReturn(true);
		feature = new BookTagClassificationFeature(mockModelClient);
	}

	@Test
	void rejectsBlankOrNullDescription() {
		assertThat(feature.execute(null)).isEmpty();
		assertThat(feature.execute(new BookTagClassificationInput("Dune", List.of(), ""))).isEmpty();
		assertThat(feature.execute(new BookTagClassificationInput("Dune", List.of(), "   "))).isEmpty();
		verify(mockModelClient, never()).generate(any());
	}

	@Test
	void returnsEmptyWhenModelClientUnavailable() {
		when(mockModelClient.isAvailable()).thenReturn(false);
		BookTagClassificationInput input = BookTagClassificationInput.of("Dune", "A sci-fi epic.");

		assertThat(feature.execute(input)).isEmpty();
		verify(mockModelClient, never()).generate(any());
	}

	@Test
	void sendsJsonRequestAndParsesValidJsonArray() {
		BookTagClassificationInput input = new BookTagClassificationInput(
				"Dune",
				List.of("Frank Herbert"),
				"Set on the desert planet Arrakis, Paul Atreides navigates politics and giant sandworms.");

		when(mockModelClient.generate(any(AiRequest.class)))
				.thenReturn(Optional.of(new AiResponse("[\"SCIENCE_FICTION\", \"FANTASY\"]", "gemini-2.5-flash")));

		Optional<Set<BookTag>> result = feature.execute(input);

		assertThat(result).isPresent();
		assertThat(result.get()).containsExactlyInAnyOrder(BookTag.SCIENCE_FICTION, BookTag.FANTASY);

		ArgumentCaptor<AiRequest> captor = ArgumentCaptor.forClass(AiRequest.class);
		verify(mockModelClient).generate(captor.capture());
		AiRequest request = captor.getValue();

		assertThat(request.responseMimeType()).isEqualTo("application/json");
		assertThat(request.temperature()).isEqualTo(0.1);
		assertThat(request.systemInstruction()).contains("SCIENCE_FICTION");
		assertThat(request.messages().get(0).content()).contains("desert planet Arrakis");
	}

	@Test
	void stripsMarkdownFencesAndFiltersUnknownTags() {
		BookTagClassificationInput input = BookTagClassificationInput.of("Steve Jobs", "Biography of Apple's visionary founder.");

		String fencedOutput = """
				```json
				["BIOGRAPHY", "TECHNOLOGY", "BUSINESS", "NON_EXISTENT_TAG", "ANOTHER_FAKE_TAG"]
				```
				""";

		when(mockModelClient.generate(any()))
				.thenReturn(Optional.of(new AiResponse(fencedOutput, "gemini-2.5-flash")));

		Optional<Set<BookTag>> result = feature.execute(input);

		assertThat(result).isPresent();
		// Max tags is 3 and unknown tags should be omitted
		assertThat(result.get()).hasSize(3);
		assertThat(result.get()).contains(BookTag.BIOGRAPHY, BookTag.TECHNOLOGY, BookTag.BUSINESS);
		assertThat(result.get()).doesNotContainNull();
	}

	@Test
	void fallsBackWhenJsonIsMalformed() {
		BookTagClassificationInput input = BookTagClassificationInput.of("Sherlock Holmes", "Famous detective mystery stories.");

		when(mockModelClient.generate(any()))
				.thenReturn(Optional.of(new AiResponse("The tags should be MYSTERY and THRILLER.", "gemini-2.5-flash")));

		Optional<Set<BookTag>> result = feature.execute(input);

		assertThat(result).isPresent();
		assertThat(result.get()).contains(BookTag.MYSTERY, BookTag.THRILLER);
	}

	@Test
	void returnsEmptyWhenNoValidTagsFound() {
		BookTagClassificationInput input = BookTagClassificationInput.of("Test", "Some description.");

		when(mockModelClient.generate(any()))
				.thenReturn(Optional.of(new AiResponse("[\"UNKNOWN_ABC\", \"RANDOM_XYZ\"]", "gemini-2.5-flash")));

		assertThat(feature.execute(input)).isEmpty();
	}
}

