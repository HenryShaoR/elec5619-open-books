package elec5619_lab07_group02.bookStore.ai.feature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import elec5619_lab07_group02.bookStore.ai.AiRequest;
import elec5619_lab07_group02.bookStore.ai.AiResponse;
import elec5619_lab07_group02.bookStore.ai.client.AiModelClient;
import elec5619_lab07_group02.bookStore.model.BookTag;

class BookTagClassificationFeatureTest {

	private AiModelClient mockModelClient;
	private BookTagClassificationFeature feature;

	@BeforeEach
	void setUp() {
		mockModelClient = mock(AiModelClient.class);
		feature = new BookTagClassificationFeature(mockModelClient);
	}

	@Test
	void returnsEmptyWhenInputIsNull() {
		assertThat(feature.execute(null)).isEmpty();
	}

	@Test
	void returnsEmptyWhenDescriptionIsBlank() {
		BookTagClassificationInput input = new BookTagClassificationInput("Title", List.of(), "   ");
		assertThat(feature.execute(input)).isEmpty();
	}

	@Test
	void parsesValidJsonArrayOutput() {
		when(mockModelClient.isAvailable()).thenReturn(true);
		when(mockModelClient.generate(any(AiRequest.class))).thenReturn(
				Optional.of(new AiResponse("[\"FICTION\", \"SCIENCE_FICTION\"]", "gemini-test")));

		BookTagClassificationInput input = new BookTagClassificationInput(
				"Dune",
				List.of("Frank Herbert"),
				"Set on the desert planet Arrakis, Dune is the story of Paul Atreides...");

		Optional<Set<BookTag>> result = feature.execute(input);

		assertThat(result).isPresent();
		assertThat(result.get()).containsExactlyInAnyOrder(BookTag.FICTION, BookTag.SCIENCE_FICTION);
	}

	@Test
	void stripsMarkdownFencesFromJsonOutput() {
		when(mockModelClient.isAvailable()).thenReturn(true);
		when(mockModelClient.generate(any(AiRequest.class))).thenReturn(
				Optional.of(new AiResponse("```json\n[\"FANTASY\"]\n```", "gemini-test")));

		BookTagClassificationInput input = new BookTagClassificationInput(
				"The Hobbit",
				List.of("J.R.R. Tolkien"),
				"A hobbit ventures out to the Lonely Mountain.");

		Optional<Set<BookTag>> result = feature.execute(input);

		assertThat(result).isPresent();
		assertThat(result.get()).containsExactly(BookTag.FANTASY);
	}

	@Test
	void capsAtMaximumThreeTags() {
		when(mockModelClient.isAvailable()).thenReturn(true);
		when(mockModelClient.generate(any(AiRequest.class))).thenReturn(
				Optional.of(new AiResponse("[\"FICTION\", \"SCIENCE_FICTION\", \"FANTASY\", \"THRILLER\"]", "gemini-test")));

		BookTagClassificationInput input = new BookTagClassificationInput(
				"Epic Sci-Fi",
				List.of(),
				"A multi-genre epic adventure.");

		Optional<Set<BookTag>> result = feature.execute(input);

		assertThat(result).isPresent();
		assertThat(result.get()).hasSize(3);
	}

	@Test
	void fallbackExtractsTagsFromRawTextWhenNotJson() {
		when(mockModelClient.isAvailable()).thenReturn(true);
		when(mockModelClient.generate(any(AiRequest.class))).thenReturn(
				Optional.of(new AiResponse("I think this book belongs in SCIENCE_FICTION and FICTION.", "gemini-test")));

		BookTagClassificationInput input = new BookTagClassificationInput(
				"Star Wars",
				List.of(),
				"A space opera in a galaxy far, far away.");

		Optional<Set<BookTag>> result = feature.execute(input);

		assertThat(result).isPresent();
		assertThat(result.get()).contains(BookTag.SCIENCE_FICTION, BookTag.FICTION);
	}

	@Test
	void configuresJsonOutputAndLowTemperature() {
		when(mockModelClient.isAvailable()).thenReturn(true);
		when(mockModelClient.generate(any(AiRequest.class))).thenReturn(
				Optional.of(new AiResponse("[\"NON_FICTION\"]", "gemini-test")));

		BookTagClassificationInput input = new BookTagClassificationInput(
				"Sapiens",
				List.of("Yuval Noah Harari"),
				"A brief history of humankind.");

		feature.execute(input);

		ArgumentCaptor<AiRequest> captor = ArgumentCaptor.forClass(AiRequest.class);
		verify(mockModelClient).generate(captor.capture());

		AiRequest request = captor.getValue();
		assertThat(request.responseMimeType()).isEqualTo("application/json");
		assertThat(request.temperature()).isEqualTo(0.1);
	}
}
