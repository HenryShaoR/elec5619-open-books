package elec5619_lab07_group02.bookStore.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import elec5619_lab07_group02.bookStore.ai.feature.BookDescriptionFeature;
import elec5619_lab07_group02.bookStore.ai.feature.BookTagClassificationFeature;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.BookTag;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;

class BookAiEnrichmentServiceTest {

	private BookEditionRepository mockEditions;
	private BookDescriptionFeature mockDescriptionFeature;
	private BookTagClassificationFeature mockTagClassificationFeature;
	private BookAiEnrichmentService service;

	@BeforeEach
	void setUp() {
		mockEditions = mock(BookEditionRepository.class);
		mockDescriptionFeature = mock(BookDescriptionFeature.class);
		mockTagClassificationFeature = mock(BookTagClassificationFeature.class);

		service = new BookAiEnrichmentService(mockEditions, mockDescriptionFeature, mockTagClassificationFeature);
	}

	@Test
	void enrichesBothDescriptionAndTagsSequentiallyWhenBothMissing() {
		BookEdition edition = new BookEdition("Dune");
		ReflectionTestUtils.setField(edition, "id", 1L);
		edition.setDescription(null);
		edition.setTags(Set.of());

		when(mockEditions.findById(1L)).thenReturn(Optional.of(edition));
		when(mockDescriptionFeature.execute(any()))
				.thenReturn(Optional.of("An epic science fiction adventure on Arrakis."));
		when(mockTagClassificationFeature.execute(any()))
				.thenReturn(Optional.of(Set.of(BookTag.SCIENCE_FICTION, BookTag.FANTASY)));

		service.enrichBookInBackground(1L);

		verify(mockDescriptionFeature).execute(any());
		verify(mockTagClassificationFeature).execute(any());
		verify(mockEditions).saveAndFlush(edition);

		assertThat(edition.getDescription()).isEqualTo("An epic science fiction adventure on Arrakis.");
		assertThat(edition.getTags()).containsExactlyInAnyOrder(BookTag.SCIENCE_FICTION, BookTag.FANTASY);
	}

	@Test
	void skipsDescriptionWhenAlreadyPresentAndOnlyClassifiesTags() {
		BookEdition edition = new BookEdition("1984");
		ReflectionTestUtils.setField(edition, "id", 2L);
		edition.setDescription("A dystopian classic examining totalitarianism.");
		edition.setTags(Set.of());

		when(mockEditions.findById(2L)).thenReturn(Optional.of(edition));
		when(mockTagClassificationFeature.execute(any()))
				.thenReturn(Optional.of(Set.of(BookTag.FICTION, BookTag.PHILOSOPHY)));

		service.enrichBookInBackground(2L);

		verify(mockDescriptionFeature, never()).execute(any());
		verify(mockTagClassificationFeature).execute(any());
		verify(mockEditions).saveAndFlush(edition);

		assertThat(edition.getDescription()).isEqualTo("A dystopian classic examining totalitarianism.");
		assertThat(edition.getTags()).containsExactlyInAnyOrder(BookTag.FICTION, BookTag.PHILOSOPHY);
	}

	@Test
	void skipsTagsWhenAlreadyPresentAndOnlyGeneratesDescription() {
		BookEdition edition = new BookEdition("Steve Jobs");
		ReflectionTestUtils.setField(edition, "id", 3L);
		edition.setDescription(null);
		edition.setTags(Set.of(BookTag.BIOGRAPHY, BookTag.TECHNOLOGY));

		when(mockEditions.findById(3L)).thenReturn(Optional.of(edition));
		when(mockDescriptionFeature.execute(any()))
				.thenReturn(Optional.of("The definitive biography of Apple's founder."));

		service.enrichBookInBackground(3L);

		verify(mockDescriptionFeature).execute(any());
		verify(mockTagClassificationFeature, never()).execute(any());
		verify(mockEditions).saveAndFlush(edition);

		assertThat(edition.getDescription()).isEqualTo("The definitive biography of Apple's founder.");
		assertThat(edition.getTags()).containsExactlyInAnyOrder(BookTag.BIOGRAPHY, BookTag.TECHNOLOGY);
	}

	@Test
	void doesNothingWhenBothDescriptionAndTagsAreAlreadyPresent() {
		BookEdition edition = new BookEdition("Dune");
		ReflectionTestUtils.setField(edition, "id", 4L);
		edition.setDescription("Already present description.");
		edition.setTags(Set.of(BookTag.SCIENCE_FICTION));

		when(mockEditions.findById(4L)).thenReturn(Optional.of(edition));

		service.enrichBookInBackground(4L);

		verify(mockDescriptionFeature, never()).execute(any());
		verify(mockTagClassificationFeature, never()).execute(any());
		verify(mockEditions, never()).saveAndFlush(any());
	}

	@Test
	void handlesNotFoundOrNullIdGracefully() {
		service.enrichBookInBackground(null);
		verify(mockEditions, never()).findById(any());

		when(mockEditions.findById(999L)).thenReturn(Optional.empty());
		service.enrichBookInBackground(999L);
		verify(mockDescriptionFeature, never()).execute(any());
	}
}
