package elec5619_lab07_group02.bookStore.service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import elec5619_lab07_group02.bookStore.model.Author;
import elec5619_lab07_group02.bookStore.repository.AuthorRepository;

@Service
public class AuthorService {

	private final AuthorRepository authorRepository;

	public AuthorService(AuthorRepository authorRepository) {
		this.authorRepository = authorRepository;
	}

	/**
	 * Turns author names into rows, reusing any that already exist.
	 * Matching is case-insensitive.
	 */
	@Transactional
	public Set<Author> resolveAuthors(List<String> names) {
		if (names == null || names.isEmpty()) {
			return Set.of();
		}
		Set<Author> resolved = new LinkedHashSet<>();
		for (String raw : names) {
			if (raw == null || raw.isBlank()) {
				continue;
			}
			String name = raw.trim();
			resolved.add(authorRepository.findByNameIgnoringCase(name)
					.orElseGet(() -> authorRepository.save(new Author(name))));
		}
		return resolved;
	}
}
