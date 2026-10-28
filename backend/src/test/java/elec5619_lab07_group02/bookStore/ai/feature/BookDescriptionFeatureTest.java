package elec5619_lab07_group02.bookStore.ai.feature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import elec5619_lab07_group02.bookStore.ai.AiRequest;
import elec5619_lab07_group02.bookStore.ai.AiResponse;
import elec5619_lab07_group02.bookStore.ai.client.AiModelClient;

class BookDescriptionFeatureTest {

	private AiModelClient mockModelClient;
	private BookDescriptionFeature feature;

	@BeforeEach
	void setUp() {
		mockModelClient = mock(AiModelClient.class);
		feature = new BookDescriptionFeature(mockModelClient);
	}

	@Test
	void returnsEmptyWhenInputIsNull() {
		Optional<String> result = feature.execute(null);
		assertThat(result).isEmpty();
	}

	@Test
	void returnsEmptyWhenTitleIsBlank() {
		BookDescriptionInput input = new BookDescriptionInput(
				"   ",
				List.of("Author"),
				"9780000000000",
				"Publisher",
				"2023",
				"Hardcover");
		Optional<String> result = feature.execute(input);
		assertThat(result).isEmpty();
	}

	@Test
	void returnsEmptyWhenModelClientNotAvailable() {
		when(mockModelClient.isAvailable()).thenReturn(false);

		BookDescriptionInput input = new BookDescriptionInput(
				"Valid Title",
				List.of("Author"),
				"9780000000000",
				"Publisher",
				"2023",
				"Paperback");
		Optional<String> result = feature.execute(input);
		assertThat(result).isEmpty();
	}

	@Test
	void returnsEmptyWhenModelClientFailsToGenerate() {
		when(mockModelClient.isAvailable()).thenReturn(true);
		when(mockModelClient.generate(any(AiRequest.class))).thenReturn(Optional.empty());

		BookDescriptionInput input = new BookDescriptionInput(
				"Dune",
				List.of("Frank Herbert"),
				"9780441172719",
				"Chilton Books",
				"1965",
				"Hardcover");
		Optional<String> result = feature.execute(input);
		assertThat(result).isEmpty();
	}

	@Test
	void cleansUpOutputQuotesAndPrefixes() {
		when(mockModelClient.isAvailable()).thenReturn(true);
		when(mockModelClient.generate(any(AiRequest.class))).thenReturn(
				Optional.of(new AiResponse("\"Here is a brief synopsis: Set on the desert planet Arrakis...\"", "gemini-test")));

		BookDescriptionInput input = new BookDescriptionInput(
				"Dune",
				List.of("Frank Herbert"),
				"9780441172719",
				"Chilton Books",
				"1965",
				"Hardcover");
		Optional<String> result = feature.execute(input);

		assertThat(result).isPresent();
		assertThat(result.get()).isEqualTo("Set on the desert planet Arrakis...");
	}

	@Test
	void buildsRequestWithAllMetadataAndEnablesWebSearch() {
		when(mockModelClient.isAvailable()).thenReturn(true);
		when(mockModelClient.generate(any(AiRequest.class))).thenReturn(
				Optional.of(new AiResponse("A captivating science fiction epic.", "gemini-test")));

		BookDescriptionInput input = new BookDescriptionInput(
				"Dune",
				List.of("Frank Herbert"),
				"9780441172719",
				"Chilton Books",
				"1965",
				"Hardcover");
		feature.execute(input);

		ArgumentCaptor<AiRequest> captor = ArgumentCaptor.forClass(AiRequest.class);
		verify(mockModelClient).generate(captor.capture());

		AiRequest request = captor.getValue();
		assertThat(request.webSearchEnabled()).isTrue();
		assertThat(request.messages()).hasSize(1);
		String messageContent = request.messages().get(0).content();
		assertThat(messageContent).contains("Title: Dune");
		assertThat(messageContent).contains("Author(s): Frank Herbert");
		assertThat(messageContent).contains("Publisher: Chilton Books");
		assertThat(messageContent).contains("Publication Year: 1965");
		assertThat(messageContent).contains("Format: Hardcover");
		assertThat(messageContent).contains("ISBN-13: 9780441172719");
	}
}
