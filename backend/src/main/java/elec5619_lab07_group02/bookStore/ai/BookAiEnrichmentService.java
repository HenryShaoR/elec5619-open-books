package elec5619_lab07_group02.bookStore.ai;

import java.util.Optional;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.ai.client.AiModelClientResolver;
import elec5619_lab07_group02.bookStore.ai.feature.BookDescriptionFeature;
import elec5619_lab07_group02.bookStore.ai.feature.BookDescriptionInput;
import elec5619_lab07_group02.bookStore.ai.feature.BookTagClassificationFeature;
import elec5619_lab07_group02.bookStore.ai.feature.BookTagClassificationInput;
import elec5619_lab07_group02.bookStore.model.Author;
import elec5619_lab07_group02.bookStore.model.BookEdition;
import elec5619_lab07_group02.bookStore.model.BookTag;
import elec5619_lab07_group02.bookStore.repository.BookEditionRepository;

/**
 * Asynchronous background service for enriching book editions with AI-generated metadata.
 *
 * <p>Executes fire-and-forget in the background:
 * 1. If description is missing, generates synopsis using {@link BookDescriptionFeature}.
 * 2. If tags are missing, classifies categories using {@link BookTagClassificationFeature} based on the description.
 */
@Service
public class BookAiEnrichmentService {

	private static final Logger log = LoggerFactory.getLogger(BookAiEnrichmentService.class);

	private final BookEditionRepository editions;
	private final BookDescriptionFeature descriptionFeature;
	private final BookTagClassificationFeature tagClassificationFeature;

	@Autowired
	public BookAiEnrichmentService(
			BookEditionRepository editions,
			AiModelClientResolver resolver,
			@Value("${app.ai.features.description-provider:gemini}") String descriptionProvider,
			@Value("${app.ai.features.tag-classification-provider:gemini}") String tagProvider) {
		this(editions,
				new BookDescriptionFeature(resolver.resolve(descriptionProvider)),
				new BookTagClassificationFeature(resolver.resolve(tagProvider)));
	}

	BookAiEnrichmentService(
			BookEditionRepository editions,
			BookDescriptionFeature descriptionFeature,
			BookTagClassificationFeature tagClassificationFeature) {
		this.editions = editions;
		this.descriptionFeature = descriptionFeature;
		this.tagClassificationFeature = tagClassificationFeature;
	}

	@Async
	@Transactional
	public void enrichBookInBackground(Long editionId) {
		if (editionId == null) {
			return;
		}

		try {
			Optional<BookEdition> optEdition = editions.findById(editionId);
			if (optEdition.isEmpty()) {
				log.warn("Book edition {} not found for AI enrichment.", editionId);
				return;
			}

			BookEdition edition = optEdition.get();
			boolean modified = false;

			// Step 1: Generate description if blank
			if (edition.getDescription() == null || edition.getDescription().isBlank()) {
				log.info("Generating AI description for edition {} ({})", edition.getId(), edition.getTitle());

				var authors = edition.getAuthors().stream()
						.map(Author::getName)
						.toList();

				String year = null;
				if (edition.getPublishDate() != null) {
					year = String.valueOf(edition.getPublishDate().atZone(java.time.ZoneOffset.UTC).getYear());
				}

				BookDescriptionInput descInput = new BookDescriptionInput(
						edition.getTitle(),
						authors,
						edition.getIsbn13(),
						edition.getPublisher(),
						year,
						edition.getBookType());

				Optional<String> generatedDesc = descriptionFeature.execute(descInput);
				if (generatedDesc.isPresent() && !generatedDesc.get().isBlank()) {
					edition.setDescription(generatedDesc.get());
					modified = true;
					log.info("Successfully generated AI description for edition {}", edition.getId());
				} else {
					log.debug("No description generated for edition {}", edition.getId());
				}
			}

			// Step 2: Classify tags if empty and description is available
			if ((edition.getTags() == null || edition.getTags().isEmpty())
					&& edition.getDescription() != null && !edition.getDescription().isBlank()) {
				log.info("Classifying AI tags for edition {} ({})", edition.getId(), edition.getTitle());

				var authors = edition.getAuthors().stream()
						.map(Author::getName)
						.toList();

				BookTagClassificationInput tagInput = new BookTagClassificationInput(
						edition.getTitle(),
						authors,
						edition.getDescription());

				Optional<Set<BookTag>> classifiedTags = tagClassificationFeature.execute(tagInput);
				if (classifiedTags.isPresent() && !classifiedTags.get().isEmpty()) {
					edition.setTags(classifiedTags.get());
					modified = true;
					log.info("Successfully classified {} AI tags for edition {}: {}",
							classifiedTags.get().size(), edition.getId(), classifiedTags.get());
				} else {
					log.debug("No tags classified for edition {}", edition.getId());
				}
			}

			if (modified) {
				editions.saveAndFlush(edition);
				log.info("Persisted AI enrichments for edition {}", edition.getId());
			}
		} catch (Exception e) {
			log.warn("Error during background AI enrichment for edition {}: {}", editionId, e.getMessage(), e);
		}
	}
}
